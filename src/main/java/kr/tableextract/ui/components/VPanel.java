package kr.tableextract.ui.components;

import javax.swing.*;
import java.awt.*;

/** 세로로 쌓는 패널. 스크롤 영역 안에서 너비를 뷰포트에 맞춘다. */
public class VPanel extends JPanel implements Scrollable {
    public VPanel() { super(); setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setOpaque(false); }

    @Override public JComponent add(Component c) {
        if (c instanceof JComponent jc) jc.setAlignmentX(LEFT_ALIGNMENT);
        super.add(c);
        return (JComponent) c;
    }

    public void gap(int px) { super.add(Box.createVerticalStrut(Ui.px(px))); }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return Ui.px(16); }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Ui.px(120); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}