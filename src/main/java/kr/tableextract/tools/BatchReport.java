package kr.tableextract.tools;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.ParagraphListInterface;
import kr.dogfoot.hwplib.object.bodytext.control.*;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.tableextract.hwp.HwpTableExtractor;
import kr.tableextract.model.Cell;
import kr.tableextract.model.Table;

import java.io.File;
import java.io.PrintStream;
import java.util.*;

/**
 * F05 일괄 검증용: 원본 HWP 의 컨트롤 통계와 추출 결과를 나란히 출력한다.
 * 사용: gradlew batchReport -Pd=data -Po=out/f05.txt   (또는 java -cp ... BatchReport out.txt hwp...)
 */
public class BatchReport {
    public static void main(String[] a) throws Exception {
        PrintStream out = new PrintStream(new java.io.FileOutputStream(a[0]), true, "UTF-8");
        for (int i = 1; i < a.length; i++) report(new File(a[i]), out);
    }

    static void report(File f, PrintStream out) {
        out.println("===== " + f.getName());
        try {
            HWPFile hwp = HWPReader.fromFile(f.getPath());
            Map<String, Integer> top = new TreeMap<>(), all = new TreeMap<>();
            int[] textParas = {0}, textChars = {0}, tblTextChars = {0};
            int sections = 0;
            for (Section s : hwp.getBodyText().getSectionList()) {
                sections++;
                walk(s, 0, top, all, textParas, textChars, tblTextChars, true);
            }
            out.println("  sections=" + sections + " top=" + top);
            out.println("  all(재귀)=" + all);
            out.println("  표 밖 문단 " + textParas[0] + "개/" + textChars[0] + "자, 표 안 글자 " + tblTextChars[0]);
            List<Table> ts = HwpTableExtractor.extract(f);
            long outChars = 0; int imgs = 0;
            for (Table t : ts) {
                int tc = 0, im = 0, nonEmpty = 0;
                for (Cell c : t.cells) { tc += c.text == null ? 0 : c.text.replaceAll("\\s", "").length(); im += c.images.size(); if (c.text != null && !c.text.isBlank()) nonEmpty++; }
                outChars += tc; imgs += im;
                out.println(String.format("  - #%d.%d '%s' %dx%d cells=%d(text %d) 글자=%d img=%d h=%.1fcm footer=%s",
                        t.index, t.nestedIndex, t.title, t.rows, t.cols, t.cells.size(), nonEmpty, tc, im,
                        t.heightHu / 7200.0 * 2.54, t.footer != null && !t.footer.isEmpty()));
            }
            out.println("  추출 글자(공백제외)=" + outChars + " 그림=" + imgs);
        } catch (Throwable e) {
            out.println("  ERROR " + e);
        }
    }

    static void inc(Map<String, Integer> m, String k) { m.merge(k, 1, Integer::sum); }

    static void walk(ParagraphListInterface pl, int depth, Map<String, Integer> top, Map<String, Integer> all,
                     int[] textParas, int[] textChars, int[] tblTextChars, boolean topLevel) {
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            String t = "";
            try { t = p.getText() == null ? "" : p.getText().getNormalString(0); } catch (Exception e) { /* ignore */ }
            String tt = t.replaceAll("\\s", "");
            if (topLevel) { if (!tt.isEmpty()) { textParas[0]++; textChars[0] += tt.length(); } }
            else tblTextChars[0] += tt.length();
            if (p.getControlList() == null) continue;
            for (Control c : p.getControlList()) {
                String k = c.getType().name();
                if (c instanceof kr.dogfoot.hwplib.object.bodytext.control.gso.GsoControl) k = "gso:" + ((kr.dogfoot.hwplib.object.bodytext.control.gso.GsoControl) c).getGsoType();
                if (topLevel) inc(top, k);
                inc(all, k);
                if (c instanceof ControlTable) {
                    for (var r : ((ControlTable) c).getRowList())
                        for (var cell : r.getCellList())
                            walk(cell.getParagraphList(), depth + 1, top, all, textParas, textChars, tblTextChars, false);
                } else if (c instanceof kr.dogfoot.hwplib.object.bodytext.control.gso.GsoControl) {
                    var g = (kr.dogfoot.hwplib.object.bodytext.control.gso.GsoControl) c;
                    walkGso(g, depth, top, all, textParas, textChars, tblTextChars);
                } else if (c instanceof ControlHeader) {
                    inc(all, "(header paras " + ((ControlHeader) c).getParagraphList().getParagraphCount() + ")");
                }
            }
        }
    }

    static void walkGso(kr.dogfoot.hwplib.object.bodytext.control.gso.GsoControl g, int depth, Map<String, Integer> top, Map<String, Integer> all,
                        int[] textParas, int[] textChars, int[] tblTextChars) {
        try {
            var tb = (kr.dogfoot.hwplib.object.bodytext.control.gso.textbox.TextBox) g.getClass().getMethod("getTextBox").invoke(g);
            if (tb != null && tb.getParagraphList() != null) {
                int before = tblTextChars[0];
                walk(tb.getParagraphList(), depth + 1, top, all, textParas, textChars, tblTextChars, false);
                inc(all, "글상자글자=" + (tblTextChars[0] - before));
            }
        } catch (Throwable e) { /* ignore */ }
    }
}
