package kr.tableextract.ui.components;

import com.formdev.flatlaf.util.UIScale;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;

/** 테마가 바뀌어도 색/글꼴이 따라오는 라벨. 글꼴은 기본 글꼴 기준 상대 크기(delta). */
public class RLabel extends JLabel {
    private float delta;
    private boolean bold;
    private Supplier<Color> color;

    public RLabel(String text, float delta, boolean bold, Supplier<Color> color) {
        super(text);
        this.delta = delta; this.bold = bold; this.color = color;
        applyStyle();
    }

    @Override public void updateUI() { super.updateUI(); applyStyle(); }

    private void applyStyle() {
        if (color == null) return;
        Font f = UIManager.getFont("Label.font");
        if (f == null) return;
        setFont(f.deriveFont(bold ? Font.BOLD : Font.PLAIN, f.getSize2D() + UIScale.scale(delta)));
        setForeground(color.get());
    }

    public void setColor(Supplier<Color> c) { color = c; applyStyle(); }
}