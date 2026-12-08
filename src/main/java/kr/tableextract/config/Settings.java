package kr.tableextract.config;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

/** 사용자 설정. %APPDATA%/table_extract/settings.properties */
public class Settings {
    public enum Conflict { OVERWRITE, NUMBER }

    public boolean outputSameAsSource = false;
    public String outputDir = defaultOutputDir();
    public Conflict conflict = Conflict.NUMBER;
    public int threads = 2;
    public kr.tableextract.excel.XlsxOptions options = new kr.tableextract.excel.XlsxOptions();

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

    static Path file() {
        String base = System.getenv("APPDATA");
        Path dir = base != null ? Paths.get(base, "table_extract") : Paths.get(System.getProperty("user.home"), ".table_extract");
        return dir.resolve("settings.properties");
    }

    public static Settings load() {
        Settings s = new Settings();
        Path f = file();
        if (!Files.exists(f)) return s;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(r);
            s.outputSameAsSource = Boolean.parseBoolean(p.getProperty("outputSameAsSource", "false"));
            s.outputDir = p.getProperty("outputDir", "");
            if (s.outputDir.isBlank()) s.outputDir = defaultOutputDir();
            s.conflict = Conflict.valueOf(p.getProperty("conflict", "NUMBER"));
            s.threads = Math.max(1, Math.min(8, Integer.parseInt(p.getProperty("threads", "2"))));
            var o = s.options;
            o.mergePageTables = bool(p, "opt.mergePageTables", o.mergePageTables);
            o.prefixNumber = bool(p, "opt.prefixNumber", o.prefixNumber);
            o.includeFooter = bool(p, "opt.includeFooter", o.includeFooter);
            o.hideOutside = bool(p, "opt.hideOutside", o.hideOutside);
            o.includePictures = bool(p, "opt.includePictures", o.includePictures);
            o.keepFormatting = bool(p, "opt.keepFormatting", o.keepFormatting);
            o.includeBodyText = bool(p, "opt.includeBodyText", o.includeBodyText);
            try { o.sheetNaming = kr.tableextract.excel.XlsxOptions.SheetNaming.valueOf(p.getProperty("opt.sheetNaming", "AUTO")); } catch (Exception ignored) { }
        } catch (Exception ignored) { }
        return s;
    }

    private static boolean bool(Properties p, String k, boolean d) {
        return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d)));
    }

    public void save() {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Properties p = new Properties();
            p.setProperty("outputSameAsSource", String.valueOf(outputSameAsSource));
            p.setProperty("outputDir", outputDir);
            p.setProperty("conflict", conflict.name());
            p.setProperty("threads", String.valueOf(threads));
            p.setProperty("opt.mergePageTables", String.valueOf(options.mergePageTables));
            p.setProperty("opt.prefixNumber", String.valueOf(options.prefixNumber));
            p.setProperty("opt.includeFooter", String.valueOf(options.includeFooter));
            p.setProperty("opt.hideOutside", String.valueOf(options.hideOutside));
            p.setProperty("opt.includePictures", String.valueOf(options.includePictures));
            p.setProperty("opt.keepFormatting", String.valueOf(options.keepFormatting));
            p.setProperty("opt.includeBodyText", String.valueOf(options.includeBodyText));
            p.setProperty("opt.sheetNaming", options.sheetNaming.name());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) { p.store(w, "table_extract"); }
        } catch (IOException ignored) { }
    }
}
