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
import kr.tableextract.model.Border;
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
    private static final long DEFAULT_BODY_WIDTH = 46000;

    private static class Entry {
        Table table;
        boolean breakBefore;
        long bodyHeight;
        boolean exact;            // 쪽 위치를 원본 줄 배치(LineSeg)로 알 수 있음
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

    /** 변환 경고를 함께 돌려받는 버전. */
    public static List<Table> extract(File file, kr.tableextract.excel.XlsxOptions options, List<String> warningsOut) throws Exception {
        HwpTableExtractor x = new HwpTableExtractor();
        if (options != null) x.opts = options;
        List<Table> r = x.run(file);
        if (warningsOut != null) warningsOut.addAll(x.warnings());
        return r;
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
        for (Section s : hwp.getBodyText().getSectionList()) { countShapes(s, 0); walkTop(s); }
        return group();
    }


    // ---------------------------------------------------------------- 경고 (사용자에게 보여줄 한 줄 메시지)
    private int shapeCount, skippedPics;

    /** 사용자에게 보여줄 경고(한국어 한 줄). 변환을 끝낸 뒤 호출. */
    public List<String> warnings() {
        List<String> w = new ArrayList<>();
        if (shapeCount > 0) w.add("그림이 아닌 도형·글상자 " + shapeCount + "개는 변환하지 못했습니다");
        if (skippedPics > 0) w.add("지원하지 않는 형식(EMF/WMF 등)의 그림 " + skippedPics + "개는 넣지 못했습니다");
        return w;
    }

    private void countShapes(ParagraphListInterface list, int depth) {
        if (list == null || depth > 6) return;
        for (int i = 0; i < list.getParagraphCount(); i++) {
            Paragraph p = list.getParagraph(i);
            if (p.getControlList() == null) continue;
            for (Control c : p.getControlList()) {
                if (c.getType() == ControlType.Gso && !(c instanceof ControlPicture)) shapeCount++;
                else if (c.getType() == ControlType.Table)
                    for (Row row : ((ControlTable) c).getRowList())
                        for (var cell : row.getCellList()) countShapes(cell.getParagraphList(), depth + 1);
            }
        }
    }
    // ---------------------------------------------------------------- 본문 순회
    private void walkTop(ParagraphListInterface list) {
        String pendingTitle = null;
        boolean pendingBreak = true;            // 구역 시작은 새 페이지
        long bodyHeight = DEFAULT_BODY_HEIGHT, bodyWidth = DEFAULT_BODY_WIDTH;
        long prevY = -1;                       // 앞 문단 마지막 줄의 세로 위치. 이보다 작아지면 새 쪽
        for (int i = 0; i < list.getParagraphCount(); i++) {
            Paragraph p = list.getParagraph(i);
            if (i > 0 && forcesPageBreak(p)) pendingBreak = true;
            boolean exact = false;
            try {
                var ls = p.getLineSeg() == null ? null : p.getLineSeg().getLineSegItemList();
                if (ls != null && !ls.isEmpty()) {
                    exact = true;
                    long y0 = ls.get(0).getLineVerticalPosition();
                    if (prevY >= 0 && y0 + 50 < prevY) pendingBreak = true;
                    prevY = ls.get(ls.size() - 1).getLineVerticalPosition();
                }
            } catch (Exception ignored) { }
            boolean hasTable = false;
            if (p.getControlList() != null) {
                List<ControlTable> inline = new ArrayList<>(), floating = new ArrayList<>();
                for (Control c : p.getControlList()) {
                    if (c.getType() == ControlType.SectionDefine) {
                        long[] box = bodyBox((ControlSectionDefine) c); bodyWidth = box[0]; bodyHeight = box[1];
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
                    e.exact = exact;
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
                if (opts.includeBodyText) {
                    Table bt = null;
                    try { bt = bodyParagraph(p, bodyWidth); } catch (Exception ignored) { }
                    if (bt != null) {
                        Entry e = new Entry();
                        e.breakBefore = pendingBreak;
                        e.bodyHeight = bodyHeight;
                        e.exact = exact;
                        e.table = bt;
                        entries.add(e);
                        pendingBreak = false;
                    }
                }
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

    /** {본문 너비, 본문 높이} (HWPUNIT). 용지 크기는 세로 기준으로 저장되고 가로 용지는 방향 값으로 구분된다. */
    private static long[] bodyBox(ControlSectionDefine sd) {
        try {
            PageDef pd = sd.getPageDef();
            long pw = pd.getPaperWidth(), ph = pd.getPaperHeight();
            if (pd.getProperty().getPaperDirection() == kr.dogfoot.hwplib.object.bodytext.control.sectiondefine.PaperDirection.Landscape) {
                long t = pw; pw = ph; ph = t;
            }
            long w = pw - pd.getLeftMargin() - pd.getRightMargin();
            long h = ph - pd.getTopMargin() - pd.getBottomMargin() - pd.getHeaderMargin() - pd.getFooterMargin();
            return new long[]{w > 10000 ? w : DEFAULT_BODY_WIDTH, h > 10000 ? h : DEFAULT_BODY_HEIGHT};
        } catch (Exception e) {
            return new long[]{DEFAULT_BODY_WIDTH, DEFAULT_BODY_HEIGHT};
        }
    }

    /** 문단의 줄 배치에서 구한 높이(HWPUNIT). 정보가 없으면 글자 수로 추정. */
    private long paraHeight(Paragraph p, Cell c) {
        try {
            var ls = p.getLineSeg() == null ? null : p.getLineSeg().getLineSegItemList();
            if (ls != null && !ls.isEmpty()) {
                var first = ls.get(0); var last = ls.get(ls.size() - 1);
                long h = last.getLineVerticalPosition() + last.getLineHeight() - first.getLineVerticalPosition();
                if (h > 0) return h;
            }
        } catch (Exception ignored) { }
        return (long) Math.max(1000, kr.tableextract.model.TextMetrics.estimateHeight(c, 10, c.widthHu));
    }

    /** 표 밖 본문 문단 1개 → 가로 전체를 차지하는 1칸짜리 표. 글자도 그림도 없으면 null. */
    private Table bodyParagraph(Paragraph p, long widthHu) {
        Cell c = paraCell(p, widthHu, null);
        if (c.text.trim().isEmpty() && c.images.isEmpty()) return null;
        long h = paraHeight(p, c);
        if (!c.images.isEmpty() && c.text.isEmpty()) {
            long ih = 0;
            for (var im : c.images) ih = Math.max(ih, im.heightHu);
            h = Math.max(h, ih);
        }
        Cell tc = new Cell(0, 0, 1, 1, c.text.trim().isEmpty() ? "" : c.text, widthHu, h, null).copyFormatFrom(c);
        Table t = new Table(0, 0, "", 1, 1);
        t.fullWidth = true;
        t.heightHu = h;
        t.cells.add(tc);
        return t;
    }

    // ---------------------------------------------------------------- 페이지 그룹
    private List<Table> group() {
        List<Table> out = new ArrayList<>();
        List<Entry> cur = new ArrayList<>();
        long acc = 0;
        int groupNo = 0;
        for (Entry e : entries) {
            long h = e.table.heightHu;
            boolean overflow = !e.exact && !cur.isEmpty() && acc + h > e.bodyHeight * TOLERANCE;      // 줄 배치를 알면 그 쪽 나눔을 그대로 따른다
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
        Table st = Table.stack(groupNo, title, parts);
        long sum = 0;
        for (Table p : parts) sum += p.heightHu;
        st.fitOnePage = sum <= group.get(0).bodyHeight * TOLERANCE;
        out.add(st);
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
                // 그림 번호 = DocInfo BinData 목록의 순번(1부터). 실제 저장 이름은 그 항목의 BinDataID
                int storage = binId;
                var bl = hwp.getDocInfo() == null ? null : hwp.getDocInfo().getBinDataList();
                if (bl != null && binId >= 1 && binId <= bl.size() && bl.get(binId - 1).getBinDataID() > 0)
                    storage = bl.get(binId - 1).getBinDataID();
                String prefix = String.format("BIN%04X", storage).toLowerCase();
                for (var d : list) {
                    String n = d.getName() == null ? "" : d.getName().toLowerCase();
                    if (n.startsWith(prefix) && d.getData() != null) {
                        String ext = n.contains(".") ? n.substring(n.lastIndexOf('.') + 1) : "";
                        if (ext.equals("emf") || ext.equals("wmf")) skippedPics++;
                        out.add(new Img(d.getData(), ext, pic.getHeader().getWidth(), pic.getHeader().getHeight()));
                        break;
                    }
                }
            } catch (Exception ignored) { }
        }
        return out;
    }

    // ---------------------------------------------------------------- 글자 서식 / 셀 변환
    /** 글자 서식(크기·굵기·색). */
    private static final class Fmt {
        final double pt;
        final boolean bold;
        final Integer rgb;
        Fmt(double pt, boolean bold, Integer rgb) { this.pt = pt; this.bold = bold; this.rgb = rgb; }
        boolean same(Fmt o) {
            return o != null && Math.abs(pt - o.pt) < 0.01 && bold == o.bold && java.util.Objects.equals(rgb, o.rgb);
        }
    }

    private final java.util.Map<Integer, Fmt> fmtCache = new java.util.HashMap<>();

    private Fmt fmtOf(int id) {
        if (id < 0 || id >= charShapes.size()) return null;
        return fmtCache.computeIfAbsent(id, k -> {
            CharShape cs = charShapes.get(k);
            Integer rgb = null;
            var col = cs.getCharColor();
            if (col != null) {
                int v = ((col.getR() & 0xFF) << 16) | ((col.getG() & 0xFF) << 8) | (col.getB() & 0xFF);
                if (v != 0) rgb = v;
            }
            return new Fmt(cs.getBaseSize() / 100.0, cs.getProperty().isBold(), rgb);
        });
    }

    /** 글자별 서식을 함께 모으는 텍스트 버퍼. */
    private static final class Rich {
        final StringBuilder sb = new StringBuilder();
        final List<Fmt> fm = new ArrayList<>();

        void add(char ch, Fmt f) { sb.append(ch); fm.add(f); }

        void add(String s, Fmt f) { for (int i = 0; i < s.length(); i++) add(s.charAt(i), f); }

        /** 줄 끝 공백 제거 + 앞뒤 빈 줄 제거. */
        void finish() {
            StringBuilder nsb = new StringBuilder();
            List<Fmt> nf = new ArrayList<>();
            int n = sb.length(), ls = 0;
            for (int i = 0; i <= n; i++) {
                if (i == n || sb.charAt(i) == '\n') {
                    int e = i;
                    while (e > ls && Character.isWhitespace(sb.charAt(e - 1))) e--;
                    for (int k = ls; k < e; k++) { nsb.append(sb.charAt(k)); nf.add(fm.get(k)); }
                    if (i < n) { nsb.append('\n'); nf.add(fm.get(i)); }
                    ls = i + 1;
                }
            }
            int a = 0, b = nsb.length();
            while (a < b && nsb.charAt(a) == '\n') a++;
            while (b > a && nsb.charAt(b - 1) == '\n') b--;
            sb.setLength(0);
            sb.append(nsb, a, b);
            fm.clear();
            fm.addAll(nf.subList(a, b));
        }

        String text() { return sb.toString(); }

        /** 글자가 있는 첫 위치의 서식(없으면 첫 글자). */
        Fmt firstFmt() {
            for (int i = 0; i < sb.length(); i++) if (!Character.isWhitespace(sb.charAt(i)) && fm.get(i) != null) return fm.get(i);
            return fm.isEmpty() ? null : fm.get(0);
        }

        /** 글자 서식이 서로 다를 때만 구간 목록, 같으면 null. */
        List<Cell.Run> runs(Fmt def) {
            Fmt first = null;
            boolean differ = false;
            for (int i = 0; i < sb.length(); i++) {
                if (Character.isWhitespace(sb.charAt(i))) continue;
                Fmt f = fm.get(i) != null ? fm.get(i) : def;
                if (first == null) first = f;
                else if (first == null || !first.same(f)) differ = true;
            }
            if (!differ) return null;
            List<Cell.Run> out = new ArrayList<>();
            int s = 0;
            for (int i = 1; i <= sb.length(); i++) {
                Fmt a = fm.get(i - 1) != null ? fm.get(i - 1) : def;
                Fmt b = i < sb.length() ? (fm.get(i) != null ? fm.get(i) : def) : null;
                if (i == sb.length() || b == null || !a.same(b)) {
                    if (a != null) out.add(new Cell.Run(s, i, a.pt, a.bold, a.rgb));
                    s = i;
                }
            }
            return out;
        }
    }

    /** 문단의 글자를 (서식 위치에 맞춰) 버퍼에 추가. */
    private void appendPara(Rich rb, Paragraph p) {
        if (p.getText() == null) return;
        var pairs = p.getCharShape() == null ? null : p.getCharShape().getPositonShapeIdPairList();
        int pi = 0, pos = 0;
        Fmt cur = (pairs == null || pairs.isEmpty()) ? null : fmtOf((int) pairs.get(0).getShapeId());
        for (var ch : p.getText().getCharList()) {
            while (pairs != null && pi + 1 < pairs.size() && pairs.get(pi + 1).getPosition() <= pos) {
                pi++;
                cur = fmtOf((int) pairs.get(pi).getShapeId());
            }
            int code = ch.getCode();
            switch (ch.getType()) {
                case Normal -> { if (code >= 32) rb.add((char) code, cur); }
                case ControlChar -> {
                    if (code == 10) rb.add('\n', cur);
                    else if (code == 30 || code == 31) rb.add(' ', cur);
                    else if (code == 24) rb.add('-', cur);
                }
                case ControlInline -> { if (code == 9) rb.add("    ", cur); }
                default -> { }
            }
            pos += ch.getCharSize();
        }
    }

    /** 셀에 글자 서식(첫 글자 기준) · 구간 서식 · 문단 정렬/들여쓰기 적용. */
    private void applyRich(Cell cell, Rich rb, Paragraph para) {
        Fmt f = rb.firstFmt();
        if (f != null) { cell.fontPt = f.pt; cell.bold = f.bold; cell.fontRgb = f.rgb; }
        cell.runs = rb.runs(f);
        if (para != null) {
            Cell.HAlign al = alignOf(para);
            if (al != null) cell.hAlign = al;
            cell.indentHu = indentOf(para);
        }
    }

    /** 본문/블록용 문단 1개 → 셀(테두리 없음, 위쪽 정렬). */
    private Cell paraCell(Paragraph p, long widthHu, Integer bg) {
        Rich rb = new Rich();
        appendPara(rb, p);
        rb.finish();
        Cell tc = new Cell(0, 0, 1, 1, rb.text(), widthHu, 0, bg);
        applyRich(tc, rb, p);
        tc.vAlign = Cell.VAlign.TOP;
        if (tc.hAlign == null) tc.hAlign = Cell.HAlign.LEFT;
        tc.images.addAll(imagesOf(p));
        return tc;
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

    private long indentOf(Paragraph p) {
        try {
            int sid = p.getHeader().getParaShapeId();
            if (sid >= 0 && sid < paraShapes.size()) {
                var ps = paraShapes.get(sid);
                return Math.max(0, ps.getLeftMargin() + Math.max(0, ps.getIndent()));
            }
        } catch (Exception ignored) { }
        return 0;
    }

    // ---------------------------------------------------------------- 테두리
    private void applyBorders(Cell cell, int borderFillId) {
        int idx = borderFillId - 1;
        if (idx < 0 || idx >= borderFills.size()) return;
        BorderFill bf = borderFills.get(idx);
        cell.top = border(bf.getTopBorder());
        cell.bottom = border(bf.getBottomBorder());
        cell.left = border(bf.getLeftBorder());
        cell.right = border(bf.getRightBorder());
    }

    private static Border border(kr.dogfoot.hwplib.object.docinfo.borderfill.EachBorder e) {
        try {
            if (e == null || e.getType() == null) return null;
            String t = e.getType().name();
            Border.Style st;
            switch (t) {
                case "None" -> { return null; }
                case "Dash" -> st = Border.Style.DASH;
                case "Dot", "CircleDot" -> st = Border.Style.DOT;
                case "DashDot" -> st = Border.Style.DASH_DOT;
                case "DashDotDot" -> st = Border.Style.DASH_DOT_DOT;
                case "LongDash" -> st = Border.Style.LONG_DASH;
                case "Double", "ThinThick", "ThickThin", "ThinThickThin" -> st = Border.Style.DOUBLE;
                default -> st = Border.Style.SOLID;
            }
            double mm = 0.12;
            if (e.getThickness() != null) {
                String n = e.getThickness().name();                  // MM0_12 → 0.12
                if (n.startsWith("MM")) mm = Double.parseDouble(n.substring(2).replace('_', '.'));
            }
            int rgb = 0;
            var c = e.getColor();
            if (c != null) rgb = ((c.getR() & 0xFF) << 16) | ((c.getG() & 0xFF) << 8) | (c.getB() & 0xFF);
            return new Border(st, mm, rgb);
        } catch (Exception ex) {
            return null;
        }
    }

    // ---------------------------------------------------------------- 표 변환
    /** HWP 셀 → 모델 셀(글자·서식·그림·테두리). */
    private Cell baseCell(kr.dogfoot.hwplib.object.bodytext.control.table.Cell c) {
        ListHeaderForCell h = c.getListHeader();
        var pl = c.getParagraphList();
        int n = pl.getParagraphCount();
        int from = 0, to = n;
        while (from < to && cleanup(rawText(pl.getParagraph(from))).isBlank()) from++;
        while (to > from && cleanup(rawText(pl.getParagraph(to - 1))).isBlank()) to--;
        Rich rb = new Rich();
        for (int i = from; i < to; i++) {
            if (i > from) rb.add('\n', null);
            appendPara(rb, pl.getParagraph(i));
        }
        rb.finish();
        Cell cell = new Cell(h.getRowIndex(), h.getColIndex(), h.getRowSpan(), h.getColSpan(),
                rb.text(), h.getWidth(), h.getHeight(), bgColor(h.getBorderFillId()));
        applyRich(cell, rb, from < to ? pl.getParagraph(from) : null);
        for (int i = 0; i < n; i++) cell.images.addAll(imagesOf(pl.getParagraph(i)));
        try {
            var va = h.getProperty().getTextVerticalAlignment();
            if (va != null) cell.vAlign = switch (va) {
                case Top -> Cell.VAlign.TOP;
                case Bottom -> Cell.VAlign.BOTTOM;
                default -> Cell.VAlign.CENTER;
            };
        } catch (Exception ignored) { }
        applyBorders(cell, h.getBorderFillId());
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
        List<Piece> flow = new ArrayList<>();      // 문단/여백 조각(위·아래 테두리 정리 대상)
        boolean firstIsFlow = !bl.isEmpty() && bl.get(0).cell != null;
        for (Block b : bl) {
            if (b.cell != null) {
                b.cell.left = base.left;           // 바깥 셀의 좌우 테두리만 이어 받는다(위·아래는 아래에서 처리)
                b.cell.right = base.right;
                Piece p = new Piece(x0, cur, x1, cur + b.h, b.cell);
                flow.add(p); out.add(p);
            } else {
                long ox = x0 + b.offX;
                for (Piece tp : b.table.pieces) out.add(tp.shifted(ox, cur));
                if (b.offX > GRID_TOL_X) out.add(spacer(base, x0, cur, ox, cur + b.h, Cell.LEFT));
                long rest = x1 - (ox + b.table.w);
                if (rest > GRID_TOL_X) out.add(spacer(base, ox + b.table.w, cur, x1, cur + b.h, Cell.RIGHT));
            }
            cur += b.h;
        }
        boolean lastIsFlow = !bl.isEmpty() && bl.get(bl.size() - 1).cell != null;
        if (y1 - cur > GRID_TOL_Y) {
            Piece p = new Piece(x0, cur, x1, y1, spacerCell(base, Cell.LEFT | Cell.RIGHT | Cell.BOTTOM | (bl.isEmpty() ? Cell.TOP : 0)));
            flow.add(p); out.add(p);
            lastIsFlow = false;                     // 마지막 아래 테두리는 위 filler 가 이미 가짐
        }
        if (!flow.isEmpty()) {
            if (firstIsFlow) flow.get(0).cell.top = base.top;
            if (lastIsFlow) flow.get(flow.size() - 1).cell.bottom = base.bottom;
        }
    }

    private Piece spacer(Cell base, long x0, long y0, long x1, long y1, int keepSides) {
        return new Piece(x0, y0, x1, y1, spacerCell(base, keepSides));
    }

    /** 바깥 셀의 배경색과, keepSides(TOP|BOTTOM|LEFT|RIGHT) 변의 테두리만 가진 빈 칸. */
    private Cell spacerCell(Cell base, int keepSides) {
        Cell c = new Cell(0, 0, 1, 1, "", 0, 0, base.bgRgb);
        if ((keepSides & Cell.TOP) != 0) c.top = base.top;
        if ((keepSides & Cell.BOTTOM) != 0) c.bottom = base.bottom;
        if ((keepSides & Cell.LEFT) != 0) c.left = base.left;
        if ((keepSides & Cell.RIGHT) != 0) c.right = base.right;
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
            Cell tc = paraCell(p, base.widthHu, base.bgRgb);
            if (!tc.text.isBlank() || tabs.isEmpty() || !tc.images.isEmpty()) {
                Block b = new Block();
                b.cell = tc;
                b.h = kr.tableextract.model.TextMetrics.estimateHeight(tc, 10, avail);
                if (!tc.images.isEmpty()) b.h = Math.max(b.h, tc.images.get(0).heightHu + 200);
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
            if (ry0 - p.y0 > GRID_TOL_Y) pieces.add(new Piece(p.x0, p.y0, p.x1, ry0, clip(p.cell, Cell.BOTTOM)));
            if (p.y1 - ry1 > GRID_TOL_Y) pieces.add(new Piece(p.x0, ry1, p.x1, p.y1, clip(p.cell, Cell.TOP)));
            long m0 = Math.max(p.y0, ry0), m1 = Math.min(p.y1, ry1);
            if (rx0 - p.x0 > 1500) pieces.add(new Piece(p.x0, m0, rx0, m1, clip(p.cell, Cell.TOP | Cell.BOTTOM | Cell.RIGHT)));
            if (p.x1 - rx1 > 1500) pieces.add(new Piece(rx1, m0, p.x1, m1, clip(p.cell, Cell.TOP | Cell.BOTTOM | Cell.LEFT)));
        }
        for (Piece p : al.pieces)
            pieces.add(new Piece(rx0 + Math.round(p.x0 * scale), ay + p.y0, rx0 + Math.round(p.x1 * scale), ay + p.y1, p.cell));
        return true;
    }

    private static Cell clip(Cell c, int clearSides) {
        return c.withoutSides(clearSides);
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
