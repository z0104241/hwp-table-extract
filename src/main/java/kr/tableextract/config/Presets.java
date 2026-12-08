package kr.tableextract.config;

import kr.tableextract.excel.XlsxOptions;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** 변환 옵션 프리셋(이름 붙은 옵션 묶음). 기본 제공 + 사용자 정의(%APPDATA%/table_extract/presets.properties). */
public final class Presets {
    private Presets() { }

    public static final String CUSTOM = "사용자 지정";

    /** 기본 제공 프리셋(수정/삭제 불가). */
    public static Map<String, XlsxOptions> builtins() {
        Map<String, XlsxOptions> m = new LinkedHashMap<>();
        m.put("원본 서식 그대로", new XlsxOptions());
        XlsxOptions simple = new XlsxOptions();
        simple.keepFormatting = false; simple.includePictures = false; simple.includeFooter = false; simple.includeBodyText = false;
        simple.prefixNumber = false; simple.hideOutside = false;
        m.put("단순 표 (서식 없음)", simple);
        XlsxOptions split = new XlsxOptions();
        split.mergePageTables = false; split.sheetNaming = XlsxOptions.SheetNaming.NUMBERED;
        m.put("표마다 시트 분리", split);
        XlsxOptions noPic = new XlsxOptions();
        noPic.includePictures = false;
        m.put("그림 제외", noPic);
        return m;
    }

    public static boolean isBuiltin(String name) { return builtins().containsKey(name); }

    static Path file() { return Settings.appDir().resolve("presets.properties"); }

    /** 사용자 정의 프리셋. */
    public static Map<String, XlsxOptions> user() {
        Map<String, XlsxOptions> m = new LinkedHashMap<>();
        Path f = file();
        if (!Files.exists(f)) return m;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(r);
            for (String k : new ArrayList<>(p.stringPropertyNames())) {
                if (!k.startsWith("p.") || !k.endsWith(".name")) continue;
                String id = k.substring(2, k.length() - 5);
                XlsxOptions o = new XlsxOptions();
                o.mergePageTables = b(p, "p." + id + ".merge", true);
                o.prefixNumber = b(p, "p." + id + ".prefix", true);
                o.includeFooter = b(p, "p." + id + ".footer", true);
                o.hideOutside = b(p, "p." + id + ".hide", true);
                o.includePictures = b(p, "p." + id + ".pics", true);
                o.keepFormatting = b(p, "p." + id + ".fmt", true);
                o.includeBodyText = b(p, "p." + id + ".body", true);
                try { o.sheetNaming = XlsxOptions.SheetNaming.valueOf(p.getProperty("p." + id + ".naming", "AUTO")); } catch (Exception ignored) { }
                m.put(p.getProperty(k), o);
            }
        } catch (Exception ignored) { }
        return m;
    }

    public static Map<String, XlsxOptions> all() {
        Map<String, XlsxOptions> m = builtins();
        m.putAll(user());
        return m;
    }

    public static void saveUser(String name, XlsxOptions o) {
        Map<String, XlsxOptions> u = user();
        u.put(name, o.copy());
        writeUser(u);
    }

    public static void deleteUser(String name) {
        Map<String, XlsxOptions> u = user();
        if (u.remove(name) != null) writeUser(u);
    }

    private static void writeUser(Map<String, XlsxOptions> u) {
        Properties p = new Properties();
        int i = 0;
        for (var e : u.entrySet()) {
            String id = String.valueOf(i++);
            XlsxOptions o = e.getValue();
            p.setProperty("p." + id + ".name", e.getKey());
            p.setProperty("p." + id + ".merge", String.valueOf(o.mergePageTables));
            p.setProperty("p." + id + ".prefix", String.valueOf(o.prefixNumber));
            p.setProperty("p." + id + ".footer", String.valueOf(o.includeFooter));
            p.setProperty("p." + id + ".hide", String.valueOf(o.hideOutside));
            p.setProperty("p." + id + ".pics", String.valueOf(o.includePictures));
            p.setProperty("p." + id + ".fmt", String.valueOf(o.keepFormatting));
            p.setProperty("p." + id + ".body", String.valueOf(o.includeBodyText));
            p.setProperty("p." + id + ".naming", o.sheetNaming.name());
        }
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) { p.store(w, "table_extract presets"); }
        } catch (IOException ignored) { }
    }

    /** 현재 옵션과 같은 값을 가진 프리셋 이름(없으면 null). */
    public static String match(XlsxOptions o) {
        for (var e : all().entrySet()) if (same(e.getValue(), o)) return e.getKey();
        return null;
    }

    public static boolean same(XlsxOptions a, XlsxOptions b) {
        return a.mergePageTables == b.mergePageTables && a.prefixNumber == b.prefixNumber && a.sheetNaming == b.sheetNaming
                && a.includeFooter == b.includeFooter && a.hideOutside == b.hideOutside
                && a.includePictures == b.includePictures && a.keepFormatting == b.keepFormatting && a.includeBodyText == b.includeBodyText;
    }

    public static void apply(XlsxOptions from, XlsxOptions to) {
        to.mergePageTables = from.mergePageTables; to.prefixNumber = from.prefixNumber; to.sheetNaming = from.sheetNaming;
        to.includeFooter = from.includeFooter; to.hideOutside = from.hideOutside;
        to.includePictures = from.includePictures; to.keepFormatting = from.keepFormatting; to.includeBodyText = from.includeBodyText;
    }

    private static boolean b(Properties p, String k, boolean d) { return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d))); }

    public static List<String> names() { return new ArrayList<>(all().keySet()); }
}