package kr.tableextract.hwp;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.ParagraphListInterface;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.Control;
import kr.dogfoot.hwplib.object.bodytext.control.ControlSectionDefine;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.control.ControlType;
import kr.dogfoot.hwplib.object.bodytext.control.sectiondefine.PageDef;
import kr.dogfoot.hwplib.object.bodytext.control.table.ListHeaderForCell;
import kr.dogfoot.hwplib.object.bodytext.control.table.Row;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.object.docinfo.BorderFill;
import kr.dogfoot.hwplib.object.docinfo.ParaShape;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.dogfoot.hwplib.object.bodytext.control.ControlFooter;
import kr.dogfoot.hwplib.object.bodytext.control.gso.ControlPicture;
import kr.dogfoot.hwplib.object.docinfo.CharShape;
import kr.tableextract.model.Cell;
import kr.tableextract.model.Footer;
import kr.tableextract.model.Img;
import kr.tableextract.model.Table;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * HWP(5.x) 문서에서 표를 추출한다.
 * 같은 페이지에 세로로 이어진 최상위 표들은 하나의 표(=시트)로 합친다.
 * 페이지 구분: 명시적 쪽 나눔 / 구역 변경 / 표 높이 누적이 본문 높이를 넘는 경우.
 * 중첩 표는 합성 표 바로 뒤에 별도 표로 추가된다.
 */
public class HwpTableExtractor {
    private static final int MAX_TITLE = 25;
    private static final double TOLERANCE = 1.02;
    private static final long DEFAULT_BODY_HEIGHT = 70000;

    private static class Entry {
        Table table;
        boolean breakBefore;
        long bodyHeight;
    }

    private List<BorderFill> borderFills = List.of();
    private List<ParaShape> paraShapes = List.of();
    private final List<Entry> entries = new ArrayList<>();
    private HWPFile hwp;
    private List<CharShape> charShapes = List.of();
    private String fileCode = "";
    private final List<Footer> footers = new ArrayList<>();

    private kr.tableextract.excel.XlsxOptions opts = new kr.tableextract.excel.XlsxOptions();

    public static List<Table> extract(File file) throws Exception {
        return extract(file, new kr.tableextract.excel.XlsxOptions());
    }

    public static List<Table> extract(File file, kr.tableextract.excel.XlsxOptions options) throws Exception {
        HwpTableExtractor x = new HwpTableExtractor();
        if (options != null) x.opts = options;
        return x.run(file);
    }

    private List<Table> run(File file) throws Exception {
        hwp = HWPReader.fromFile(file.getPath());
        java.util.regex.Matcher fm = java.util.regex.Pattern.compile("^(T-\\d{4}-\\d{2}-\\d{2})").matcher(file.getName());
        if (fm.find()) fileCode = fm.group(1);
        if (hwp.getDocInfo() != null) {
            if (hwp.getDocInfo().getBorderFillList() != null) borderFills = hwp.getDocInfo().getBorderFillList();
            if (hwp.getDocInfo().getParaShapeList() != null) paraShapes = hwp.getDocInfo().getParaShapeList();
            if (hwp.getDocInfo().getCharShapeList() != null) charShapes = hwp.getDocInfo().getCharShapeList();
        }
        for (Section s : hwp.getBodyText().getSectionList()) walkTop(s);
        return group();
    }

    // ---------------------------------------------------------------- 본문 순회
    private void walkTop(ParagraphListInterface list) {
        String pendingTitle = null;
        boolean pendingBreak = true;            // 구역 시작은 새 페이지
        long bodyHeight = DEFAULT_BODY_HEIGHT;
        for (int i = 0; i < list.getParagraphCount(); i++) {
            Paragraph p = list.getParagraph(i);
            if (i > 0 && forcesPageBreak(p)) pendingBreak = true;
            boolean hasTable = false;
            if (p.getControlList() != null) {
                List<ControlTable> inline = new ArrayList<>(), floating = new ArrayList<>();
                for (Control c : p.getControlList()) {
                    if (c.getType() == ControlType.SectionDefine) {
                        bodyHeight = bodyHeight((ControlSectionDefine) c);
                    } else if (c.getType() == ControlType.Footer) {
                        Footer f = readFooter((ControlFooter) c);
                        if (f != null) footers.add(f);
                    } else if (c.getType() == ControlType.Table) {
                        ControlTable ct = (ControlTable) c;
                        (isOverlayCandidate(ct) ? floating : inline).add(ct);
                    }
                }
                if (inline.isEmpty()) { inline.addAll(floating); floating.clear(); }
                for (int k = 0; k < inline.size(); k++) {
                    hasTable = true;
                    List<ControlTable> rejected = new ArrayList<>();
                    Entry e = new Entry();
                    e.breakBefore = pendingBreak;
                    e.bodyHeight = bodyHeight;
                    e.table = buildTable(inline.get(k), pendingTitle, k == 0 ? floating : List.of(), rejected);
                    entries.add(e);
                    pendingTitle = null;
                    pendingBreak = false;
                    for (ControlTable r : rejected) {          // 겹쳐 놓을 수 없는 떠 있는 표는 아래에 따로
                        Entry e2 = new Entry();
                        e2.bodyHeight = bodyHeight;
                        e2.table = buildTable(r, null, List.of(), new ArrayList<>());
                        entries.add(e2);
                    }
                }
            }
            if (!hasTable) {
                String t = paragraphText(p);
                if (!t.isEmpty()) pendingTitle = t;
            }
        }
    }

    private boolean forcesPageBreak(Paragraph p) {
        try {
            if (p.getHeader().getDivideSort().isDividePage()) return true;
            int id = p.getHeader().getParaShapeId();
            return id >= 0 && id < paraShapes.size() && paraShapes.get(id).getProperty1().isSplitPageBeforePara();
        } catch (Exception e) {
            return false;
        }
    }

    private static long bodyHeight(ControlSectionDefine sd) {
        try {
            PageDef pd = sd.getPageDef();
            long h = pd.getPaperHeight() - pd.getTopMargin() - pd.getBottomMargin()
                    - pd.getHeaderMargin() - pd.getFooterMargin();
            return h > 10000 ? h : DEFAULT_BODY_HEIGHT;
        } catch (Exception e) {
            return DEFAULT_BODY_HEIGHT;
        }
    }

    // ---------------------------------------------------------------- 페이지 그룹
    private List<Table> group() {
        List<Table> out = new ArrayList<>();
        List<Entry> cur = new ArrayList<>();
        long acc = 0;
        int groupNo = 0;
        for (Entry e : entries) {
            long h = e.table.heightHu;
            boolean overflow = !cur.isEmpty() && acc + h > e.bodyHeight * TOLERANCE;
            if (!cur.isEmpty() && (e.breakBefore || overflow || !opts.mergePageTables)) {
                flush(cur, ++groupNo, out);
                cur = new ArrayList<>();
                acc = 0;
            }
            cur.add(e);
            acc += h;
        }
        if (!cur.isEmpty()) flush(cur, ++groupNo, out);
        Footer footer = chooseFooter();
        for (Table t : out) t.footer = footer;
        return out;
    }

    private void flush(List<Entry> group, int groupNo, List<Table> out) {
        List<Table> parts = new ArrayList<>();
        for (Entry e : group) parts.add(e.table);
        String title = group.get(0).table.title;
        out.add(Table.stack(groupNo, title, parts));
    }

    // ---------------------------------------------------------------- 꼬리말 / 그림 / 서식
    /** 꼬리말 컨트롤 → Footer. 쪽번호만 있는 꼬리말은 null. */
    private Footer readFooter(ControlFooter cf) {
        StringBuilder sb = new StringBuilder();
        Img logo = null;
        var pl = cf.getParagraphList();
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            String t = cleanup(rawText(p)).replace('\n', ' ');
            if (!t.isBlank()) { if (sb.length() > 0) sb.append(' '); sb.append(t); }
            if (logo == null) {
                List<Img> imgs = imagesOf(p);
                if (!imgs.isEmpty()) logo = imgs.get(0);
            }
        }
        String text = sb.toString().trim();
        if (text.length() <= 3 && logo == null) return null;
        String[] parts = text.split("\\s{3,}");
        String left = parts[0].trim();
        String right = parts.length > 1 ? parts[parts.length - 1].trim() : "";
        return new Footer(left, right, logo);
    }

    /** 문서코드(파일명 앞 T-xxxx-xx-xx)가 들어있는 꼬리말 우선, 없으면 마지막 꼬리말. */
    private Footer chooseFooter() {
        if (footers.isEmpty()) return null;
        if (!fileCode.isEmpty())
            for (Footer f : footers) if (f.left.contains(fileCode)) return f;
        return footers.get(footers.size() - 1);
    }

    /** 문단 안의 그림 컨트롤들을 Img 로 변환. */
    private List<Img> imagesOf(Paragraph p) {
        List<Img> out = new ArrayList<>();
        if (!opts.includePictures) return out;
        if (p.getControlList() == null) return out;
        for (Control c : p.getControlList()) {
            if (!(c instanceof ControlPicture)) continue;
            try {
                ControlPicture pic = (ControlPicture) c;
                int binId = pic.getShapeComponentPicture().getPictureInfo().getBinItemID();
                var list = hwp.getBinData() == null ? null : hwp.getBinData().getEmbeddedBinaryDataList();
                if (list == null) continue;
                String prefix = String.format("BIN%04X", binId).toLowerCase();
                for (var d : list) {
                    String n = d.getName() == null ? "" : d.getName().toLowerCase();
                    if (n.startsWith(prefix) && d.getData() != null) {
                        String ext = n.contains(".") ? n.substring(n.lastIndexOf('.') + 1) : "";
                        out.add(new Img(d.getData(), ext, pic.getHeader().getWidth(), pic.getHeader().getHeight()));
                        break;
                    }
                }
            } catch (Exception ignored) { }
        }
        return out;
    }

    /** 셀의 첫 번째 글자가 있는 문단 기준으로 글자 크기/굵기/색/정렬을 읽는다. */
    private void applyFormat(Cell cell, kr.dogfoot.hwplib.object.bodytext.control.table.Cell src) {
        var pl = src.getParagraphList();
        Paragraph target = null;
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            if (!rawText(p).isBlank()) { target = p; break; }
        }
        for (int i = 0; i < pl.getParagraphCount(); i++) cell.images.addAll(imagesOf(pl.getParagraph(i)));
        try {
            var va = src.getListHeader().getProperty().getTextVerticalAlignment();
            if (va != null) cell.vAlign = switch (va) {
                case Top -> Cell.VAlign.TOP;
                case Bottom -> Cell.VAlign.BOTTOM;
                default -> Cell.VAlign.CENTER;
            };
        } catch (Exception ignored) { }
        if (target == null) return;
        applyParaFormat(cell, target);
    }

    /** 문단의 첫 글자 서식(크기/굵기/색)과 정렬을 셀에 적용. */
    private void applyParaFormat(Cell cell, Paragraph target) {
        try {
            var pairs = target.getCharShape().getPositonShapeIdPairList();
            if (pairs != null && !pairs.isEmpty()) {
                int id = (int) pairs.get(0).getShapeId();
                if (id >= 0 && id < charShapes.size()) {
                    CharShape cs = charShapes.get(id);
                    cell.fontPt = cs.getBaseSize() / 100.0;
                    cell.bold = cs.getProperty().isBold();
                    var col = cs.getCharColor();
                    if (col != null) {
                        int rgb = ((col.getR() & 0xFF) << 16) | ((col.getG() & 0xFF) << 8) | (col.getB() & 0xFF);
                        if (rgb != 0) cell.fontRgb = rgb;
                    }
                }
            }
        } catch (Exception ignored) { }
        Cell.HAlign al = alignOf(target);
        if (al != null) cell.hAlign = al;
    }

    private Cell.HAlign alignOf(Paragraph p) {
        try {
            int sid = p.getHeader().getParaShapeId();
            if (sid >= 0 && sid < paraShapes.size()) {
                var al = paraShapes.get(sid).getProperty1().getAlignment();
                if (al != null) return switch (al) {
                    case Left, Justify -> Cell.HAlign.LEFT;
                    case Right -> Cell.HAlign.RIGHT;
                    case Center -> Cell.HAlign.CENTER;
                    default -> Cell.HAlign.DISTRIBUTED;
                };
            }
        } catch (Exception ignored) { }
        return null;
    }

    // ---------------------------------------------------------------- 표 변환
    /** HWP 셀 → 모델 셀(텍스트 + 첫 글자 서식 + 그림). */
    private Cell baseCell(kr.dogfoot.hwplib.object.bodytext.control.table.Cell c) {
        ListHeaderForCell h = c.getListHeader();
        var pl = c.getParagraphList();
        // 문단별로 정리해 앞뒤 빈 문단을 버리고 '\n' 으로 잇는다(문단 위치를 기록해 두었다가 서식이 다르면 Run 으로 남김)
        List<String> texts = new ArrayList<>();
        List<Paragraph> paras = new ArrayList<>();
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            paras.add(pl.getParagraph(i));
            texts.add(cleanup(rawText(pl.getParagraph(i))));
        }
        int from = 0, to = texts.size();
        while (from < to && texts.get(from).isBlank()) from++;
        while (to > from && texts.get(to - 1).isBlank()) to--;
        StringBuilder sb = new StringBuilder();
        List<int[]> spans = new ArrayList<>();
        for (int i = from; i < to; i++) {
            if (i > from) sb.append('\n');
            int s = sb.length();
            sb.append(texts.get(i));
            spans.add(new int[]{s, sb.length(), i});
        }
        Cell cell = new Cell(h.getRowIndex(), h.getColIndex(), h.getRowSpan(), h.getColSpan(),
                sb.toString(), h.getWidth(), h.getHeight(), bgColor(h.getBorderFillId()));
        applyFormat(cell, c);
        if (spans.size() > 1) {
            List<Cell.Run> runs = new ArrayList<>();
            boolean differ = false;
            Cell ref = null;
            for (int[] sp : spans) {
                Cell tmp = new Cell(0, 0, 1, 1, "", 0, 0, null);
                applyParaFormat(tmp, paras.get(sp[2]));
                double pt = tmp.fontPt > 0 ? tmp.fontPt : (cell.fontPt > 0 ? cell.fontPt : 10);
                runs.add(new Cell.Run(sp[0], sp[1], pt, tmp.bold, tmp.fontRgb));
                if (sp[1] > sp[0]) {
                    if (ref == null) ref = tmp;
                    else if (Math.abs(ref.fontPt - tmp.fontPt) > 0.01 || ref.bold != tmp.bold
                            || !java.util.Objects.equals(ref.fontRgb, tmp.fontRgb)) differ = true;
                }
            }
            if (differ) cell.runs = runs;
        }
        return cell;
    }

    /**
     * 표 1개를 Table 로 변환.
     * - 셀 안에 중첩 표가 있거나 겹쳐 놓을 떠 있는 표(overlays)가 있으면 레이아웃 경로(문단·중첩표를 세로로 펼침).
     * - 아니면 기존 격자 경로.
     * 겹칠 수 없는 overlay 는 rejected 에 담아 호출자가 따로 처리한다.
     */
    private Table buildTable(ControlTable ct, String prevParagraph, List<ControlTable> overlays, List<ControlTable> rejected) {
        if (!containsTable(ct) && !hasTallCell(ct) && overlays.isEmpty()) {
            int rows = ct.getTable().getRowCount();
            int cols = ct.getTable().getColumnCount();
            List<Cell> cells = new ArrayList<>();
            for (Row row : ct.getRowList())
                for (kr.dogfoot.hwplib.object.bodytext.control.table.Cell c : row.getCellList()) cells.add(baseCell(c));
            String title = prevParagraph != null && prevParagraph.length() <= MAX_TITLE ? prevParagraph : firstCellTitle(cells);
            Table t = new Table(0, 0, title, rows, cols);
            t.cells.addAll(cells);
            t.heightHu = t.totalHeight();
            return t;
        }
        Layout l = layoutTable(ct);
        List<Piece> pieces = new ArrayList<>(l.pieces);
        for (ControlTable a : overlays) {
            boolean ok = applyOverlay(pieces, a);
            if (!ok) rejected.add(a);
            if (System.getProperty("te.debug") != null) System.err.println("overlay " + (ok ? "적용" : "거부(따로 배치)"));
        }
        String title = prevParagraph != null && prevParagraph.length() <= MAX_TITLE ? prevParagraph : firstCellTitle(l.baseCells);
        Table res = regrid(title, pieces);
        res.heightHu = l.hwpH;          // 페이지 분할은 원본 높이 기준
        return res;
    }

    // ---------------------------------------------------------------- 레이아웃 (중첩표/문단 펼치기)
    private static final long GRID_TOL_X = 600, GRID_TOL_Y = 300, MAX_ROW_HU = 36000, SPLIT_ROW_HU = 30000;

    /** 절대 좌표(HWPUNIT)의 사각형 조각 = 최종 시트의 (병합)셀 1개. */
    private static class Piece {
        final long x0, y0, x1, y1;
        final Cell cell;
        Piece(long x0, long y0, long x1, long y1, Cell cell) { this.x0 = x0; this.y0 = y0; this.x1 = x1; this.y1 = y1; this.cell = cell; }
        Piece shifted(long dx, long dy) { return new Piece(x0 + dx, y0 + dy, x1 + dx, y1 + dy, cell); }
        boolean blank() { return cell.text.isBlank() && cell.images.isEmpty(); }
    }

    private static class Layout {
        final List<Piece> pieces = new ArrayList<>();
        final List<Cell> baseCells = new ArrayList<>();
        long w, h;
        long hwpH;      // 성장 전(원본 HWP) 표 높이: 페이지 분할 추정용
    }

    /** 셀 안에 세로로 쌓이는 블록: 문단 1개(cell) 또는 중첩 표(table). */
    private static class Block {
        Cell cell;
        Layout table;
        long h, offX;
    }

    /** 셀 안에 중첩표가 있거나, 너무 커서 한 행(409pt)에 담을 수 없는 셀 → 문단 행으로 펼친다. */
    private static boolean isComplex(kr.dogfoot.hwplib.object.bodytext.control.table.Cell c) {
        return containsTable(c.getParagraphList()) || c.getListHeader().getHeight() > MAX_ROW_HU;
    }

    private static boolean hasTallCell(ControlTable ct) {
        for (Row row : ct.getRowList())
            for (var c : row.getCellList()) if (c.getListHeader().getHeight() > MAX_ROW_HU) return true;
        return false;
    }

    private static boolean containsTable(ControlTable ct) {
        for (Row row : ct.getRowList())
            for (var c : row.getCellList()) if (containsTable(c.getParagraphList())) return true;
        return false;
    }

    private static boolean containsTable(ParagraphListInterface pl) {
        for (int i = 0; i < pl.getParagraphCount(); i++) if (!tablesOf(pl.getParagraph(i)).isEmpty()) return true;
        return false;
    }

    private static List<ControlTable> tablesOf(Paragraph p) {
        List<ControlTable> out = new ArrayList<>();
        if (p.getControlList() != null)
            for (Control c : p.getControlList()) if (c.getType() == ControlType.Table) out.add((ControlTable) c);
        return out;
    }

    /** 글자처럼 취급하지 않고 문단 기준으로 떠 있는 표 → 같은 문단의 다른 표 위에 겹쳐 놓는 후보. */
    private static boolean isOverlayCandidate(ControlTable ct) {
        try {
            var gh = (kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.CtrlHeaderGso) ct.getHeader();
            var pr = gh.getProperty();
            String v = pr.getVertRelTo().name(), hz = pr.getHorzRelTo().name();
            return !pr.isLikeWord() && v.equals("Para") && (hz.equals("Column") || hz.equals("Para"));
        } catch (Exception e) {
            return false;
        }
    }

    /** 표 1개를 (0,0) 기준 조각들로 배치. 셀 안 중첩 표/문단은 세로로 펼치고, 모자라는 행 높이는 늘린다. */
    private Layout layoutTable(ControlTable ct) {
        int rows = ct.getTable().getRowCount(), cols = ct.getTable().getColumnCount();
        List<kr.dogfoot.hwplib.object.bodytext.control.table.Cell> srcs = new ArrayList<>();
        Layout out = new Layout();
        for (Row row : ct.getRowList())
            for (var c : row.getCellList()) { srcs.add(c); out.baseCells.add(baseCell(c)); }
        Table tmp = new Table(0, 0, "", rows, cols);
        tmp.cells.addAll(out.baseCells);
        long[] cw = tmp.colWidths();
        long[] rh = tmp.rowHeights().clone();
        for (int i = 0; i < rows; i++) if (rh[i] <= 0) rh[i] = 1500;
        for (long v : rh) out.hwpH += v;

        int n = srcs.size();
        List<List<Block>> blocks = new ArrayList<>();
        for (int i = 0; i < n; i++)
            blocks.add(isComplex(srcs.get(i)) ? buildBlocks(srcs.get(i), out.baseCells.get(i)) : null);

        Integer[] ord = new Integer[n];
        for (int i = 0; i < n; i++) ord[i] = i;
        java.util.Arrays.sort(ord, java.util.Comparator.comparingInt(i -> out.baseCells.get(i).rowSpan));
        for (int i : ord) {
            if (blocks.get(i) == null) continue;
            Cell b = out.baseCells.get(i);
            if (b.row >= rows) continue;
            long need = 0;
            for (Block bl : blocks.get(i)) need += bl.h;
            int r1 = Math.min(rows, b.row + b.rowSpan) - 1;
            long have = 0;
            for (int r = b.row; r <= r1; r++) have += rh[r];
            if (need > have) rh[r1] += need - have;
        }
        long[] X = new long[cols + 1], Y = new long[rows + 1];
        for (int i = 0; i < cols; i++) X[i + 1] = X[i] + cw[i];
        for (int i = 0; i < rows; i++) Y[i + 1] = Y[i] + rh[i];
        out.w = X[cols];
        out.h = Y[rows];

        for (int i = 0; i < n; i++) {
            Cell b = out.baseCells.get(i);
            if (b.row >= rows || b.col >= cols) continue;
            int c1 = Math.min(cols, b.col + b.colSpan), r1 = Math.min(rows, b.row + b.rowSpan);
            long x0 = X[b.col], x1 = X[c1], y0 = Y[b.row], y1 = Y[r1];
            List<Block> bl = blocks.get(i);
            if (bl == null) { out.pieces.add(new Piece(x0, y0, x1, y1, b)); continue; }
            emitCell(out.pieces, bl, b, x0, y0, x1, y1);
        }
        return out;
    }

    /** 복합 셀(문단+중첩표)을 사각형 [x0,x1]x[y0,y1] 안에 위에서 아래로 배치. */
    private void emitCell(List<Piece> out, List<Block> bl, Cell base, long x0, long y0, long x1, long y1) {
        long cur = y0;
        List<Piece> flow = new ArrayList<>();      // 문단/여백 조각(테두리 정리 대상)
        boolean firstIsFlow = !bl.isEmpty() && bl.get(0).cell != null;
        for (Block b : bl) {
            if (b.cell != null) {
                Piece p = new Piece(x0, cur, x1, cur + b.h, b.cell);
                b.cell.noBorder = Cell.NO_TOP | Cell.NO_BOTTOM;
                flow.add(p); out.add(p);
            } else {
                long ox = x0 + b.offX;
                for (Piece tp : b.table.pieces) out.add(tp.shifted(ox, cur));
                if (b.offX > GRID_TOL_X) out.add(spacer(base, x0, cur, ox, cur + b.h, Cell.NO_TOP | Cell.NO_BOTTOM | Cell.NO_RIGHT));
                long rest = x1 - (ox + b.table.w);
                if (rest > GRID_TOL_X) out.add(spacer(base, ox + b.table.w, cur, x1, cur + b.h, Cell.NO_TOP | Cell.NO_BOTTOM | Cell.NO_LEFT));
            }
            cur += b.h;
        }
        boolean lastIsFlow = !bl.isEmpty() && bl.get(bl.size() - 1).cell != null;
        if (y1 - cur > GRID_TOL_Y) {
            Cell fc = spacerCell(base, Cell.NO_TOP);
            Piece p = new Piece(x0, cur, x1, y1, fc);
            flow.add(p); out.add(p);
            lastIsFlow = true;
        }
        if (!flow.isEmpty()) {
            if (firstIsFlow) flow.get(0).cell.noBorder &= ~Cell.NO_TOP;
            if (lastIsFlow) flow.get(flow.size() - 1).cell.noBorder &= ~Cell.NO_BOTTOM;
        }
        // 셀 안 그림이 있으면 첫 문단 조각에 붙는다(buildBlocks 에서 처리)
    }

    private Piece spacer(Cell base, long x0, long y0, long x1, long y1, int noBorder) {
        return new Piece(x0, y0, x1, y1, spacerCell(base, noBorder));
    }

    private Cell spacerCell(Cell base, int noBorder) {
        Cell c = new Cell(0, 0, 1, 1, "", 0, 0, base.bgRgb);
        c.noBorder = noBorder;
        return c;
    }

    /** 셀의 문단들을 블록으로: 글이 있거나 표가 없는 문단 → 문단 블록, 문단 안의 표 → 표 블록. */
    private List<Block> buildBlocks(kr.dogfoot.hwplib.object.bodytext.control.table.Cell src, Cell base) {
        long avail = Math.max(1000, base.widthHu - 600);
        List<Block> out = new ArrayList<>();
        var pl = src.getParagraphList();
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            List<ControlTable> tabs = tablesOf(p);
            String text = cleanup(rawText(p));
            List<Img> imgs = imagesOf(p);
            if (!text.isBlank() || tabs.isEmpty() || !imgs.isEmpty()) {
                Cell tc = new Cell(0, 0, 1, 1, text, base.widthHu, 0, base.bgRgb);
                applyParaFormat(tc, p);
                tc.vAlign = Cell.VAlign.TOP;
                if (tc.hAlign == null) tc.hAlign = Cell.HAlign.LEFT;
                tc.images.addAll(imgs);
                Block b = new Block();
                b.cell = tc;
                b.h = estimateHeight(text, tc.fontPt > 0 ? tc.fontPt : 10, tc.bold, avail);
                if (!imgs.isEmpty()) b.h = Math.max(b.h, imgs.get(0).heightHu + 200);
                out.add(b);
            }
            Cell.HAlign al = alignOf(p);
            for (ControlTable nt : tabs) {
                Block b = new Block();
                b.table = layoutTable(nt);
                b.h = b.table.h;
                long free = Math.max(0, base.widthHu - b.table.w);
                b.offX = al == Cell.HAlign.CENTER ? free / 2 : al == Cell.HAlign.RIGHT ? free : 0;
                out.add(b);
            }
        }
        return out;
    }

    static long estimateHeight(String text, double pt, boolean bold, long availHu) {
        return kr.tableextract.model.TextMetrics.estimateHeight(text, pt, bold, availHu);
    }

    // ---------------------------------------------------------------- 떠 있는 표 겹치기
    /** 떠 있는 표를 pieces 위에 겹친다. 겹치는 곳이 전부 빈 조각이어야 성공(false 면 호출자가 따로 배치). */
    private boolean applyOverlay(List<Piece> pieces, ControlTable a) {
        long ax, ay;
        try {
            var gh = (kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.CtrlHeaderGso) a.getHeader();
            ax = gh.getxOffset(); ay = gh.getyOffset();
        } catch (Exception e) {
            return false;
        }
        Layout al = layoutTable(a);
        long rx0 = ax, ry0 = ay, rx1 = ax + al.w, ry1 = ay + al.h;
        List<Piece> hit = new ArrayList<>();
        for (Piece p : pieces)
            if (Math.min(p.x1, rx1) - Math.max(p.x0, rx0) > 100 && Math.min(p.y1, ry1) - Math.max(p.y0, ry0) > 100) hit.add(p);
        if (hit.isEmpty()) return false;          // 아무 칸과도 겹치지 않으면 겹침이 아님 → 따로 배치
        for (Piece p : hit) if (!p.blank()) return false;

        double scale = 1.0;
        {            // 한 칸 안에 들어가면 그 칸 너비에 맞춘다
            long cx0 = hit.get(0).x0, cx1 = hit.get(0).x1;
            boolean same = true;
            for (Piece p : hit) if (Math.abs(p.x0 - cx0) > 60 || Math.abs(p.x1 - cx1) > 60) same = false;
            if (same && Math.abs(rx0 - cx0) < 1500 && Math.abs(rx1 - cx1) < 1500 && al.w > 0) {
                scale = (double) (cx1 - cx0) / al.w;
                rx0 = cx0; rx1 = cx1;
            }
        }
        pieces.removeAll(hit);
        for (Piece p : hit) {
            if (ry0 - p.y0 > GRID_TOL_Y) pieces.add(new Piece(p.x0, p.y0, p.x1, ry0, clip(p.cell, Cell.NO_BOTTOM)));
            if (p.y1 - ry1 > GRID_TOL_Y) pieces.add(new Piece(p.x0, ry1, p.x1, p.y1, clip(p.cell, Cell.NO_TOP)));
            long m0 = Math.max(p.y0, ry0), m1 = Math.min(p.y1, ry1);
            if (rx0 - p.x0 > 1500) pieces.add(new Piece(p.x0, m0, rx0, m1, clip(p.cell, Cell.NO_TOP | Cell.NO_BOTTOM | Cell.NO_RIGHT)));
            if (p.x1 - rx1 > 1500) pieces.add(new Piece(rx1, m0, p.x1, m1, clip(p.cell, Cell.NO_TOP | Cell.NO_BOTTOM | Cell.NO_LEFT)));
        }
        for (Piece p : al.pieces)
            pieces.add(new Piece(rx0 + Math.round(p.x0 * scale), ay + p.y0, rx0 + Math.round(p.x1 * scale), ay + p.y1, p.cell));
        return true;
    }

    private static Cell clip(Cell c, int extraNoBorder) {
        Cell n = c.moved(0, 0, 1, 1);
        n.noBorder |= extraNoBorder;
        return n;
    }

    // ---------------------------------------------------------------- 조각 → 격자 표
    private Table regrid(String title, List<Piece> pieces) {
        java.util.TreeSet<Long> xv = new java.util.TreeSet<>(), yv = new java.util.TreeSet<>();
        for (Piece p : pieces) { xv.add(p.x0); xv.add(p.x1); yv.add(p.y0); yv.add(p.y1); }
        List<Long> xs = cluster(xv, GRID_TOL_X);
        List<Long> ys = splitTall(cluster(yv, GRID_TOL_Y));
        int cols = Math.max(1, xs.size() - 1), rows = Math.max(1, ys.size() - 1);
        Table t = new Table(0, 0, title, rows, cols);
        long[] cw = new long[cols], rh = new long[rows];
        for (int i = 0; i < cols && i + 1 < xs.size(); i++) cw[i] = xs.get(i + 1) - xs.get(i);
        for (int i = 0; i < rows && i + 1 < ys.size(); i++) rh[i] = ys.get(i + 1) - ys.get(i);
        t.colWidthOverride = cw;
        t.rowHeightOverride = rh;
        long total = 0;
        for (long v : rh) total += v;
        t.heightHu = total;

        List<Piece> sorted = new ArrayList<>(pieces);
        sorted.sort(java.util.Comparator.<Piece>comparingLong(p -> p.y0).thenComparingLong(p -> p.x0));
        boolean[][] used = new boolean[rows][cols];
        for (Piece p : sorted) {
            int s = nearestIdx(xs, p.x0), e = nearestIdx(xs, p.x1);
            int r0 = nearestIdx(ys, p.y0), r1 = nearestIdx(ys, p.y1);
            if (e <= s) e = s + 1;
            if (r1 <= r0) r1 = r0 + 1;
            if (s >= cols || r0 >= rows) continue;
            e = Math.min(e, cols); r1 = Math.min(r1, rows);
            if (used[r0][s]) continue;
            int ee = s;
            while (ee < e && !used[r0][ee]) ee++;
            e = ee;
            int rr = r0 + 1;
            outer:
            while (rr < r1) {
                for (int c = s; c < e; c++) if (used[rr][c]) break outer;
                rr++;
            }
            r1 = rr;
            for (int r = r0; r < r1; r++) for (int c = s; c < e; c++) used[r][c] = true;
            t.cells.add(p.cell.moved(r0, s, r1 - r0, e - s));
        }
        return t;
    }

    private static List<Long> cluster(java.util.TreeSet<Long> vals, long tol) {
        List<Long> out = new ArrayList<>();
        for (long v : vals) if (out.isEmpty() || v - out.get(out.size() - 1) > tol) out.add(v);
        return out;
    }

    /** 너무 높은 구간은 Excel 행 높이(409pt) 한도를 넘지 않게 여러 행으로 쪼갠다(셀은 병합되어 하나로 보임). */
    private static List<Long> splitTall(List<Long> ys) {
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < ys.size(); i++) {
            if (i > 0) {
                long a = ys.get(i - 1), b = ys.get(i), g = b - a;
                if (g > MAX_ROW_HU) {
                    int k = (int) Math.ceil(g / (double) SPLIT_ROW_HU);
                    for (int j = 1; j < k; j++) out.add(a + g * j / k);
                }
            }
            out.add(ys.get(i));
        }
        return out;
    }

    private static int nearestIdx(List<Long> g, long v) {
        int best = 0; long bd = Long.MAX_VALUE;
        for (int i = 0; i < g.size(); i++) {
            long d = Math.abs(g.get(i) - v);
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    /** 첫 행(가장 위 행)에서 첫 번째 비어있지 않은 셀의 첫 줄. */
    private static String firstCellTitle(List<Cell> cells) {
        Cell best = null;
        for (Cell c : cells) {
            if (c.text.isEmpty() || c.row != 0) continue;
            if (best == null || c.col < best.col) best = c;
        }
        if (best == null) return "";
        String line = best.text.split("\n", 2)[0].trim();
        return line.length() <= MAX_TITLE ? line : "";
    }

    private Integer bgColor(int borderFillId) {
        int idx = borderFillId - 1;
        if (idx < 0 || idx >= borderFills.size()) return null;
        try {
            var fi = borderFills.get(idx).getFillInfo();
            if (fi == null || fi.getType() == null || !fi.getType().hasPatternFill() || fi.getPatternFill() == null) return null;
            var c = fi.getPatternFill().getBackColor();
            if (c == null) return null;
            int rgb = ((c.getR() & 0xFF) << 16) | ((c.getG() & 0xFF) << 8) | (c.getB() & 0xFF);
            return rgb == 0xFFFFFF ? null : rgb;
        } catch (Exception e) {
            return null;
        }
    }

    private static String rawText(Paragraph p) {
        try {
            return p.getText() == null ? "" : p.getText().getNormalString(0);
        } catch (Exception e) {
            return "";
        }
    }

    private static String paragraphText(Paragraph p) {
        return cleanup(rawText(p)).replace('\n', ' ').trim();
    }

    /** 제어문자 제거, 줄 끝 공백 제거, 앞뒤 빈 줄 제거. */
    static String cleanup(String s) {
        s = s.replace("\r", "").replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "");
        String[] lines = s.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines[i].replaceAll("\\s+$", ""));
        }
        return sb.toString().replaceAll("^\\n+", "").replaceAll("\\n+$", "");
    }
}
