package kr.tableextract.ui.theme;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.config.Settings;
import kr.tableextract.model.JobStatus;

import javax.swing.*;
import javax.swing.plaf.FontUIResource;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

/** 색·글꼴 토큰과 FlatLaf 적용. 팔레트 근거는 docs/features/F04-ui-design.md. */
public final class Theme {
    private Theme() { }

    public static final String[][] ACCENTS = {
            {"파랑", "#0F6CBD"}, {"남색", "#5B5FC7"}, {"청록", "#0E7C7B"}, {"초록", "#107C41"}, {"자주", "#B146C2"}};

    private static boolean dark;
    private static Color accent = Color.decode("#0F6CBD");
    private static Color bg, card, border, divider, text, muted, faint, hover;
    private static String family = "맑은 고딕";

    public static boolean isDark() { return dark; }
    public static Color accent() { return accent; }
    public static Color bg() { return bg; }
    public static Color card() { return card; }
    public static Color border() { return border; }
    public static Color divider() { return divider; }
    public static Color text() { return text; }
    public static Color muted() { return muted; }
    public static Color faint() { return faint; }
    public static Color hover() { return hover; }
    public static Color accentSoft() { return alpha(accent, dark ? 40 : 26); }
    public static Color accentSelect() { return alpha(accent, dark ? 56 : 36); }
    public static Color onAccent() { return Color.WHITE; }

    // ---- 상태색
    public static Color statusFg(JobStatus s) {
        return switch (s) {
            case DONE -> dark ? new Color(0x6CCB5F) : new Color(0x107C10);
            case NO_TABLE -> dark ? new Color(0xFCE100) : new Color(0x9D5D00);
            case FAILED -> dark ? new Color(0xFF99A4) : new Color(0xC50F1F);
            case RUNNING -> accent;
            case CANCELED, SKIPPED -> faint;
            default -> muted;
        };
    }

    public static Color statusBg(JobStatus s) { return alpha(statusFg(s), dark ? 38 : (s == JobStatus.RUNNING ? 30 : 34)); }
    public static Color success() { return statusFg(JobStatus.DONE); }
    public static Color warning() { return statusFg(JobStatus.NO_TABLE); }
    public static Color danger() { return statusFg(JobStatus.FAILED); }

    public static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), a); }

    public static Color mix(Color a, Color b, double t) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    public static String hex(Color c) { return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue()); }

    // ---- 글꼴
    /** 기본 글꼴에서 크기 차이(delta, 화면 배율 적용)와 스타일을 바꾼 글꼴. */
    public static Font font(float delta, int style) {
        Font f = UIManager.getFont("Label.font");
        if (f == null) f = new Font(family, Font.PLAIN, 13);
        return f.deriveFont(style, f.getSize2D() + UIScale.scale(delta));
    }

    private static String pickFamily() {
        String[] avail = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String want : new String[]{"맑은 고딕", "Malgun Gothic", "Segoe UI", "Dialog"})
            for (String a : avail) if (a.equalsIgnoreCase(want)) return a;
        return "Dialog";
    }

    // ---- 적용
    public static boolean systemIsDark() {
        try {
            Process p = new ProcessBuilder("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme").redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            p.waitFor();
            return out.contains("0x0");
        } catch (Exception e) { return false; }
    }

    /** 설정에 맞춰 팔레트를 정하고 FlatLaf 를 (재)설치한다. EDT 에서 호출. 이미 떠 있는 창은 updateUI 로 갱신한다. */
    public static void apply(Settings s) {
        dark = switch (s.theme) { case DARK -> true; case AUTO -> systemIsDark(); default -> false; };
        Color a;
        try { a = Color.decode(s.accent); } catch (Exception e) { a = Color.decode("#0F6CBD"); }
        accent = dark ? mix(a, Color.WHITE, 0.28) : a;
        if (dark) {
            bg = new Color(0x1B1B1D); card = new Color(0x262628); border = new Color(0x3A3A3E); divider = new Color(0x303034);
            text = new Color(0xF2F2F4); muted = new Color(0xA9A9B0); faint = new Color(0x7B7B82); hover = new Color(0x2F2F32);
        } else {
            bg = new Color(0xF3F3F5); card = Color.WHITE; border = new Color(0xE1E1E6); divider = new Color(0xEEEEF1);
            text = new Color(0x242424); muted = new Color(0x616166); faint = new Color(0x8E8E95); hover = new Color(0xF6F7FA);
        }
        if (family == null || family.equals("맑은 고딕")) family = pickFamily();

        Map<String, String> ex = new HashMap<>();
        ex.put("@accentColor", hex(accent));
        ex.put("@background", hex(bg));
        ex.put("@foreground", hex(text));
        ex.put("@componentBackground", hex(card));
        ex.put("@buttonBackground", hex(card));
        ex.put("@menuBackground", hex(card));
        ex.put("@disabledForeground", hex(faint));
        ex.put("Component.arc", "8");
        ex.put("Button.arc", "8");
        ex.put("TextComponent.arc", "8");
        ex.put("CheckBox.arc", "4");
        ex.put("ProgressBar.arc", "999");
        ex.put("ProgressBar.horizontalSize", "146,8");
        ex.put("ScrollBar.thumbArc", "999");
        ex.put("ScrollBar.thumbInsets", "2,2,2,2");
        ex.put("ScrollBar.width", "12");
        ex.put("ScrollBar.showButtons", "false");
        ex.put("ScrollBar.track", hex(card));
        ex.put("ScrollBar.thumb", hex(dark ? new Color(0x5A5A60) : new Color(0xC4C4CB)));
        ex.put("ScrollBar.hoverThumbColor", hex(dark ? new Color(0x75757C) : new Color(0xA5A5AD)));
        ex.put("Component.borderColor", hex(border));
        ex.put("Component.focusedBorderColor", hex(accent));
        ex.put("Component.focusColor", hex(accent));
        ex.put("Button.borderColor", hex(dark ? new Color(0x4A4A50) : new Color(0xD0D0D7)));
        ex.put("Button.hoverBackground", hex(hover));
        ex.put("TextField.borderColor", hex(dark ? new Color(0x4A4A50) : new Color(0xD0D0D7)));
        ex.put("Separator.foreground", hex(border));
        ex.put("SplitPane.dividerSize", "10");
        ex.put("SplitPaneDivider.gripColor", hex(bg));
        ex.put("TabbedPane.tabType", "underlined");
        ex.put("TabbedPane.tabHeight", "38");
        ex.put("TabbedPane.tabInsets", "4,16,4,16");
        ex.put("TabbedPane.underlineColor", hex(accent));
        ex.put("TabbedPane.selectedForeground", hex(text));
        ex.put("TabbedPane.contentAreaColor", hex(bg));
        ex.put("TabbedPane.hoverColor", hex(hover));
        ex.put("TabbedPane.background", hex(bg));
        ex.put("TabbedPane.showTabSeparators", "false");
        ex.put("Table.background", hex(card));
        ex.put("Table.selectionBackground", hex(alpha(accent, 40)));
        ex.put("Table.selectionForeground", hex(text));
        ex.put("Table.selectionInactiveBackground", hex(alpha(accent, 28)));
        ex.put("Table.selectionInactiveForeground", hex(text));
        ex.put("Table.gridColor", hex(divider));
        ex.put("Table.showHorizontalLines", "true");
        ex.put("Table.showVerticalLines", "false");
        ex.put("TableHeader.background", hex(card));
        ex.put("TableHeader.foreground", hex(muted));
        ex.put("TableHeader.bottomSeparatorColor", hex(border));
        ex.put("TableHeader.separatorColor", hex(card));
        ex.put("TableHeader.height", "34");
        ex.put("ScrollPane.background", hex(card));
        ex.put("PopupMenu.borderCornerRadius", "8");
        ex.put("PopupMenu.borderColor", hex(border));
        ex.put("MenuBar.borderColor", hex(border));
        ex.put("ToolBar.background", hex(card));
        ex.put("ToolTip.background", hex(dark ? new Color(0x3A3A3E) : new Color(0x2B2B2F)));
        ex.put("ToolTip.foreground", "#F2F2F4");
        ex.put("TitlePane.unifiedBackground", "true");
        ex.put("TitlePane.background", hex(card));
        ex.put("TitlePane.inactiveBackground", hex(card));
        ex.put("TitlePane.embeddedForeground", hex(text));
        ex.put("TitlePane.borderColor", hex(border));
        FlatLaf.setGlobalExtraDefaults(ex);

        float size = Math.round(13f * s.fontScale / 100f * 10) / 10f;
        UIManager.put("defaultFont", new FontUIResource(new Font(family, Font.PLAIN, Math.round(size))));
        try {
            UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
        } catch (Exception e) { throw new IllegalStateException(e); }
        FlatLaf.updateUI();
        for (Runnable l : listeners) l.run();
    }

    private static final java.util.List<Runnable> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** 테마가 바뀌었을 때 호출(행 높이 등 수동 지표 갱신용). */
    public static void addListener(Runnable r) { listeners.add(r); }
    public static String family() { return family; }

    /** 경로 표시용 글꼴. 맑은 고딕은 역슬래시가 ₩ 로 보이므로 Segoe UI 를 쓴다(한글은 자동 대체). */
    public static String pathFamily() { return "Dialog"; }}