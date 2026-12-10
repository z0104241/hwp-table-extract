package kr.tableextract.config;

import kr.tableextract.excel.XlsxOptions;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** 사용자 설정. %APPDATA%/table_extract/settings.properties (기존 키 유지, 새 키는 없으면 기본값). */
public class Settings {
    public enum Conflict { OVERWRITE, NUMBER, SKIP }
    public enum ThemeMode { LIGHT, DARK, AUTO }

    // ---- 출력 (기존 키)
    public boolean outputSameAsSource = false;
    public String outputDir = defaultOutputDir();
    public Conflict conflict = Conflict.NUMBER;
    public int threads = 2;
    public XlsxOptions options = new XlsxOptions();

    // ---- 출력 (신규)
    /** 폴더를 추가했을 때 그 안의 하위 폴더 구조를 출력 폴더에도 그대로 만든다. */
    public boolean keepStructure = false;
    /** 파일명 템플릿. {이름} {날짜} {시각} 치환. */
    public String nameTemplate = "{이름}";
    /** 폴더 추가/끌어놓기 시 하위 폴더까지 검색. */
    public boolean includeSubfolders = true;

    // ---- 모양
    public ThemeMode theme = ThemeMode.LIGHT;
    public String accent = "#0F6CBD";
    /** 글자 크기 배율(%). 90~140. */
    public int fontScale = 100;

    // ---- 알림
    public boolean notifyDone = true;
    public boolean notifySound = false;
    public boolean openFolderWhenDone = false;

    // ---- 업데이트
    /** 시작할 때 새 버전 확인. */
    public boolean checkUpdates = true;
    /** 사용자가 "이 버전 건너뛰기"를 누른 버전. */
    public String skipVersion = "";

    // ---- 상태 기억
    public boolean onboardingDone = false;
    public String activePreset = "";
    public String lastDir = "";
    public List<String> recentDirs = new ArrayList<>();
    public int winX = Integer.MIN_VALUE, winY = Integer.MIN_VALUE, winW = 1200, winH = 780;
    public boolean winMaximized = false;
    public int splitPos = -1;
    public boolean showDetail = true;
    /** 숨긴 표 열(모델 인덱스, 쉼표). */
    public String hiddenCols = "";
    /** 열 너비(모델 인덱스 순, 쉼표). */
    public String colWidths = "";

    /** 앱 데이터 폴더. 시스템 속성 table_extract.home 으로 바꿀 수 있다(테스트/스크린샷용). */
    public static Path appDir() {
        String o = System.getProperty("table_extract.home");
        if (o != null && !o.isBlank()) return Paths.get(o);
        String base = System.getenv("APPDATA");
        return base != null ? Paths.get(base, "table_extract") : Paths.get(System.getProperty("user.home"), ".table_extract");
    }

    /** 기본 출력 폴더 = 사용자의 '다운로드' 폴더 (폴더 위치를 옮겨 둔 경우도 레지스트리로 확인). */
    public static String defaultOutputDir() {
        try {
            Process pr = new ProcessBuilder("reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\User Shell Folders",
                    "/v", "{374DE290-123F-4565-9164-39C4925E467B}").redirectErrorStream(true).start();
            String out = new String(pr.getInputStream().readAllBytes(), java.nio.charset.Charset.forName("MS949"));
            pr.waitFor();
            for (String line : out.split("\\R")) {
                int i = line.indexOf("REG_");
                if (i < 0) continue;
                String v = line.substring(line.indexOf(' ', i)).trim();
                for (var e : System.getenv().entrySet())
                    v = v.replaceAll("(?i)%" + java.util.regex.Pattern.quote(e.getKey()) + "%", java.util.regex.Matcher.quoteReplacement(e.getValue()));
                if (!v.isBlank() && !v.contains("%") && new File(v).isDirectory()) return v;
            }
        } catch (Exception ignored) { }
        return Paths.get(System.getProperty("user.home"), "Downloads").toString();
    }

    public static Path file() { return appDir().resolve("settings.properties"); }

    public static Settings load() { return load(file()); }

    public static Settings load(Path f) {
        Settings s = new Settings();
        if (!Files.exists(f)) return s;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(r);
            s.read(p);
        } catch (Exception ignored) { }
        return s;
    }

    private void read(Properties p) {
        outputSameAsSource = bool(p, "outputSameAsSource", false);
        outputDir = p.getProperty("outputDir", "");
        if (outputDir.isBlank()) outputDir = defaultOutputDir();
        conflict = en(Conflict.class, p.getProperty("conflict"), Conflict.NUMBER);
        threads = clamp(num(p, "threads", 2), 1, 8);
        var o = options;
        o.mergePageTables = bool(p, "opt.mergePageTables", o.mergePageTables);
        o.prefixNumber = bool(p, "opt.prefixNumber", o.prefixNumber);
        o.includeFooter = bool(p, "opt.includeFooter", o.includeFooter);
        o.includePictures = bool(p, "opt.includePictures", o.includePictures);
        o.keepFormatting = bool(p, "opt.keepFormatting", o.keepFormatting);
        o.includeBodyText = bool(p, "opt.includeBodyText", o.includeBodyText);
        o.sheetNaming = en(XlsxOptions.SheetNaming.class, p.getProperty("opt.sheetNaming"), XlsxOptions.SheetNaming.AUTO);

        keepStructure = bool(p, "keepStructure", keepStructure);
        nameTemplate = p.getProperty("nameTemplate", nameTemplate);
        if (nameTemplate.isBlank()) nameTemplate = "{이름}";
        includeSubfolders = bool(p, "includeSubfolders", includeSubfolders);
        theme = en(ThemeMode.class, p.getProperty("theme"), theme);
        accent = p.getProperty("accent", accent);
        fontScale = clamp(num(p, "fontScale", 100), 90, 140);
        notifyDone = bool(p, "notifyDone", notifyDone);
        notifySound = bool(p, "notifySound", notifySound);
        openFolderWhenDone = bool(p, "openFolderWhenDone", openFolderWhenDone);
        checkUpdates = bool(p, "checkUpdates", true);
        skipVersion = p.getProperty("skipVersion", "");
        onboardingDone = bool(p, "onboardingDone", onboardingDone);
        activePreset = p.getProperty("activePreset", "");
        lastDir = p.getProperty("lastDir", "");
        recentDirs = new ArrayList<>();
        for (String d : p.getProperty("recentDirs", "").split("\\|")) if (!d.isBlank()) recentDirs.add(d);
        winX = num(p, "win.x", winX); winY = num(p, "win.y", winY);
        winW = num(p, "win.w", winW); winH = num(p, "win.h", winH);
        winMaximized = bool(p, "win.max", false);
        splitPos = num(p, "split", -1);
        showDetail = bool(p, "showDetail", true);
        hiddenCols = p.getProperty("cols.hidden", "");
        colWidths = p.getProperty("cols.width", "");
    }

    private Properties toProperties() {
        Properties p = new Properties();
        p.setProperty("outputSameAsSource", String.valueOf(outputSameAsSource));
        p.setProperty("outputDir", outputDir);
        p.setProperty("conflict", conflict.name());
        p.setProperty("threads", String.valueOf(threads));
        p.setProperty("opt.mergePageTables", String.valueOf(options.mergePageTables));
        p.setProperty("opt.prefixNumber", String.valueOf(options.prefixNumber));
        p.setProperty("opt.includeFooter", String.valueOf(options.includeFooter));
        p.setProperty("opt.includePictures", String.valueOf(options.includePictures));
        p.setProperty("opt.keepFormatting", String.valueOf(options.keepFormatting));
        p.setProperty("opt.includeBodyText", String.valueOf(options.includeBodyText));
        p.setProperty("opt.sheetNaming", options.sheetNaming.name());
        p.setProperty("keepStructure", String.valueOf(keepStructure));
        p.setProperty("nameTemplate", nameTemplate);
        p.setProperty("includeSubfolders", String.valueOf(includeSubfolders));
        p.setProperty("theme", theme.name());
        p.setProperty("accent", accent);
        p.setProperty("fontScale", String.valueOf(fontScale));
        p.setProperty("notifyDone", String.valueOf(notifyDone));
        p.setProperty("notifySound", String.valueOf(notifySound));
        p.setProperty("openFolderWhenDone", String.valueOf(openFolderWhenDone));
        p.setProperty("checkUpdates", String.valueOf(checkUpdates));
        p.setProperty("skipVersion", skipVersion);
        p.setProperty("onboardingDone", String.valueOf(onboardingDone));
        p.setProperty("activePreset", activePreset);
        p.setProperty("lastDir", lastDir);
        p.setProperty("recentDirs", String.join("|", recentDirs));
        p.setProperty("win.x", String.valueOf(winX));
        p.setProperty("win.y", String.valueOf(winY));
        p.setProperty("win.w", String.valueOf(winW));
        p.setProperty("win.h", String.valueOf(winH));
        p.setProperty("win.max", String.valueOf(winMaximized));
        p.setProperty("split", String.valueOf(splitPos));
        p.setProperty("showDetail", String.valueOf(showDetail));
        p.setProperty("cols.hidden", hiddenCols);
        p.setProperty("cols.width", colWidths);
        return p;
    }

    public synchronized void save() { saveTo(file()); }

    public synchronized boolean saveTo(Path f) {
        try {
            if (f.getParent() != null) Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) { toProperties().store(w, "table_extract"); }
            return true;
        } catch (IOException e) { return false; }
    }

    /** 다른 설정 객체의 값을 모두 복사(설정 창에서 작업본 → 실제 설정 반영용). */
    public void copyFrom(Settings o) { read(o.toProperties()); }

    public Settings copy() { Settings s = new Settings(); s.copyFrom(this); return s; }

    /** 최근 사용 폴더 맨 앞에 추가(최대 8개). */
    public void addRecentDir(String dir) {
        if (dir == null || dir.isBlank()) return;
        recentDirs.remove(dir);
        recentDirs.add(0, dir);
        while (recentDirs.size() > 8) recentDirs.remove(recentDirs.size() - 1);
        lastDir = dir;
    }

    private static boolean bool(Properties p, String k, boolean d) { return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d))); }
    private static int num(Properties p, String k, int d) {
        try { return Integer.parseInt(p.getProperty(k, String.valueOf(d)).trim()); } catch (Exception e) { return d; }
    }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static <E extends Enum<E>> E en(Class<E> c, String v, E d) {
        if (v == null) return d;
        try { return Enum.valueOf(c, v.trim()); } catch (Exception e) { return d; }
    }
}
