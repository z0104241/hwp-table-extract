package kr.tableextract.ui.components;

import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Supplier;

/** 요약 카드(작은 제목 + 큰 숫자). 클릭하면 상태 필터로 쓸 수 있다. */
public class StatCard extends JComponent {
    private final String title;
    private final Supplier<Color> color;
    private int value;
    private boolean selected, hover;
    private Runnable onClick;

    public StatCard(String title, Supplier<Color> color) {
        this.title = title; this.color = color;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            @Override public void mouseClicked(MouseEvent e) { if (onClick != null) onClick.run(); }
        });
    }

    public void setValue(int v) { if (v != value) { value = v; repaint(); } }
    public void setSelected(boolean s) { if (s != selected) { selected = s; repaint(); } }
    public void setOnClick(Runnable r) { onClick = r; }

    @Override public Dimension getPreferredSize() { return new Dimension(UIScale.scale(110), UIScale.scale(58)); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        float arc = UIScale.scale(10f);
        int w = getWidth(), h = getHeight();
        g.setColor(selected ? Theme.accentSoft() : (hover ? Theme.hover() : Theme.card()));
        g.fill(new RoundRectangle2D.Float(0, 0, w, h, arc, arc));
        g.setColor(selected ? Theme.accent() : Theme.border());
        g.setStroke(new BasicStroke(selected ? 1.6f : 1f));
        g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, arc, arc));
        int padX = UIScale.scale(14);
        g.setFont(Theme.font(-1, Font.PLAIN));
        g.setColor(Theme.muted());
        FontMetrics fm = g.getFontMetrics();
        g.drawString(title, padX, UIScale.scale(9) + fm.getAscent());
        g.setFont(Theme.font(8, Font.BOLD));
        g.setColor(value == 0 && color.get() != Theme.text() ? Theme.faint() : color.get());
        FontMetrics fm2 = g.getFontMetrics();
        g.drawString(String.valueOf(value), padX, h - UIScale.scale(8) - fm2.getDescent());
        g.dispose();
    }
}