package kr.tableextract.ui.components;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;

/** 줄바꿈되는 읽기 전용 텍스트(경로/메시지 표시용). 테마 색을 따라간다. */
public class WrapText extends JTextArea {
    private final float delta;
    private final boolean bold;
    private final Supplier<Color> color;

    public WrapText(String text, float delta, boolean bold, Supplier<Color> color) {
        super(text);
        this.delta = delta; this.bold = bold; this.color = color;
        setEditable(false);
        setLineWrap(true);
        setWrapStyleWord(false);
        setOpaque(false);
        setBorder(null);
        setFocusable(true);
        applyStyle();
    }

    @Override public Dimension getPreferredSize() {
        Container p = getParent();
        int w = p == null ? 0 : p.getWidth() - (p.getInsets().left + p.getInsets().right);
        if (w <= 0) return super.getPreferredSize();
        if (getWidth() != w) setSize(w, 1);
        Dimension d = super.getPreferredSize();
        return new Dimension(w, d.height);
    }

    @Override public Dimension getMaximumSize() { Dimension d = getPreferredSize(); return new Dimension(Integer.MAX_VALUE, d.height); }

    @Override public void updateUI() { super.updateUI(); applyStyle(); setBorder(null); }

    private void applyStyle() {
        if (color == null) return;
        Font f = UIManager.getFont("Label.font");
        if (f == null) return;
        Font nf = f.deriveFont(bold ? Font.BOLD : Font.PLAIN, f.getSize2D() + com.formdev.flatlaf.util.UIScale.scale(delta));
        String t = getText();
        if (t != null && t.indexOf('\\') >= 0) nf = new Font(kr.tableextract.ui.theme.Theme.pathFamily(), nf.getStyle(), nf.getSize());
        setFont(nf);
        setForeground(color.get());
        setCaretColor(color.get());
    }
}