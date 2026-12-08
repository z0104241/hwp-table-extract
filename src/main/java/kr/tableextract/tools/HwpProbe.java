package kr.tableextract.tools;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.*;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.reader.HWPReader;
import java.io.PrintStream;

public class HwpProbe {
    public static void main(String[] a) throws Exception {
        PrintStream out = new PrintStream(new java.io.FileOutputStream(a[1]), true, "UTF-8");
        HWPFile f = HWPReader.fromFile(a[0]);
        var cs = f.getDocInfo().getCharShapeList();
        for (Section s : f.getBodyText().getSectionList()) {
            for (int i = 0; i < s.getParagraphCount(); i++) {
                Paragraph p = s.getParagraph(i);
                if (p.getControlList() == null) continue;
                for (Control c : p.getControlList()) {
                    out.println("P" + i + " ctrl " + c.getType());
                    if (c.getType() == ControlType.Footer || c.getType() == ControlType.Header) {
                        var pl = (c instanceof ControlFooter) ? ((ControlFooter) c).getParagraphList() : ((ControlHeader) c).getParagraphList();
                        dumpList(out, pl, 1, cs);
                    }
                    if (c.getType() == ControlType.Table && i == 1) {
                        var t = (ControlTable) c;
                        dumpList(out, t.getRowList().get(0).getCellList().get(0).getParagraphList(), 1, cs);
                        dumpList(out, t.getRowList().get(0).getCellList().get(1).getParagraphList(), 1, cs);
                    }
                }
            }
        }
    }
    static void dumpList(PrintStream out, kr.dogfoot.hwplib.object.bodytext.ParagraphListInterface pl, int d, java.util.ArrayList<kr.dogfoot.hwplib.object.docinfo.CharShape> cs) throws Exception {
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            String t = p.getText() == null ? "" : p.getText().getNormalString(0);
            StringBuilder sb = new StringBuilder();
            if (p.getCharShape() != null) for (var pos : p.getCharShape().getPositonShapeIdPairList()) {
                var c = cs.get((int) pos.getShapeId());
                sb.append(" @").append(pos.getPosition()).append(":sz=").append(c.getBaseSize() / 100.0).append(c.getProperty().isBold() ? "B" : "");
            }
            out.println("  ".repeat(d) + "para [" + t.replace("\n", "\n") + "]" + sb);
            if (p.getControlList() != null) for (Control c : p.getControlList()) {
                out.println("  ".repeat(d + 1) + "ctrl " + c.getType() + (c instanceof kr.dogfoot.hwplib.object.bodytext.control.gso.ControlPicture ? " (그림)" : ""));
            }
        }
    }
}
