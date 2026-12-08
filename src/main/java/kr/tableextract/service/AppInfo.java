package kr.tableextract.service;

import java.io.InputStream;
import java.util.Properties;

/** 빌드 때 채워지는 /app.properties (버전, 빌드 날짜). */
public final class AppInfo {
    public static final String NAME = "HWP 표 → Excel 변환기";
    public static final String VERSION;
    public static final String BUILD_DATE;

    static {
        Properties p = new Properties();
        try (InputStream in = AppInfo.class.getResourceAsStream("/app.properties")) {
            if (in != null) p.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
        String v = p.getProperty("version", "dev");
        VERSION = v.startsWith("$") ? "dev" : v;
        String b = p.getProperty("buildDate", "");
        BUILD_DATE = b.startsWith("$") ? "" : b;
    }

    private AppInfo() { }
}