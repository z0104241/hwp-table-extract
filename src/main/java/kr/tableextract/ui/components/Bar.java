package kr.tableextract.ui.components;

import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;

/** 위/아래 가는 선이 있는 띠(툴바, 상태줄). 테마를 따라간다. */
public class Bar extends JPanel {
    private final boolean top, bottom;

    public Bar(LayoutManager lm, boolean top, boolean bottom) {
        super(lm);
        this.top = top; this.bottom = bottom;
        setOpaque(false);
    }

    @Override protected void paintComponent(Graphics g) {
        g.setColor(Theme.card());
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Theme.border());
        if (top) g.fillRect(0, 0, getWidth(), 1);
        if (bottom) g.fillRect(0, getHeight() - 1, getWidth(), 1);
        super.paintComponent(g);
    }
}