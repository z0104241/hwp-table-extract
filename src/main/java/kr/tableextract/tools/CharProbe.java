package kr.tableextract.tools;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.Control;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.reader.HWPReader;

import java.io.PrintStream;

/** 개발용: 문단의 글자 종류/크기/서식 위치 확인. 사용: CharProbe <hwp> <out.txt> */
public class CharProbe {
    static PrintStream out;
    static int shown = 0;

    public static void main(String[] a) throws Exception {
        out = new PrintStream(new java.io.FileOutputStream(a[1]), true, "UTF-8");
        HWPFile f = HWPReader.fromFile(a[0]);
        for (Section s : f.getBodyText().getSectionList()) walk(s, 0);
    }

    static void walk(kr.dogfoot.hwplib.object.bodytext.ParagraphListInterface pl, int depth) {
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            if (p.getText() != null && p.getControlList() != null && !p.getControlList().isEmpty() && shown < 12) {
                shown++;
                StringBuilder sb = new StringBuilder("d" + depth + " P" + i + " nchars=" + p.getHeader().getCharacterCount() + " :");
                int sum = 0;
                for (var ch : p.getText().getCharList()) {
                    sb.append(' ').append(ch.getType().name().charAt(7 - 7 + 0)).append(ch.getCode()).append('x').append(ch.getCharSize());
                    sum += ch.getCharSize();
                }
                sb.append("  sum=").append(sum);
                sb.append("  shapes=");
                for (var pr : p.getCharShape().getPositonShapeIdPairList()) sb.append('@').append(pr.getPosition()).append(':').append(pr.getShapeId()).append(' ');
                out.println(sb);
            }
            if (p.getControlList() != null) for (Control c : p.getControlList()) if (c instanceof ControlTable)
                for (var r : ((ControlTable) c).getRowList()) for (var cell : r.getCellList()) walk(cell.getParagraphList(), depth + 1);
        }
    }
}
