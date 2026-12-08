package kr.tableextract.ui.components;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

/** 자주 쓰는 컴포넌트 생성 도우미. */
public final class Ui {
    private Ui() { }

    public static int px(int v) { return UIScale.scale(v); }

    public static Border pad(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(px(top), px(left), px(bottom), px(right));
    }

    public static Border pad(int all) { return pad(all, all, all, all); }

    public static RLabel title(String t) { return new RLabel(t, 5, true, Theme::text); }
    public static RLabel heading(String t) { return new RLabel(t, 2, true, Theme::text); }
    public static RLabel text(String t) { return new RLabel(t, 0, false, Theme::text); }
    public static RLabel bold(String t) { return new RLabel(t, 0, true, Theme::text); }
    public static RLabel muted(String t) { return new RLabel(t, -1, false, Theme::muted); }
    public static RLabel faint(String t) { return new RLabel(t, -1, false, Theme::faint); }

    /** 강조색 채움 버튼(화면당 1개 원칙). */
    public static JButton primary(String text, Icon icon) {
        JButton b = new PrimaryButton(text);
        if (icon != null) b.setIcon(icon);
        return b;
    }

    /** 윤곽선 보조 버튼. */
    public static JButton secondary(String text, Icon icon) {
        JButton b = new JButton(text);
        if (icon != null) b.setIcon(icon);
        b.setIconTextGap(px(6));
        b.setFocusable(false);
        return b;
    }

    /** 툴바용 투명 버튼(아이콘 + 짧은 글자). */
    public static JButton tool(String text, Icon icon, String tip) {
        JButton b = new JButton(text, icon);
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        b.setIconTextGap(px(6));
        b.setMargin(new Insets(px(5), px(10), px(5), px(10)));
        b.setFocusable(false);
        b.setToolTipText(tip);
        return b;
    }

    /** 작은 정사각 아이콘 버튼. */
    public static JButton iconButton(Icon icon, String tip) {
        JButton b = new JButton(icon);
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        b.setMargin(new Insets(px(4), px(4), px(4), px(4)));
        b.setFocusable(false);
        b.setToolTipText(tip);
        return b;
    }

    public static JComponent vsep() {
        JSeparator s = new JSeparator(SwingConstants.VERTICAL);
        s.setPreferredSize(new Dimension(px(1), px(22)));
        s.setMaximumSize(new Dimension(px(1), px(22)));
        return s;
    }

    public static JComponent hgap(int w) { return (JComponent) Box.createHorizontalStrut(px(w)); }

    public static JPanel transparent(LayoutManager lm) {
        JPanel p = new JPanel(lm);
        p.setOpaque(false);
        return p;
    }

    public static Icon icon(String name, int size) { return Icons.of(name, size); }

    /** 강조색 채움 버튼. 테마/강조색이 바뀌면 updateUI 에서 스타일을 다시 계산한다. */
    static final class PrimaryButton extends JButton {
        PrimaryButton(String t) { super(t); setIconTextGap(px(6)); setFocusable(false); applyStyle(); }

        @Override public void updateUI() { super.updateUI(); applyStyle(); }

        private void applyStyle() {
            Color a = Theme.accent();
            Color hover = Theme.mix(a, Theme.isDark() ? Color.WHITE : Color.BLACK, 0.12);
            Color press = Theme.mix(a, Theme.isDark() ? Color.WHITE : Color.BLACK, 0.22);
            Color fg = Theme.isDark() ? new Color(0x10151C) : Color.WHITE;
            putClientProperty(FlatClientProperties.STYLE,
                    "background:" + Theme.hex(a) + "; foreground:" + Theme.hex(fg) + "; hoverBackground:" + Theme.hex(hover)
                            + "; pressedBackground:" + Theme.hex(press) + "; borderWidth:0; focusWidth:0; disabledBackground:"
                            + Theme.hex(Theme.mix(a, Theme.card(), 0.6)) + "; disabledText:" + Theme.hex(Theme.mix(fg, Theme.card(), 0.2))
                            + "; margin:6,18,6,18");
        }
    }
}