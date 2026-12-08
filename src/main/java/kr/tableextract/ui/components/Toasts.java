package kr.tableextract.ui.components;

import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** 창 안 토스트 알림(우하단, 자동으로 사라짐). EDT 에서만 호출. */
public final class Toasts {
    public enum Kind { INFO, SUCCESS, WARNING, ERROR }

    private final JLayeredPane lp;
    private final List<Toast> list = new ArrayList<>();

    public Toasts(JRootPane root) {
        lp = root.getLayeredPane();
        lp.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { layoutAll(); }
        });
    }

    public void show(Kind kind, String title, String msg) {
        Toast t = new Toast(kind, title, msg);
        list.add(t);
        while (list.size() > 4) remove(list.get(0));
        lp.add(t, JLayeredPane.POPUP_LAYER);
        layoutAll();
        javax.swing.Timer timer = new javax.swing.Timer(kind == Kind.ERROR ? 8000 : 4500, e -> remove(t));
        timer.setRepeats(false);
        timer.start();
    }

    private void remove(Toast t) {
        if (list.remove(t)) { lp.remove(t); lp.repaint(); layoutAll(); }
    }

    private void layoutAll() {
        int margin = UIScale.scale(16), gap = UIScale.scale(8);
        int y = lp.getHeight() - margin - UIScale.scale(34);
        for (int i = list.size() - 1; i >= 0; i--) {
            Toast t = list.get(i);
            Dimension d = t.getPreferredSize();
            y -= d.height;
            t.setBounds(lp.getWidth() - margin - d.width, y, d.width, d.height);
            t.validate();
            y -= gap;
        }
        lp.repaint();
    }

    private final class Toast extends JPanel {
        private final Kind kind;

        Toast(Kind kind, String title, String msg) {
            super(new BorderLayout(UIScale.scale(12), 0));
            this.kind = kind;
            setOpaque(false);
            setBorder(Ui.pad(14, 16, 14, 12));
            String ic = switch (kind) { case SUCCESS -> "check-circle"; case WARNING -> "alert"; case ERROR -> "x-circle"; default -> "info"; };
            JLabel icon = new JLabel(Icons.of(ic, 20, this::color));
            icon.setVerticalAlignment(SwingConstants.TOP);
            JPanel body = Ui.transparent(new GridLayout(0, 1, 0, UIScale.scale(2)));
            body.add(Ui.bold(title));
            if (msg != null && !msg.isBlank()) {
                for (String line : msg.split("\n")) body.add(Ui.muted(line));
            }
            JButton close = Ui.iconButton(Icons.of("x", 14), "닫기");
            close.addActionListener(e -> remove(this));
            JPanel east = Ui.transparent(new BorderLayout());
            east.add(close, BorderLayout.NORTH);
            add(icon, BorderLayout.WEST);
            add(body, BorderLayout.CENTER);
            add(east, BorderLayout.EAST);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { remove(Toast.this); }
            });
        }

        Color color() {
            return switch (kind) { case SUCCESS -> Theme.success(); case WARNING -> Theme.warning(); case ERROR -> Theme.danger(); default -> Theme.accent(); };
        }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(Math.max(UIScale.scale(320), Math.min(d.width, UIScale.scale(460))), d.height);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float arc = UIScale.scale(12f);
            for (int i = 3; i >= 1; i--) {
                g.setColor(new Color(0, 0, 0, Theme.isDark() ? 28 : 14));
                g.fill(new RoundRectangle2D.Float(-i + 1, i, getWidth() + 2 * i - 2, getHeight() + 2 * i - 2, arc + i * 2, arc + i * 2));
            }
            g.setColor(Theme.card());
            g.fill(new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, arc, arc));
            g.setColor(Theme.border());
            g.draw(new RoundRectangle2D.Float(1.5f, 1.5f, getWidth() - 3, getHeight() - 3, arc, arc));
            g.setColor(color());
            g.fill(new RoundRectangle2D.Float(1, UIScale.scale(12), UIScale.scale(4), getHeight() - UIScale.scale(24), 4, 4));
            g.dispose();
            super.paintComponent(g0);
        }
    }
}