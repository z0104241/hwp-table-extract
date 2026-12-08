package kr.tableextract.tools;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.text.AttributedString;
import java.util.HashMap;
import java.util.Map;

/**
 * 개발용 미리보기: xlsx 의 각 시트를 Excel 없이(팝업 없이) 한 장의 PNG 로 그린다.
 * 사용: XlsxPreview &lt;xlsxDir&gt; &lt;outDir&gt;  →  outDir/&lt;파일명&gt;__NN.png (시트당 1장)
 * Excel 의 쪽 나눔은 재현하지 않고 시트 전체를 96dpi 로 그린다(인쇄 영역 = 내용).
 */
public class XlsxPreview {
    static final String FONT = "맑은 고딕";

    public static void main(String[] a) throws Exception {
        File[] files = new File(a[0]).listFiles((d, n) -> n.endsWith(".xlsx"));
        java.util.Arrays.sort(files);
        new File(a[1]).mkdirs();
        for (File f : files) {
            String base = f.getName().replaceFirst("\\.xlsx$", "");
            try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(f))) {
                for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                    BufferedImage img = render(wb.getSheetAt(i));
                    ImageIO.write(img, "png", new File(a[1], String.format("%s__%02d.png", base, i + 1)));
                }
                System.out.println("ok " + base + " sheets=" + wb.getNumberOfSheets());
            } catch (Exception e) {
                System.out.println("FAIL " + base + " " + e);
            }
        }
    }

    static BufferedImage render(XSSFSheet sh) {
        int lastRow = sh.getLastRowNum();
        int cols = 0;
        for (int r = 0; r <= lastRow; r++) if (sh.getRow(r) != null) cols = Math.max(cols, sh.getRow(r).getLastCellNum());
        double[] cx = new double[cols + 1], ry = new double[lastRow + 2];
        for (int c = 0; c < cols; c++) cx[c + 1] = cx[c] + (sh.isColumnHidden(c) ? 0 : sh.getColumnWidth(c) / 256.0 * 7 + 5);
        for (int r = 0; r <= lastRow; r++) {
            XSSFRow row = sh.getRow(r);
            ry[r + 1] = ry[r] + (row == null || row.getZeroHeight() ? 0 : row.getHeightInPoints() * 96 / 72.0);
        }
        int pad = 20, W = (int) Math.ceil(cx[cols]) + pad * 2, H = (int) Math.ceil(ry[lastRow + 1]) + pad * 2;
        BufferedImage img = new BufferedImage(Math.max(W, 10), Math.max(H, 10), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE); g.fillRect(0, 0, W, H);
        g.translate(pad, pad);

        Map<Long, CellRangeAddress> mergedTop = new HashMap<>();
        for (CellRangeAddress m : sh.getMergedRegions()) mergedTop.put(key(m.getFirstRow(), m.getFirstColumn()), m);

        // 1) 배경
        for (int r = 0; r <= lastRow; r++) {
            XSSFRow row = sh.getRow(r);
            if (row == null) continue;
            for (int c = 0; c < cols; c++) {
                XSSFCell cell = row.getCell(c);
                if (cell == null) continue;
                XSSFCellStyle st = cell.getCellStyle();
                if (st.getFillPattern() == FillPatternType.SOLID_FOREGROUND && st.getFillForegroundColorColor() != null) {
                    Color col = color(st.getFillForegroundXSSFColor(), null);
                    if (col != null) { g.setColor(col); g.fillRect((int) cx[c], (int) ry[r], (int) Math.ceil(cx[c + 1] - cx[c]), (int) Math.ceil(ry[r + 1] - ry[r])); }
                }
            }
        }
        // 2) 글자 (병합은 좌상단 셀 기준)
        for (int r = 0; r <= lastRow; r++) {
            XSSFRow row = sh.getRow(r);
            if (row == null) continue;
            for (int c = 0; c < cols; c++) {
                XSSFCell cell = row.getCell(c);
                if (cell == null || cell.getCellType() != org.apache.poi.ss.usermodel.CellType.STRING) continue;
                String text = cell.getStringCellValue();
                if (text.isEmpty()) continue;
                CellRangeAddress m = mergedTop.get(key(r, c));
                int r2 = m == null ? r : m.getLastRow(), c2 = m == null ? c : m.getLastColumn();
                drawText(g, cell, text, cx[c], ry[r], cx[c2 + 1], ry[r2 + 1]);
            }
        }
        // 3) 테두리
        for (int r = 0; r <= lastRow; r++) {
            XSSFRow row = sh.getRow(r);
            if (row == null) continue;
            for (int c = 0; c < cols; c++) {
                XSSFCell cell = row.getCell(c);
                if (cell == null) continue;
                XSSFCellStyle st = cell.getCellStyle();
                line(g, st.getBorderTop(), st.getTopBorderXSSFColor(), cx[c], ry[r], cx[c + 1], ry[r]);
                line(g, st.getBorderBottom(), st.getBottomBorderXSSFColor(), cx[c], ry[r + 1], cx[c + 1], ry[r + 1]);
                line(g, st.getBorderLeft(), st.getLeftBorderXSSFColor(), cx[c], ry[r], cx[c], ry[r + 1]);
                line(g, st.getBorderRight(), st.getRightBorderXSSFColor(), cx[c + 1], ry[r], cx[c + 1], ry[r + 1]);
            }
        }
        // 4) 그림
        XSSFDrawing dr = sh.getDrawingPatriarch();
        if (dr != null) for (XSSFShape s : dr.getShapes()) {
            if (!(s instanceof XSSFPicture p)) continue;
            try {
                XSSFClientAnchor an = p.getClientAnchor();
                double x1 = cx[Math.min(an.getCol1(), cols)] + an.getDx1() / 9525.0, y1 = ry[Math.min(an.getRow1(), lastRow + 1)] + an.getDy1() / 9525.0;
                double x2 = cx[Math.min(an.getCol2(), cols)] + an.getDx2() / 9525.0, y2 = ry[Math.min(an.getRow2(), lastRow + 1)] + an.getDy2() / 9525.0;
                BufferedImage pic = ImageIO.read(new ByteArrayInputStream(p.getPictureData().getData()));
                if (pic != null) g.drawImage(pic, (int) x1, (int) y1, (int) Math.max(1, x2 - x1), (int) Math.max(1, y2 - y1), null);
            } catch (Exception ignored) { }
        }
        g.dispose();
        return img;
    }

    static long key(int r, int c) { return ((long) r << 20) | c; }

    static Color color(XSSFColor c, Color def) {
        if (c == null) return def;
        byte[] rgb = c.getRGB();
        if (rgb == null) return def;
        return new Color(rgb[0] & 0xFF, rgb[1] & 0xFF, rgb[2] & 0xFF);
    }

    static void line(Graphics2D g, BorderStyle bs, XSSFColor c, double x1, double y1, double x2, double y2) {
        if (bs == null || bs == BorderStyle.NONE) return;
        float w = switch (bs) {
            case THICK -> 3f; case MEDIUM, MEDIUM_DASHED, MEDIUM_DASH_DOT, MEDIUM_DASH_DOT_DOT -> 2f; case HAIR -> 0.8f; default -> 1f;
        };
        float[] dash = switch (bs) {
            case DASHED, MEDIUM_DASHED -> new float[]{4, 3};
            case HAIR, DOTTED -> new float[]{1.5f, 1.5f};
            case DASH_DOT, MEDIUM_DASH_DOT, DASH_DOT_DOT, MEDIUM_DASH_DOT_DOT -> new float[]{4, 2, 1, 2};
            default -> null;
        };
        g.setColor(color(c, Color.BLACK));
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, dash, 0f));
        g.drawLine((int) Math.round(x1), (int) Math.round(y1), (int) Math.round(x2), (int) Math.round(y2));
        if (bs == BorderStyle.DOUBLE) {
            g.setStroke(new BasicStroke(1f));
            boolean horiz = y1 == y2;
            g.drawLine((int) Math.round(x1 + (horiz ? 0 : 3)), (int) Math.round(y1 + (horiz ? 3 : 0)), (int) Math.round(x2 + (horiz ? 0 : 3)), (int) Math.round(y2 + (horiz ? 3 : 0)));
        }
    }

    static Font font(XSSFFont f) {
        double px = f.getFontHeightInPoints() * 96 / 72.0;
        return new Font(FONT, f.getBold() ? Font.BOLD : Font.PLAIN, 1).deriveFont((float) px);
    }

    static void drawText(Graphics2D g, XSSFCell cell, String text, double x1, double y1, double x2, double y2) {
        XSSFCellStyle st = cell.getCellStyle();
        AttributedString as = new AttributedString(text);
        XSSFFont base = st.getFont();
        as.addAttribute(TextAttribute.FONT, font(base));
        as.addAttribute(TextAttribute.FOREGROUND, color(base.getXSSFColor(), Color.BLACK));
        XSSFRichTextString rt = cell.getRichStringCellValue();
        for (int i = 0; i < rt.numFormattingRuns(); i++) {
            int s = rt.getIndexOfFormattingRun(i), e = s + rt.getLengthOfFormattingRun(i);
            XSSFFont f = rt.getFontOfFormattingRun(i);
            if (f == null || e <= s) continue;
            as.addAttribute(TextAttribute.FONT, font(f), s, e);
            as.addAttribute(TextAttribute.FOREGROUND, color(f.getXSSFColor(), Color.BLACK), s, e);
        }
        double ind = st.getIndention() * 9;
        double left = x1 + 3 + ind, width = Math.max(10, x2 - x1 - 6 - ind);
        java.util.List<TextLayout> lines = new java.util.ArrayList<>();
        java.util.List<Double> widths = new java.util.ArrayList<>();
        double total = 0;
        // 문단(줄바꿈)마다 따로 줄바꿈 계산
        int pos = 0;
        for (String para : text.split("\n", -1)) {
            if (para.isEmpty()) {
                lines.add(new TextLayout(" ", font(base), g.getFontRenderContext())); widths.add(0.0);
                total += lines.get(lines.size() - 1).getAscent() + lines.get(lines.size() - 1).getDescent();
            } else {
                AttributedString pa = new AttributedString(as.getIterator(null, pos, pos + para.length()));
                LineBreakMeasurer lm = new LineBreakMeasurer(pa.getIterator(), g.getFontRenderContext());
                while (lm.getPosition() < para.length()) {
                    TextLayout tl = lm.nextLayout((float) width);
                    lines.add(tl); widths.add((double) tl.getAdvance());
                    total += tl.getAscent() + tl.getDescent() + tl.getLeading();
                }
            }
            pos += para.length() + 1;
        }
        double y = switch (st.getVerticalAlignment()) {
            case TOP -> y1 + 2;
            case BOTTOM -> y2 - total - 2;
            default -> y1 + Math.max(0, (y2 - y1 - total) / 2);
        };
        Shape oldClip = g.getClip();
        g.setClip(new Rectangle2D.Double(x1, y1, x2 - x1, y2 - y1));
        for (int i = 0; i < lines.size(); i++) {
            TextLayout tl = lines.get(i);
            double x = switch (st.getAlignment()) {
                case CENTER, DISTRIBUTED, CENTER_SELECTION -> x1 + 3 + ind + (width - widths.get(i)) / 2;
                case RIGHT -> x2 - 3 - widths.get(i);
                default -> left;
            };
            y += tl.getAscent();
            g.setColor(Color.BLACK);
            tl.draw(g, (float) x, (float) y);
            y += tl.getDescent() + tl.getLeading();
        }
        g.setClip(oldClip);
    }
}
