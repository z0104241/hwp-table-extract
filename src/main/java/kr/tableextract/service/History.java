package kr.tableextract.service;

import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/** 변환 이력. %APPDATA%/table_extract/history.tsv (탭 구분, 최근 5000건 유지). */
public final class History {
    public static final class Entry {
        public final long time;
        public final String file, output, status, message;
        public final int sheets, pictures, warnings;
        public final long elapsedMs, bytes;

        public Entry(long time, String file, String output, String status, int sheets, int pictures,
                     long elapsedMs, long bytes, int warnings, String message) {
            this.time = time; this.file = file; this.output = output; this.status = status; this.sheets = sheets;
            this.pictures = pictures; this.elapsedMs = elapsedMs; this.bytes = bytes; this.warnings = warnings; this.message = message;
        }
    }

    private static final int MAX = 5000;
    private static int appended;

    private History() { }

    public static Path file() { return Settings.appDir().resolve("history.tsv"); }

    private static String clean(String s) { return s == null ? "" : s.replace('\t', ' ').replace('\r', ' ').replace('\n', ' '); }

    public static synchronized void append(ConvertJob j) {
        if (j.status == JobStatus.CANCELED || j.status == JobStatus.WAITING || j.status == JobStatus.RUNNING) return;
        String line = String.join("\t",
                String.valueOf(j.finishedAt > 0 ? j.finishedAt : System.currentTimeMillis()),
                clean(j.source.getAbsolutePath()), j.output == null ? "" : clean(j.output.getAbsolutePath()),
                j.status.name(), String.valueOf(j.tableCount), String.valueOf(j.pictureCount),
                String.valueOf(j.elapsedMs), String.valueOf(j.outputBytes), String.valueOf(j.warnings.size()), clean(j.message));
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Files.writeString(f, line + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            if (++appended % 200 == 0) trim();
        } catch (IOException e) { AppLog.warn("이력 저장 실패: " + e.getMessage()); }
    }

    private static void trim() {
        List<Entry> all = load();
        if (all.size() <= MAX) return;
        write(all.subList(all.size() - MAX, all.size()));
    }

    /** 오래된 순서로 반환. */
    public static synchronized List<Entry> load() {
        List<Entry> r = new ArrayList<>();
        Path f = file();
        if (!Files.exists(f)) return r;
        try {
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                String[] p = line.split("\t", -1);
                if (p.length < 10) continue;
                try {
                    r.add(new Entry(Long.parseLong(p[0]), p[1], p[2], p[3], Integer.parseInt(p[4]), Integer.parseInt(p[5]),
                            Long.parseLong(p[6]), Long.parseLong(p[7]), Integer.parseInt(p[8]), p[9]));
                } catch (NumberFormatException ignored) { }
            }
        } catch (IOException e) { AppLog.warn("이력 읽기 실패: " + e.getMessage()); }
        return r;
    }

    private static void write(List<Entry> list) {
        try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            for (Entry e : list) {
                w.write(String.join("\t", String.valueOf(e.time), e.file, e.output, e.status, String.valueOf(e.sheets),
                        String.valueOf(e.pictures), String.valueOf(e.elapsedMs), String.valueOf(e.bytes),
                        String.valueOf(e.warnings), e.message));
                w.write(System.lineSeparator());
            }
        } catch (IOException ignored) { }
    }

    public static synchronized void clear() {
        try { Files.deleteIfExists(file()); } catch (IOException ignored) { }
    }
}