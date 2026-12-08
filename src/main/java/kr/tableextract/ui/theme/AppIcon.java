package kr.tableextract.ui.theme;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** 앱 아이콘(표 + 변환 화살표)을 Java2D 로 그린다. 창 아이콘, PNG, ICO 생성에 쓴다. */
public final class AppIcon {
    private AppIcon() { }

    public static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};

    public static List<Image> images() {
        List<Image> l = new ArrayList<>();
        for (int s : new int[]{16, 24, 32, 48, 64, 128}) l.add(render(s));
        return l;
    }

    public static BufferedImage render(int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        draw(g, 0, 0, s);
        g.dispose();
        return img;
    }

    /** (x,y)에서 s×s 크기로 로고를 그린다. */
    public static void draw(Graphics2D g, double x, double y, double s) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 배경: 둥근 사각형 + 대각선 그라데이션
        RoundRectangle2D bg = new RoundRectangle2D.Double(x + s * 0.03, y + s * 0.03, s * 0.94, s * 0.94, s * 0.24, s * 0.24);
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(0x2F8FE0), (float) (x + s), (float) (y + s), new Color(0x0B4E96)));
        g.fill(bg);
        // 표(흰 종이)
        double tx = x + s * 0.17, ty = y + s * 0.17, tw = s * 0.60, th = s * 0.58;
        RoundRectangle2D sheet = new RoundRectangle2D.Double(tx, ty, tw, th, s * 0.08, s * 0.08);
        g.setColor(Color.WHITE);
        g.fill(sheet);
        // 머리글 행
        Shape old = g.getClip();
        g.setClip(sheet);
        g.setColor(new Color(0xBFDDF7));
        g.fill(new Rectangle2D.Double(tx, ty, tw, th / 3.0));
        g.setClip(old);
        // 격자선
        g.setColor(new Color(0x2B7CC8));
        g.setStroke(new BasicStroke((float) Math.max(0.6, s * 0.028), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i <= 2; i++) {
            g.draw(new Line2D.Double(tx, ty + th * i / 3.0, tx + tw, ty + th * i / 3.0));
            g.draw(new Line2D.Double(tx + tw * i / 3.0, ty, tx + tw * i / 3.0, ty + th));
        }
        // 초록 배지(Excel) + 화살표
        double r = s * 0.235, cx = x + s * 0.72, cy = y + s * 0.72;
        g.setColor(new Color(0x0B4E96));
        g.fill(new Ellipse2D.Double(cx - r - s * 0.03, cy - r - s * 0.03, (r + s * 0.03) * 2, (r + s * 0.03) * 2));
        g.setPaint(new GradientPaint((float) cx, (float) (cy - r), new Color(0x2EB872), (float) cx, (float) (cy + r), new Color(0x107C41)));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke((float) Math.max(0.8, s * 0.045), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double a = r * 0.52;
        g.draw(new Line2D.Double(cx - a, cy, cx + a, cy));
        Path2D head = new Path2D.Double();
        head.moveTo(cx + a * 0.1, cy - a * 0.85);
        head.lineTo(cx + a, cy);
        head.lineTo(cx + a * 0.1, cy + a * 0.85);
        g.draw(head);
    }

    // ---- 개발용: PNG / ICO 생성 (`--gen-icons <폴더>`)
    public static void generate(File dir) throws IOException {
        dir.mkdirs();
        List<byte[]> pngs = new ArrayList<>();
        for (int s : SIZES) {
            BufferedImage im = render(s);
            javax.imageio.ImageIO.write(im, "png", new File(dir, "app-" + s + ".png"));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            javax.imageio.ImageIO.write(im, "png", bo);
            pngs.add(bo.toByteArray());
        }
        // ICO: PNG 압축 항목(Vista 이상)
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(out);
        d.write(le16(0)); d.write(le16(1)); d.write(le16(SIZES.length));
        int offset = 6 + 16 * SIZES.length;
        for (int i = 0; i < SIZES.length; i++) {
            int s = SIZES[i];
            d.writeByte(s >= 256 ? 0 : s); d.writeByte(s >= 256 ? 0 : s); d.writeByte(0); d.writeByte(0);
            d.write(le16(1)); d.write(le16(32));
            d.write(le32(pngs.get(i).length)); d.write(le32(offset));
            offset += pngs.get(i).length;
        }
        for (byte[] p : pngs) d.write(p);
        java.nio.file.Files.write(new File(dir, "app.ico").toPath(), out.toByteArray());
    }

    private static byte[] le16(int v) { return new byte[]{(byte) v, (byte) (v >> 8)}; }
    private static byte[] le32(int v) { return new byte[]{(byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24)}; }
}