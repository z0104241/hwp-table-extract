package kr.tableextract.service;

import kr.tableextract.config.Settings;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** 가벼운 앱 로그. 메모리(최근 2000줄) + %APPDATA%/table_extract/logs/app-날짜.log. */
public final class AppLog {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final Deque<String> RING = new ArrayDeque<>();
    private static final Deque<String> ERRORS = new ArrayDeque<>();
    private static final List<Consumer<String>> LISTENERS = new CopyOnWriteArrayList<>();
    private static boolean fileOk = true;

    private AppLog() { }

    public static Path dir() { return Settings.appDir().resolve("logs"); }

    public static void info(String msg) { log("INFO ", msg, null); }
    public static void warn(String msg) { log("WARN ", msg, null); }
    public static void error(String msg, Throwable t) { log("ERROR", msg, t); }

    private static void log(String level, String msg, Throwable t) {
        StringBuilder sb = new StringBuilder();
        sb.append(LocalDateTime.now().format(TS)).append(' ').append(level).append(' ').append(msg);
        if (t != null) {
            StringWriter sw = new StringWriter();
            t.printStackTrace(new PrintWriter(sw));
            sb.append('\n').append(sw.toString().stripTrailing());
        }
        String line = sb.toString();
        synchronized (RING) {
            RING.addLast(line);
            while (RING.size() > 2000) RING.removeFirst();
            if (!level.startsWith("INFO")) { ERRORS.addLast(line); while (ERRORS.size() > 50) ERRORS.removeFirst(); }
        }
        writeFile(line);
        for (Consumer<String> l : LISTENERS) { try { l.accept(line); } catch (Exception ignored) { } }
    }

    private static synchronized void writeFile(String line) {
        if (!fileOk) return;
        try {
            Path d = dir();
            Files.createDirectories(d);
            Path f = d.resolve("app-" + LocalDate.now() + ".log");
            Files.writeString(f, LocalDate.now() + " " + line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { fileOk = false; }
    }

    /** 14일 지난 로그 파일 삭제. */
    public static void cleanOld() {
        try (var s = Files.list(dir())) {
            long limit = System.currentTimeMillis() - 14L * 24 * 3600 * 1000;
            s.filter(p -> p.toFile().lastModified() < limit).forEach(p -> p.toFile().delete());
        } catch (Exception ignored) { }
    }

    public static List<String> snapshot() { synchronized (RING) { return new ArrayList<>(RING); } }
    public static List<String> recentErrors(int n) {
        synchronized (RING) {
            List<String> l = new ArrayList<>(ERRORS);
            return l.subList(Math.max(0, l.size() - n), l.size());
        }
    }
    public static void addListener(Consumer<String> l) { LISTENERS.add(l); }
    public static void removeListener(Consumer<String> l) { LISTENERS.remove(l); }
    public static void clearMemory() { synchronized (RING) { RING.clear(); } }
}