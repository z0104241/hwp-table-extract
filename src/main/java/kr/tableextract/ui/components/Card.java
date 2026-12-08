package kr.tableextract.ui.components;

import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** 흰 면 + 1px 테두리 + 둥근 모서리 카드. 안쪽 여백은 border 로 준다. */
public class Card extends JPanel {
    private boolean flat;

    public Card(LayoutManager lm) { super(lm); setOpaque(false); }

    /** true 면 테두리 없이 배경 면만(중첩 카드용). */
    public Card flat(boolean f) { flat = f; repaint(); return this; }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float arc = UIScale.scale(12f);
        g.setColor(flat ? Theme.bg() : Theme.card());
        g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
        if (!flat) {
            g.setColor(Theme.border());
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc));
        }
        g.dispose();
        super.paintComponent(g0);
    }
}