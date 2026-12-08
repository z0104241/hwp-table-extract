package kr.tableextract.ui.dialogs;

import kr.tableextract.ui.components.*;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;

/** 설정/도움말 화면용 세로 폼. */
class FormPanel extends VPanel {
    FormPanel() { setBorder(Ui.pad(20, 28, 24, 28)); }

    void title(String t, String sub) {
        add(Ui.title(t));
        if (sub != null) { gap(2); add(Ui.muted(sub)); }
        gap(14);
    }

    void section(String t) {
        gap(14);
        RLabel l = new RLabel(t, 0, true, Theme::text);
        add(l);
        JSeparator sep = new JSeparator();
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setAlignmentX(LEFT_ALIGNMENT);
        gap(4);
        add(sep);
        gap(8);
    }

    /** 왼쪽 라벨 + 오른쪽 컨트롤. */
    void field(String label, JComponent c) {
        JPanel p = Ui.transparent(new BorderLayout(Ui.px(12), 0));
        JLabel l = Ui.text(label);
        l.setPreferredSize(new Dimension(Ui.px(120), Ui.px(30)));
        p.add(l, BorderLayout.WEST);
        JPanel wrap = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrap.add(c);
        p.add(wrap, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height + Ui.px(2)));
        add(p);
        gap(6);
    }

    /** 컨트롤 한 줄 전체 폭(체크박스/라디오/텍스트필드 행). */
    void line(JComponent c) {
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        add(c);
    }

    /** 컨트롤 아래 들여쓴 설명. */
    void describe(String text) {
        JPanel p = Ui.transparent(new BorderLayout());
        p.setBorder(Ui.pad(0, 26, 0, 0));
        p.add(new WrapText(text, -1, false, Theme::muted), BorderLayout.CENTER);
        add(p);
        gap(8);
    }

    void note(String text) {
        add(new WrapText(text, -1, false, Theme::muted));
        gap(6);
    }

    static JCheckBox check(String text, boolean sel) {
        JCheckBox c = new JCheckBox(text, sel);
        c.setOpaque(false);
        c.setFocusable(false);
        return c;
    }

    static JRadioButton radio(String text, boolean sel) {
        JRadioButton c = new JRadioButton(text, sel);
        c.setOpaque(false);
        c.setFocusable(false);
        return c;
    }
}