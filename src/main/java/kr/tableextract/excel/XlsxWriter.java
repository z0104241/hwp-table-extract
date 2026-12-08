package kr.tableextract.excel;

import kr.tableextract.model.Border;
import kr.tableextract.model.Cell;
import kr.tableextract.model.Footer;
import kr.tableextract.model.Img;
import kr.tableextract.model.Table;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCol;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCols;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTSheetFormatPr;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorksheet;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STSheetViewType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 표 목록 → xlsx (표당 시트 1개). 양식: docs/02-excel-format.md */
public class XlsxWriter {
    // ---- 양식 상수 (ExcelStyleSpec)
    static final String FONT_NAME = "맑은 고딕";
    static final double DEFAULT_PT = 10;
    static final double FOOTER_PT = 8;
    static final byte[] BORDER_RGB = {(byte) 0xBF, (byte) 0xBF, (byte) 0xBF};
    static final long LANDSCAPE_OVER_HU = 56000;
    static final double DEFAULT_ROW_PT = 15;
    static final double SPACER_PT = 6.6;
    static final double PX_PER_HU = 1.0 / 75.0;     // 96dpi

    public static void write(List<Table> tables, File out) throws Exception {
        write(tables, out, new XlsxOptions());
    }

    public static void write(List<Table> tables, File out, XlsxOptions opts) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            SheetNamer namer = new SheetNamer(opts);
            Ctx ctx = new Ctx(wb, opts);
            for (Table t : tables) writeSheet(ctx, namer.nameFor(t), t);
            try (OutputStream os = new FileOutputStream(out)) {
                wb.write(os);
            }
        }
    }

    /** 워크북 단위 캐시. */
    private static class Ctx {
        final XSSFWorkbook wb;
        final Map<String, XSSFFont> fonts = new HashMap<>();
        final Map<String, XSSFCellStyle> styles = new HashMap<>();
        final XlsxOptions opts;
        Ctx(XSSFWorkbook wb, XlsxOptions opts) { this.wb = wb; this.opts = opts; }

        XSSFFont font(double pt, boolean bold, Integer rgb) {
            String key = pt + "|" + bold + "|" + rgb;
            return fonts.computeIfAbsent(key, k -> {
                XSSFFont f = wb.createFont();
                f.setFontName(FONT_NAME);
                f.setFontHeight(pt);
                f.setBold(bold);
                if (rgb != null) f.setColor(rgbColor(rgb));
                return f;
            });
        }
    }

    private static XSSFColor rgbColor(int rgb) {
        return new XSSFColor(new byte[]{(byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb}, null);
    }

    // ------------------------------------------------------------------ 시트
    private static void writeSheet(Ctx ctx, String name, Table t) {
        Sheet sh = ctx.wb.createSheet(name);
        sh.setDisplayGridlines(false);

        long[] cw = t.colWidths();
        double[] colPx = new double[t.cols];
        long total = 0;
        for (int c = 0; c < t.cols; c++) {
            total += cw[c];
            double chars = Math.max(2.0, (cw[c] * PX_PER_HU - 5) / 7.0);
            sh.setColumnWidth(c, (int) Math.min(255 * 256, chars * 256));
            colPx[c] = Math.round(chars * 7 + 5);
        }
        long[] rh = t.rowHeights();
        double[] rowPt = new double[t.rows];
        for (int r = 0; r < t.rows; r++) rowPt[r] = rh[r] > 0 ? Math.max(12, rh[r] / 100.0) : DEFAULT_ROW_PT;
        fitRowsToText(t, colPx, rowPt);
        for (int r = 0; r < t.rows; r++) {
            Row row = sh.createRow(r);
            rowPt[r] = Math.min(409, rowPt[r]);
            row.setHeightInPoints((float) rowPt[r]);
        }

        Border[][] hEdge = new Border[t.rows + 1][t.cols];      // hEdge[r][c] = r 번째 가로선(위쪽 경계)
        Border[][] vEdge = new Border[t.rows][t.cols + 1];      // vEdge[r][c] = c 번째 세로선(왼쪽 경계)
        for (Cell c : t.cells) {
            if (c.row >= t.rows || c.col >= t.cols) continue;
            int r2 = Math.min(t.rows - 1, c.row + c.rowSpan - 1);
            int c2 = Math.min(t.cols - 1, c.col + c.colSpan - 1);
            for (int cc = c.col; cc <= c2; cc++) {
                hEdge[c.row][cc] = Border.stronger(hEdge[c.row][cc], c.top);
                hEdge[r2 + 1][cc] = Border.stronger(hEdge[r2 + 1][cc], c.bottom);
            }
            for (int r = c.row; r <= r2; r++) {
                vEdge[r][c.col] = Border.stronger(vEdge[r][c.col], c.left);
                vEdge[r][c2 + 1] = Border.stronger(vEdge[r][c2 + 1], c.right);
            }
        }

        Drawing<?> drawing = null;
        for (Cell c : t.cells) {
            if (c.row >= t.rows || c.col >= t.cols) continue;
            int r2 = Math.min(t.rows - 1, c.row + c.rowSpan - 1);
            int c2 = Math.min(t.cols - 1, c.col + c.colSpan - 1);
            for (int r = c.row; r <= r2; r++) {
                Row row = sh.getRow(r);
                for (int cc = c.col; cc <= c2; cc++) {
                    org.apache.poi.ss.usermodel.Cell xc = row.createCell(cc);
                    xc.setCellStyle(style(ctx, c, hEdge[r][cc], hEdge[r + 1][cc], vEdge[r][cc], vEdge[r][cc + 1]));
                    if (r == c.row && cc == c.col && !c.text.isEmpty()) {
                        if (c.runs != null && ctx.opts.keepFormatting) {                       // 문단마다 글자 크기/굵기가 다른 셀 → 서식 있는 텍스트
                            org.apache.poi.xssf.usermodel.XSSFRichTextString rt = new org.apache.poi.xssf.usermodel.XSSFRichTextString(c.text);
                            for (Cell.Run run : c.runs)
                                if (run.end > run.start && run.end <= c.text.length()) rt.applyFont(run.start, run.end, ctx.font(run.pt, run.bold, run.rgb));
                            xc.setCellValue(rt);
                        } else xc.setCellValue(c.text);               // 항상 문자열
                    }
                }
            }
            if (r2 > c.row || c2 > c.col) sh.addMergedRegion(new CellRangeAddress(c.row, r2, c.col, c2));
            for (Img img : c.images) {
                if (drawing == null) drawing = sh.createDrawingPatriarch();
                double w = 0, h = 0;
                for (int i = c.col; i <= c2; i++) w += colPx[i];
                for (int i = c.row; i <= r2; i++) h += rowPt[i] * 96 / 72;
                placePicture(ctx, sh, drawing, img, colPx, rowPt, c.col, c.row, w, h, c.text.isEmpty());
            }
        }

        int lastRowIndex = t.rows - 1;
        if (ctx.opts.includeFooter && t.footer != null && !t.footer.isEmpty()) {
            lastRowIndex = t.rows + 1;           // 스페이서 + 꼬리 행
            if (drawing == null) drawing = sh.createDrawingPatriarch();
            writeFooter(ctx, sh, drawing, t, colPx, rowPt);
        }

        PrintSetup ps = sh.getPrintSetup();
        ps.setPaperSize(PrintSetup.A4_PAPERSIZE);
        ps.setLandscape(total > LANDSCAPE_OVER_HU);
        ps.setFitWidth((short) 1);
        ps.setFitHeight((short) (t.fitOnePage ? 1 : 0));
        sh.setFitToPage(true);
        sh.setHorizontallyCenter(true);
        sh.setMargin(PageMargin.LEFT, 0.4);
        sh.setMargin(PageMargin.RIGHT, 0.4);
        sh.setMargin(PageMargin.TOP, 0.6);
        sh.setMargin(PageMargin.BOTTOM, 0.4);
        if (ctx.opts.hideOutside) hideOutsideContent(ctx.wb, sh, t.cols, lastRowIndex);
    }

    /**
     * 행 높이는 고정(customHeight)이라 글이 잘릴 수 있다. 셀 글 내용이 차지할 높이를 추정해
     * 모자라는 행만 키운다. 병합 셀은 걸친 마지막 행을 키운다.
     */
    private static void fitRowsToText(Table t, double[] colPx, double[] rowPt) {
        List<Cell> order = new java.util.ArrayList<>(t.cells);
        order.sort(java.util.Comparator.comparingInt(c -> c.rowSpan));
        for (Cell c : order) {
            if (c.text.isEmpty() || c.row >= t.rows || c.col >= t.cols) continue;
            int r2 = Math.min(t.rows - 1, c.row + c.rowSpan - 1);
            int c2 = Math.min(t.cols - 1, c.col + c.colSpan - 1);
            double px = 0;
            for (int i = c.col; i <= c2; i++) px += colPx[i];
            long availHu = Math.round((px - 8) / PX_PER_HU);
            double need = kr.tableextract.model.TextMetrics.estimateHeight(c, DEFAULT_PT, availHu) / 100.0;
            double have = 0;
            for (int r = c.row; r <= r2; r++) have += rowPt[r];
            if (need > have + 1) rowPt[r2] += need - have;
        }
    }

    // ------------------------------------------------------------------ 내용 밖 숨기기
    /** 인쇄 영역을 내용으로 제한하고, 내용 아래 행·오른쪽 열을 숨기며, 페이지 나누기 미리보기로 연다. */
    private static void hideOutsideContent(XSSFWorkbook wb, Sheet sh, int cols, int lastRow) {
        wb.setPrintArea(wb.getSheetIndex(sh), 0, cols - 1, 0, lastRow);
        CTWorksheet ws = ((XSSFSheet) sh).getCTWorksheet();
        CTSheetFormatPr fp = ws.isSetSheetFormatPr() ? ws.getSheetFormatPr() : ws.addNewSheetFormatPr();
        fp.setDefaultRowHeight(DEFAULT_ROW_PT);
        fp.setZeroHeight(true);                   // 명시한 행 밖은 모두 숨김
        CTCols cs = ws.sizeOfColsArray() > 0 ? ws.getColsArray(0) : ws.addNewCols();
        CTCol hidden = cs.addNewCol();
        hidden.setMin(cols + 1);
        hidden.setMax(16384);
        hidden.setHidden(true);
        if (ws.getSheetViews() != null && ws.getSheetViews().sizeOfSheetViewArray() > 0)
            ws.getSheetViews().getSheetViewArray(0).setView(STSheetViewType.PAGE_BREAK_PREVIEW);
    }

    // ------------------------------------------------------------------ 꼬리말
    /** 본문 아래에: 스페이서 행 + [로고 | 문서코드 ........ A4 표기] 행. */
    private static void writeFooter(Ctx ctx, Sheet sh, Drawing<?> drawing, Table t, double[] colPx, double[] rowPt) {
        Footer f = t.footer;
        int cols = t.cols;
        int spacerRow = t.rows;
        int row = t.rows + 1;
        sh.createRow(spacerRow).setHeightInPoints((float) SPACER_PT);

        // 로고 크기: 높이 28pt 이내로 축소
        double logoW = 0, logoH = 0;
        if (f.logo != null && f.logo.widthHu > 0 && f.logo.heightHu > 0) {
            logoW = f.logo.widthHu * PX_PER_HU;
            logoH = f.logo.heightHu * PX_PER_HU;
            double maxH = 28 * 96 / 72.0;
            if (logoH > maxH) { logoW *= maxH / logoH; logoH = maxH; }
            double totalPx = 0;
            for (double p : colPx) totalPx += p;
            if (logoW > totalPx * 0.3) { logoH *= totalPx * 0.3 / logoW; logoW = totalPx * 0.3; }     // 열이 적은 시트에서 로고가 글을 밀어내지 않게
        }
        double rowHeightPt = Math.max(22, logoH * 72 / 96 + 4);
        Row xr = sh.createRow(row);
        xr.setHeightInPoints((float) rowHeightPt);

        // 열 배분: 로고 | 문서코드 | A4 표기
        int n1 = 0;
        if (f.logo != null) { double acc = 0; while (n1 < cols && acc < logoW + 4) acc += colPx[n1++]; }
        int n3 = 0;
        String left = f.left, right = f.right;
        if (!right.isBlank()) { double acc = 0; while (n3 < cols && acc < 115) acc += colPx[cols - 1 - n3++]; }
        if (n1 + n3 >= cols) {      // 열이 부족하면 오른쪽 글을 왼쪽에 합친다
            if (!right.isBlank()) left = (left + "   " + right).trim();
            right = ""; n3 = 0;
            if (n1 >= cols) n1 = Math.max(0, cols - 1);
        }
        int leftStart = n1, leftEnd = cols - n3 - 1, rightStart = cols - n3;
        double leftPx = 0;
        for (int c = leftStart; c <= leftEnd; c++) leftPx += colPx[c];
        double needPt = kr.tableextract.model.TextMetrics.estimateHeight(left, FOOTER_PT, false, Math.round((leftPx - 8) / PX_PER_HU)) / 100.0;
        if (needPt > rowHeightPt) { rowHeightPt = needPt; xr.setHeightInPoints((float) rowHeightPt); }

        XSSFCellStyle ls = footerStyle(ctx, HorizontalAlignment.LEFT);
        XSSFCellStyle rs = footerStyle(ctx, HorizontalAlignment.RIGHT);
        for (int c = 0; c < cols; c++) xr.createCell(c).setCellStyle(c >= rightStart && n3 > 0 ? rs : ls);
        if (!left.isBlank()) xr.getCell(leftStart).setCellValue(left);
        if (!right.isBlank() && n3 > 0) xr.getCell(rightStart).setCellValue(right);
        if (leftEnd > leftStart) sh.addMergedRegion(new CellRangeAddress(row, row, leftStart, leftEnd));
        if (n3 > 1) sh.addMergedRegion(new CellRangeAddress(row, row, rightStart, cols - 1));
        if (n1 > 1) sh.addMergedRegion(new CellRangeAddress(row, row, 0, n1 - 1));

        if (f.logo != null && logoW > 0) {
            double[] rp = new double[row + 1];
            System.arraycopy(rowPt, 0, rp, 0, rowPt.length);
            rp[spacerRow] = SPACER_PT; rp[row] = rowHeightPt;
            double w = 0;
            for (int i = 0; i < Math.max(1, n1); i++) w += colPx[i];
            placePicture(ctx, sh, drawing, f.logo, colPx, rp, 0, row, w, rowHeightPt * 96 / 72, true);
        }
    }

    private static XSSFCellStyle footerStyle(Ctx ctx, HorizontalAlignment al) {
        String key = "footer|" + al;
        return ctx.styles.computeIfAbsent(key, k -> {
            XSSFCellStyle s = ctx.wb.createCellStyle();
            s.setFont(ctx.font(FOOTER_PT, false, null));
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            s.setAlignment(al);
            return s;
        });
    }

    // ------------------------------------------------------------------ 그림
    /**
     * 셀(col,row 시작, 영역 areaW x areaH px) 안에 그림을 넣는다. HWP 표시 크기를 기준으로 하되
     * 영역보다 크면 비율을 유지해 축소한다. center=true 면 영역 중앙, 아니면 좌상단.
     */
    private static void placePicture(Ctx ctx, Sheet sh, Drawing<?> drawing, Img img, double[] colPx, double[] rowPt,
                                     int col, int row, double areaW, double areaH, boolean center) {
        byte[] png = null; int type = -1;
        try {
            byte[] d = img.data;
            if (d.length > 4 && (d[0] & 0xFF) == 0x89 && d[1] == 'P') { png = d; type = Workbook.PICTURE_TYPE_PNG; }
            else if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8) { png = d; type = Workbook.PICTURE_TYPE_JPEG; }
            else {
                BufferedImage bi = ImageIO.read(new ByteArrayInputStream(d));   // BMP/GIF 등 → PNG
                if (bi == null) return;
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                ImageIO.write(bi, "png", bo);
                png = bo.toByteArray(); type = Workbook.PICTURE_TYPE_PNG;
            }
        } catch (Exception e) {
            return;
        }
        double w = img.widthHu * PX_PER_HU, h = img.heightHu * PX_PER_HU;
        if (w <= 0 || h <= 0) return;
        double maxW = Math.max(8, areaW - 4), maxH = Math.max(8, areaH - 4);
        double scale = Math.min(1.0, Math.min(maxW / w, maxH / h));
        w *= scale; h *= scale;
        double x = center ? (areaW - w) / 2 : 2, y = center ? (areaH - h) / 2 : 2;

        int idx = ctx.wb.addPicture(png, type);
        ClientAnchor a = ctx.wb.getCreationHelper().createClientAnchor();
        a.setAnchorType(ClientAnchor.AnchorType.DONT_MOVE_AND_RESIZE);
        double[] rowPx = new double[rowPt.length];
        for (int i = 0; i < rowPt.length; i++) rowPx[i] = rowPt[i] * 96 / 72;
        int[] s1 = locate(colPx, col, x), s2 = locate(colPx, col, x + w);
        int[] r1 = locate(rowPx, row, y), r2 = locate(rowPx, row, y + h);
        a.setCol1(s1[0]); a.setDx1(s1[1]);
        a.setCol2(s2[0]); a.setDx2(s2[1]);
        a.setRow1(r1[0]); a.setDy1(r1[1]);
        a.setRow2(r2[0]); a.setDy2(r2[1]);
        drawing.createPicture(a, idx);
    }

    /** start 인덱스에서 offsetPx 만큼 이동한 위치 → {인덱스, 인덱스 내 EMU 오프셋}. */
    private static int[] locate(double[] sizes, int start, double offsetPx) {
        int i = start;
        double rem = offsetPx;
        while (i < sizes.length - 1 && rem >= sizes[i]) { rem -= sizes[i]; i++; }
        if (i == sizes.length - 1 && rem > sizes[i]) rem = sizes[i];
        return new int[]{i, (int) Math.round(rem * 9525)};
    }

    // ------------------------------------------------------------------ 셀 스타일
    private static XSSFCellStyle style(Ctx ctx, Cell c, Border top, Border bottom, Border left, Border right) {
        if (!ctx.opts.keepFormatting) c = plain(c);
        return styleOf(ctx, c, top, bottom, left, right);
    }

    /** 서식 재현을 끈 경우: 글자 서식/배경색을 지우고 위치·병합·테두리만 남긴다. */
    private static Cell plain(Cell c) {
        Cell n = new Cell(c.row, c.col, c.rowSpan, c.colSpan, c.text, c.widthHu, c.heightHu, null);
        n.vAlign = c.vAlign;
        return n;
    }

    static BorderStyle poiBorder(Border b) {
        if (b == null) return BorderStyle.NONE;
        boolean thick = b.mm >= 0.45, medium = b.mm >= 0.25;
        return switch (b.style) {
            case DOUBLE -> BorderStyle.DOUBLE;
            case DOT -> BorderStyle.HAIR;
            case DASH, LONG_DASH -> medium ? BorderStyle.MEDIUM_DASHED : BorderStyle.DASHED;
            case DASH_DOT -> medium ? BorderStyle.MEDIUM_DASH_DOT : BorderStyle.DASH_DOT;
            case DASH_DOT_DOT -> medium ? BorderStyle.MEDIUM_DASH_DOT_DOT : BorderStyle.DASH_DOT_DOT;
            default -> thick ? BorderStyle.THICK : medium ? BorderStyle.MEDIUM : BorderStyle.THIN;
        };
    }

    private static XSSFCellStyle styleOf(Ctx ctx, Cell c, Border top, Border bottom, Border left, Border right) {
        double pt = c.fontPt > 0 ? c.fontPt : DEFAULT_PT;
        HorizontalAlignment ha;
        if (c.hAlign != null) {
            ha = switch (c.hAlign) {
                case LEFT -> HorizontalAlignment.LEFT;
                case RIGHT -> HorizontalAlignment.RIGHT;
                case DISTRIBUTED -> HorizontalAlignment.DISTRIBUTED;
                default -> HorizontalAlignment.CENTER;
            };
        } else {
            ha = (c.text.contains("\n") || c.text.length() > 24) ? HorizontalAlignment.LEFT : HorizontalAlignment.CENTER;
        }
        VerticalAlignment va = c.vAlign == Cell.VAlign.TOP ? VerticalAlignment.TOP
                : c.vAlign == Cell.VAlign.BOTTOM ? VerticalAlignment.BOTTOM : VerticalAlignment.CENTER;
        int indent = (ha == HorizontalAlignment.LEFT && c.indentHu > 0) ? (int) Math.min(15, Math.max(1, Math.round(c.indentHu / 1000.0))) : 0;
        String key = pt + "|" + c.bold + "|" + c.fontRgb + "|" + c.bgRgb + "|" + ha + "|" + va + "|" + indent
                + "|" + top + "|" + bottom + "|" + left + "|" + right;
        return ctx.styles.computeIfAbsent(key, k -> {
            XSSFCellStyle s = ctx.wb.createCellStyle();
            s.setFont(ctx.font(pt, c.bold, c.fontRgb));
            s.setWrapText(true);
            s.setVerticalAlignment(va);
            s.setAlignment(ha);
            if (indent > 0) s.setIndention((short) indent);
            s.setBorderTop(poiBorder(top)); s.setBorderBottom(poiBorder(bottom));
            s.setBorderLeft(poiBorder(left)); s.setBorderRight(poiBorder(right));
            if (top != null) s.setTopBorderColor(rgbColor(top.rgb));
            if (bottom != null) s.setBottomBorderColor(rgbColor(bottom.rgb));
            if (left != null) s.setLeftBorderColor(rgbColor(left.rgb));
            if (right != null) s.setRightBorderColor(rgbColor(right.rgb));
            if (c.bgRgb != null) {
                s.setFillForegroundColor(rgbColor(c.bgRgb));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            return s;
        });
    }
}
