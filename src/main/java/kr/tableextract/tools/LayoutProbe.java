package kr.tableextract.tools;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.Control;
import kr.dogfoot.hwplib.object.bodytext.control.ControlFooter;
import kr.dogfoot.hwplib.object.bodytext.control.ControlType;
import kr.dogfoot.hwplib.object.bodytext.control.gso.ControlPicture;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.reader.HWPReader;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.PrintStream;

/** 개발용: 최상위 문단의 줄 배치(LineSeg)와 그림 자르기 값을 덤프. 사용: LayoutProbe <hwp> <out.txt> */
public class LayoutProbe {
    public static void main(String[] a) throws Exception {
        PrintStream out = new PrintStream(new java.io.FileOutputStream(a[1]), true, "UTF-8");
        HWPFile f = HWPReader.fromFile(a[0]);
        int si = 0;
        for (Section s : f.getBodyText().getSectionList()) {
            out.println("## section " + (si++));
            int prevY = -1;
            for (int i = 0; i < s.getParagraphCount(); i++) {
                Paragraph p = s.getParagraph(i);
                var ls = p.getLineSeg() == null ? null : p.getLineSeg().getLineSegItemList();
                StringBuilder sb = new StringBuilder("P" + i);
                if (ls != null && !ls.isEmpty()) {
                    var first = ls.get(0);
                    var last = ls.get(ls.size() - 1);
                    boolean reset = prevY >= 0 && first.getLineVerticalPosition() < prevY;
                    sb.append(" lines=").append(ls.size()).append(" y0=").append(first.getLineVerticalPosition())
                      .append(" h0=").append(first.getLineHeight()).append(" yEnd=").append(last.getLineVerticalPosition() + last.getLineHeight())
                      .append(" w=").append(first.getSegmentWidth()).append(reset ? "  <<< 새 쪽" : "");
                    prevY = last.getLineVerticalPosition();
                }
                String t = "";
                try { t = p.getText() == null ? "" : p.getText().getNormalString(0).replace("\n", "/"); } catch (Exception e) { }
                sb.append(" [").append(t.length() > 30 ? t.substring(0, 30) : t).append("]");
                if (p.getControlList() != null) for (Control c : p.getControlList()) {
                    sb.append(' ').append(c.getType());
                    if (c instanceof ControlPicture) pic(out, (ControlPicture) c, f, "  P" + i);
                    if (c.getType() == ControlType.Footer) {
                        var pl = ((ControlFooter) c).getParagraphList();
                        for (int k = 0; k < pl.getParagraphCount(); k++) if (pl.getParagraph(k).getControlList() != null)
                            for (Control cc : pl.getParagraph(k).getControlList()) if (cc instanceof ControlPicture) pic(out, (ControlPicture) cc, f, "  footer");
                    }
                }
                out.println(sb);
            }
        }
    }

    static void pic(PrintStream out, ControlPicture pic, HWPFile f, String tag) {
        try {
            var sp = pic.getShapeComponentPicture();
            int binId = sp.getPictureInfo().getBinItemID();
            String prefix = String.format("BIN%04X", binId).toLowerCase();
            int pw = -1, ph = -1;
            for (var d : f.getBinData().getEmbeddedBinaryDataList()) {
                if (d.getName().toLowerCase().startsWith(prefix)) {
                    var bi = ImageIO.read(new ByteArrayInputStream(d.getData()));
                    if (bi != null) { pw = bi.getWidth(); ph = bi.getHeight(); }
                }
            }
            out.println(tag + " PIC bin=" + binId + " px=" + pw + "x" + ph + " imgW/H=" + sp.getImageWidth() + "x" + sp.getImageHeight()
                    + " cut L/T/R/B=" + sp.getLeftAfterCutting() + "/" + sp.getTopAfterCutting() + "/" + sp.getRightAfterCutting() + "/" + sp.getBottomAfterCutting()
                    + " size=" + pic.getHeader().getWidth() + "x" + pic.getHeader().getHeight()
                    + " cur=" + pic.getShapeComponent().getWidthAtCurrent() + "x" + pic.getShapeComponent().getHeightAtCurrent()
                    + " orig=" + pic.getShapeComponent().getWidthAtCreate() + "x" + pic.getShapeComponent().getHeightAtCreate());
        } catch (Throwable e) {
            out.println(tag + " PIC err " + e);
        }
    }
}
