package kr.tableextract.service;

import kr.tableextract.config.Settings;
import kr.tableextract.excel.XlsxOptions;
import kr.tableextract.excel.XlsxWriter;
import kr.tableextract.hwp.HwpTableExtractor;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.model.Table;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * 변환 작업 실행기. 리스너는 작업 스레드에서 호출되므로 UI는 EDT로 넘겨야 한다.
 * <ul>
 *   <li>실행 중 파일 추가: {@link #add(ConvertJob)}</li>
 *   <li>일시정지/재개: 다음 파일을 시작하기 전에 멈춘다(진행 중인 파일은 마무리).</li>
 *   <li>취소: 대기 중인 파일은 '취소'로 표시하고, 진행 중인 파일은 끝까지 마친다(안전 종료).</li>
 *   <li>결과는 임시 파일(.part)에 쓴 뒤 이름을 바꿔서, 중간에 실패해도 깨진 xlsx 가 남지 않는다.</li>
 * </ul>
 */
public class ConvertService {
    private final Settings settings;
    private final Consumer<ConvertJob> listener;
    private ThreadPoolExecutor pool;
    private Runnable onAllDone;
    private final AtomicBoolean canceled = new AtomicBoolean();
    private volatile boolean paused;
    private final Object gate = new Object();
    private int pending;
    private boolean active;
    private XlsxOptions opts;
    /** 이번 실행에서 이미 배정한 출력 경로(동시 처리 시 같은 이름 충돌 방지). */
    private final Set<String> reserved = new HashSet<>();

    public ConvertService(Settings settings, Consumer<ConvertJob> listener) {
        this.settings = settings;
        this.listener = listener;
    }

    /** 비동기 실행. 모든 작업이 끝나면 onAllDone 호출. */
    public void start(List<ConvertJob> jobs, Runnable onAllDone) {
        Runnable cb = null;
        synchronized (this) {
            canceled.set(false);
            paused = false;
            active = true;
            pending = jobs.size();
            this.onAllDone = onAllDone;
            opts = settings.options.copy();
            synchronized (reserved) { reserved.clear(); }
            int n = Math.max(1, settings.threads);
            pool = new ThreadPoolExecutor(n, n, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), r -> {
                Thread t = new Thread(r, "convert");
                t.setDaemon(true);
                return t;
            });
            for (ConvertJob j : jobs) { j.reset(); listener.accept(j); }
            if (jobs.isEmpty()) cb = finishLocked();
            else for (ConvertJob j : jobs) pool.execute(() -> task(j));
        }
        if (cb != null) cb.run();
    }

    /** 실행 중인 세션에 파일을 더한다. 세션이 없거나 취소 중이면 false. */
    public synchronized boolean add(ConvertJob j) {
        if (!active || canceled.get()) return false;
        j.reset();
        pending++;
        listener.accept(j);
        pool.execute(() -> task(j));
        return true;
    }

    public synchronized boolean isActive() { return active; }
    public boolean isPaused() { return paused; }
    public boolean isCanceled() { return canceled.get(); }

    public void pause() { paused = true; }

    public void resume() {
        paused = false;
        synchronized (gate) { gate.notifyAll(); }
    }

    public void cancel() {
        canceled.set(true);
        synchronized (gate) { gate.notifyAll(); }
    }

    private void task(ConvertJob j) {
        try {
            synchronized (gate) {
                while (paused && !canceled.get()) {
                    try { gate.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
                }
            }
            run(j);
        } finally {
            Runnable cb = null;
            synchronized (this) {
                if (--pending == 0) cb = finishLocked();
            }
            if (cb != null) cb.run();
        }
    }

    private Runnable finishLocked() {
        active = false;
        if (pool != null) pool.shutdown();
        Runnable cb = onAllDone;
        onAllDone = null;
        return cb;
    }

    /** 동기 변환(테스트/CLI 용). */
    public void run(ConvertJob j) {
        if (canceled.get() || j.status == JobStatus.CANCELED) { set(j, JobStatus.CANCELED, "취소됨"); return; }
        j.startedAt = System.currentTimeMillis();
        set(j, JobStatus.RUNNING, "");
        long t0 = System.currentTimeMillis();
        File tmp = null;
        try {
            XlsxOptions o = opts != null ? opts : settings.options;
            File out = resolveOutput(j);
            if (out == null) { j.elapsedMs = System.currentTimeMillis() - t0; set(j, JobStatus.SKIPPED, "이미 결과 파일이 있어 건너뜀"); return; }
            List<String> warn = new java.util.ArrayList<>();
            List<Table> tables = HwpTableExtractor.extract(j.source, o, warn);
            j.warnings.clear(); j.warnings.addAll(warn);
            j.tableCount = tables.size();
            if (tables.isEmpty()) {
                release(out);
                j.elapsedMs = System.currentTimeMillis() - t0;
                set(j, JobStatus.NO_TABLE, "문서에 표가 없습니다");
                return;
            }
            File dir = out.getAbsoluteFile().getParentFile();
            dir.mkdirs();
            tmp = new File(dir, out.getName() + ".part");
            XlsxWriter.write(tables, tmp, o);
            Files.move(tmp.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            tmp = null;
            j.output = out;
            j.elapsedMs = System.currentTimeMillis() - t0;
            j.outputBytes = out.length();
            int pics = 0;
            for (Table t : tables) for (var c : t.cells) pics += c.images.size();
            j.pictureCount = pics;
            set(j, JobStatus.DONE, "표 " + tables.size() + "개 → " + out.getName());
        } catch (Throwable e) {
            j.elapsedMs = System.currentTimeMillis() - t0;
            j.detail = stackTrace(e);
            set(j, JobStatus.FAILED, friendly(e));
        } finally {
            if (tmp != null) tmp.delete();
        }
    }

    private void set(ConvertJob j, JobStatus s, String msg) {
        j.status = s; j.message = msg;
        if (s != JobStatus.RUNNING && s != JobStatus.WAITING) j.finishedAt = System.currentTimeMillis();
        listener.accept(j);
    }

    /** 예외를 사용자가 읽을 수 있는 한 줄로. 전문은 ConvertJob.detail 에 있다. */
    static String friendly(Throwable e) {
        String m = e.getMessage();
        String cls = e.getClass().getSimpleName();
        if (e instanceof OutOfMemoryError) return "메모리가 부족합니다 (" + cls + ")";
        if (e instanceof java.io.FileNotFoundException || e instanceof java.nio.file.NoSuchFileException) return "파일을 찾을 수 없습니다: " + (m == null ? "" : m);
        if (e instanceof java.nio.file.AccessDeniedException) return "파일에 접근할 수 없습니다(다른 프로그램이 사용 중이거나 권한 없음): " + m;
        if (m != null && m.toLowerCase(Locale.ROOT).contains("being used by another process")) return "결과 파일이 다른 프로그램(Excel 등)에서 열려 있습니다. 닫고 다시 시도하세요.";
        return m == null ? cls : cls + ": " + m;
    }

    private static String stackTrace(Throwable e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    // ------------------------------------------------------------ 출력 경로

    /** 이전 시그니처 호환(테스트용). */
    File resolveOutput(File src) { return resolveOutput(new ConvertJob(src)); }

    /** 출력 파일 경로를 정하고 예약한다. 충돌 정책이 SKIP 이고 이미 파일이 있으면 null. */
    File resolveOutput(ConvertJob j) {
        File src = j.source;
        File dir;
        if (settings.outputSameAsSource) {
            dir = src.getAbsoluteFile().getParentFile();
        } else {
            dir = new File(settings.outputDir.isBlank() ? Settings.defaultOutputDir() : settings.outputDir);
            if (settings.keepStructure && j.baseDir != null) {
                try {
                    Path rel = j.baseDir.getAbsoluteFile().toPath().relativize(src.getAbsoluteFile().toPath().getParent());
                    String top = j.baseDir.getName();
                    File root = top.isEmpty() ? dir : new File(dir, top);
                    dir = rel.toString().isEmpty() ? root : new File(root, rel.toString());
                } catch (Exception ignored) { }
            }
        }
        String base = src.getName().replaceFirst("(?i)\\.hwp$", "");
        String name = applyTemplate(settings.nameTemplate, base);
        synchronized (reserved) {
            File out = new File(dir, name + ".xlsx");
            boolean taken = reserved.contains(key(out));
            if (settings.conflict == Settings.Conflict.SKIP && !taken && out.exists()) return null;
            if (settings.conflict != Settings.Conflict.OVERWRITE || taken) {
                int k = 1;
                while (out.exists() || reserved.contains(key(out))) out = new File(dir, name + " (" + k++ + ").xlsx");
            }
            reserved.add(key(out));
            return out;
        }
    }

    private void release(File out) { synchronized (reserved) { reserved.remove(key(out)); } }

    private static String key(File f) { return f.getAbsolutePath().toLowerCase(Locale.ROOT); }

    /** {이름} {날짜} {시각} 치환 + 파일명에 쓸 수 없는 글자 제거. 결과가 비면 원래 이름. */
    public static String applyTemplate(String template, String base) {
        LocalDateTime now = LocalDateTime.now();
        String t = (template == null || template.isBlank()) ? "{이름}" : template;
        t = t.replace("{이름}", base)
                .replace("{날짜}", now.format(DateTimeFormatter.ofPattern("yyyyMMdd")))
                .replace("{시각}", now.format(DateTimeFormatter.ofPattern("HHmmss")));
        t = t.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
        t = t.replaceAll("[. ]+$", "");
        return t.isEmpty() ? base : t;
    }
}
