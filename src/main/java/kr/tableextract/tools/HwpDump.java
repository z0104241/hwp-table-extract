package kr.tableextract.tools;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.Control;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.control.ControlType;
import kr.dogfoot.hwplib.object.bodytext.control.table.Cell;
import kr.dogfoot.hwplib.object.bodytext.control.table.ListHeaderForCell;
import kr.dogfoot.hwplib.object.bodytext.control.table.Row;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.object.bodytext.ParagraphListInterface;
import kr.dogfoot.hwplib.object.bodytext.paragraph.ParagraphList;
import kr.dogfoot.hwplib.reader.HWPReader;

import java.io.PrintStream;

/** 탐색용 덤프 도구 (F01). 사용: HwpDump <file.hwp> */
public class HwpDump {
    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(new java.io.FileOutputStream(args[1]), true, "UTF-8");
        HWPFile f = HWPReader.fromFile(args[0]);
        int si = 0;
        for (Section s : f.getBodyText().getSectionList()) {
            out.println("## Section " + (si++) + " paragraphs=" + s.getParagraphCount());
            dumpList(out, s, 0);
        }
    }

    static void dumpList(PrintStream out, ParagraphListInterface pl, int depth) throws Exception {
        String ind = "  ".repeat(depth);
        for (int i = 0; i < pl.getParagraphCount(); i++) {
            Paragraph p = pl.getParagraph(i);
            String t = text(p);
            StringBuilder ctrls = new StringBuilder();
            if (p.getControlList() != null) for (Control c : p.getControlList()) ctrls.append(c.getType()).append(' ');
            if (true)
                out.println(ind + "P" + i + " [" + t.replace("\n", "\n") + "] ctrls=" + ctrls);
            if (p.getControlList() != null) for (Control c : p.getControlList()) {
                if (c.getType() == ControlType.Table) dumpTable(out, (ControlTable) c, depth + 1);
            }
        }
    }

    static String text(Paragraph p) throws Exception {
        if (p.getText() == null) return "";
        return p.getText().getNormalString(0).trim();
    }

    static void dumpTable(PrintStream out, ControlTable ct, int depth) throws Exception {
        String ind = "  ".repeat(depth);
        var t = ct.getTable();
        out.println(ind + "TABLE rows=" + t.getRowCount() + " cols=" + t.getColumnCount()
                + " rowListSize=" + ct.getRowList().size());
        int r = 0;
        for (Row row : ct.getRowList()) {
            for (Cell c : row.getCellList()) {
                ListHeaderForCell h = c.getListHeader();
                ParagraphList pl = c.getParagraphList();
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < pl.getParagraphCount(); i++) {
                    if (i > 0) sb.append("\n");
                    sb.append(text(pl.getParagraph(i)));
                }
                out.println(ind + " r" + r + " (" + h.getRowIndex() + "," + h.getColIndex() + ") span="
                        + h.getRowSpan() + "x" + h.getColSpan() + " w=" + h.getWidth() + " h=" + h.getHeight()
                        + " bf=" + h.getBorderFillId() + " [" + sb + "]");
                // 중첩 표
                for (int i = 0; i < pl.getParagraphCount(); i++) {
                    Paragraph p = pl.getParagraph(i);
                    if (p.getControlList() != null) for (Control cc : p.getControlList())
                        if (cc.getType() == ControlType.Table) dumpTable(out, (ControlTable) cc, depth + 2);
                }
            }
            r++;
        }
    }
}
