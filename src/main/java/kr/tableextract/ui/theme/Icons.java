package kr.tableextract.ui.theme;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;

/** SVG 아이콘(resources/icons/*.svg, 24px 선 아이콘). 색은 그릴 때마다 Supplier 로 정해져서 테마 전환에 따라간다. */
public final class Icons {
    private Icons() { }

    public static final Supplier<Color> MUTED = Theme::muted;
    public static final Supplier<Color> TEXT = Theme::text;
    public static final Supplier<Color> ACCENT = Theme::accent;
    public static final Supplier<Color> WHITE = () -> Color.WHITE;
    public static final Supplier<Color> FAINT = Theme::faint;
    public static final Supplier<Color> SUCCESS = Theme::success;
    public static final Supplier<Color> WARNING = Theme::warning;
    public static final Supplier<Color> DANGER = Theme::danger;
    /** 강조색 채움 버튼 위의 아이콘 색. */
    public static final Supplier<Color> ON_ACCENT = () -> Theme.isDark() ? new Color(0x10151C) : Color.WHITE;

    public static Icon of(String name, int size) { return of(name, size, MUTED); }

    public static Icon of(String name, int size, Supplier<Color> color) {
        FlatSVGIcon icon = new FlatSVGIcon("icons/" + name + ".svg", size, size);
        icon.setColorFilter(new FlatSVGIcon.ColorFilter(c -> color.get()));
        return icon;
    }
}