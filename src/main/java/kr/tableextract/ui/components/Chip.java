package kr.tableextract.ui.components;

import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.model.JobStatus;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** 상태 칩(알약형 배지). 변환 중에는 회전하는 호를 보여 준다. */
public class Chip extends JComponent {
    private JobStatus status = JobStatus.WAITING;
    private String text = "";

    public Chip() { setOpaque(false); }

    public void setStatus(JobStatus s, String t) { status = s; text = t; revalidate(); repaint(); }

    @Override public Dimension getPreferredSize() {
        Font f = Theme.font(-1, Font.BOLD);
        return new Dimension(width(getFontMetrics(f), text), UIScale.scale(24));
    }

    @Override public Dimension getMaximumSize() { return getPreferredSize(); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        paint(g, status, text, 0, getHeight() / 2, Theme.font(-1, Font.BOLD));
        g.dispose();
    }

    public static int width(FontMetrics fm, String text) {
        return fm.stringWidth(text) + UIScale.scale(14 + 8 + 6) + UIScale.scale(2);
    }

    /** (x, cy)를 왼쪽 가운데로 하는 칩을 그린다. 그린 너비를 반환. */
    public static int paint(Graphics2D g, JobStatus s, String text, int x, int cy, Font font) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int w = width(fm, text);
        int h = UIScale.scale(22);
        int y = cy - h / 2;
        g.setColor(Theme.statusBg(s));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, h, h));
        Color fg = Theme.statusFg(s);
        g.setColor(fg);
        int d = UIScale.scale(8);
        int dx = x + UIScale.scale(9), dy = cy - d / 2;
        if (s == JobStatus.RUNNING) {
            g.setStroke(new BasicStroke(UIScale.scale(1.8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int dd = UIScale.scale(10);
            double ang = (System.currentTimeMillis() / 3) % 360;
            g.draw(new Arc2D.Double(dx - UIScale.scale(1), cy - dd / 2.0, dd, dd, -ang, 270, Arc2D.OPEN));
        } else {
            g.fill(new Ellipse2D.Float(dx, dy, d, d));
        }
        g.drawString(text, x + UIScale.scale(9 + 8 + 6), cy + (fm.getAscent() - fm.getDescent()) / 2);
        return w;
    }
}