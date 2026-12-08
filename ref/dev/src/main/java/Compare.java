import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * 개발용: 원본 미리보기(PrvImage png/gif) 와 결과 PDF(Excel 출력)의 앞쪽 N쪽을 나란히 붙인 비교 이미지를 만든다.
 * 사용: Compare <out.png> <prvImage|-> <result.pdf> [pages=2] [dpi=80]
 */
public class Compare {
    /** 배치: Compare <prvDir> <pdfDir> <outDir> [pages] [dpi] — pdfDir 의 모든 pdf 에 대해 같은 이름의 미리보기와 비교 이미지를 만든다. */
    public static void main(String[] a) throws Exception {
        File[] pdfs = new File(a[1]).listFiles((d, n) -> n.endsWith("__01.png"));
        java.util.Arrays.sort(pdfs);
        for (File pdf : pdfs) {
            String base = pdf.getName().replace("__01.png", "");
            File prv = null;
            for (String ext : new String[]{"png", "gif", "bmp"}) { File c = new File(a[0], base + "." + ext); if (c.exists()) prv = c; }
            String[] b = {new File(a[2], base + ".png").getPath(), prv == null ? "-" : prv.getPath(), pdf.getPath(), a.length > 3 ? a[3] : "2", a.length > 4 ? a[4] : "80"};
            try { one(b); } catch (Exception e) { System.out.println("FAIL " + base + " " + e); }
        }
    }

    static void one(String[] a) throws Exception {
        File out = new File(a[0]);
        File prv = a[1].equals("-") ? null : new File(a[1]);
        int pages = Integer.parseInt(a[3]);
        float dpi = Float.parseFloat(a[4]);
        int H = 760;
        java.util.List<BufferedImage> imgs = new java.util.ArrayList<>();
        java.util.List<String> caps = new java.util.ArrayList<>();
        if (prv != null && prv.exists()) {
            BufferedImage p = ImageIO.read(prv);
            if (p != null) { imgs.add(p); caps.add("원본 1쪽 미리보기 " + p.getWidth() + "x" + p.getHeight()); }
        }
        int total = 0;
        // 결과: XlsxPreview 가 만든 <base>__NN.png (시트당 1장, 팝업 없는 미리보기)
        String stem = new File(a[2]).getName().replaceFirst("__01\\.png$", "");
        File dir = new File(a[2]).getParentFile();
        while (new File(dir, String.format("%s__%02d.png", stem, total + 1)).exists()) total++;
        for (int i = 0; i < Math.min(pages, total); i++) { imgs.add(ImageIO.read(new File(dir, String.format("%s__%02d.png", stem, i + 1)))); caps.add("결과 시트 " + (i + 1) + "/" + total); }
        int w = 0;
        java.util.List<BufferedImage> sc = new java.util.ArrayList<>();
        for (BufferedImage im : imgs) {
            int sw = (int) Math.round(im.getWidth() * (double) H / im.getHeight());
            BufferedImage s = new BufferedImage(sw, H, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = s.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setColor(Color.WHITE); g.fillRect(0, 0, sw, H);
            g.drawImage(im, 0, 0, sw, H, null); g.dispose();
            sc.add(s); w += sw + 12;
        }
        BufferedImage o = new BufferedImage(Math.max(w, 10), H + 22, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        g.setColor(new Color(0x808080)); g.fillRect(0, 0, o.getWidth(), o.getHeight());
        int x = 0;
        for (int i = 0; i < sc.size(); i++) {
            g.drawImage(sc.get(i), x, 22, null);
            g.setColor(Color.WHITE); g.setFont(new Font("맑은 고딕", Font.PLAIN, 12)); g.drawString(caps.get(i), x + 4, 15);
            x += sc.get(i).getWidth() + 12;
        }
        g.dispose();
        out.getParentFile().mkdirs();
        ImageIO.write(o, "png", out);
        System.out.println("total pages " + total + " -> " + out);
    }
}
