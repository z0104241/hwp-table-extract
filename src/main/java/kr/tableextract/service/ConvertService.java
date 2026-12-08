package kr.tableextract.service;

import kr.tableextract.config.Settings;
import kr.tableextract.excel.XlsxWriter;
import kr.tableextract.hwp.HwpTableExtractor;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.model.Table;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** 변환 작업 실행기. 리스너는 작업 스레드에서 호출되므로 UI는 EDT로 넘겨야 한다. */
public class ConvertService {
    private final Settings settings;
    private final Consumer<ConvertJob> listener;
    private ExecutorService pool;
    private final AtomicBoolean canceled = new AtomicBoolean();

    public ConvertService(Settings settings, Consumer<ConvertJob> listener) {
        this.settings = settings;
        this.listener = listener;
    }

    /** 비동기 실행. 모든 작업이 끝나면 onAllDone 호출. */
    public synchronized void start(List<ConvertJob> jobs, Runnable onAllDone) {
        canceled.set(false);
        pool = Executors.newFixedThreadPool(Math.max(1, settings.threads), r -> {
            Thread t = new Thread(r, "convert");
            t.setDaemon(true);
            return t;
        });
        ExecutorService p = pool;
        for (ConvertJob j : jobs) {
            j.reset();
            listener.accept(j);
        }
        Thread waiter = new Thread(() -> {
            java.util.List<java.util.concurrent.Future<?>> fs = new java.util.ArrayList<>();
            for (ConvertJob j : jobs) fs.add(p.submit(() -> run(j)));
            for (var f : fs) { try { f.get(); } catch (Exception ignored) { } }
            p.shutdown();
            if (onAllDone != null) onAllDone.run();
        }, "convert-waiter");
        waiter.setDaemon(true);
        waiter.start();
    }

    public void cancel() { canceled.set(true); }

    /** 동기 변환(테스트/CLI 용). */
    public void run(ConvertJob j) {
        if (canceled.get()) { set(j, JobStatus.CANCELED, "취소됨"); return; }
        set(j, JobStatus.RUNNING, "");
        long t0 = System.currentTimeMillis();
        try {
            List<Table> tables = HwpTableExtractor.extract(j.source, settings.options);
            j.tableCount = tables.size();
            if (tables.isEmpty()) { set(j, JobStatus.NO_TABLE, "문서에 표가 없습니다"); return; }
            File out = resolveOutput(j.source);
            XlsxWriter.write(tables, out, settings.options);
            j.output = out;
            j.elapsedMs = System.currentTimeMillis() - t0;
            j.outputBytes = out.length();
            for (Table t : tables) for (var c : t.cells) j.pictureCount += c.images.size();
            set(j, JobStatus.DONE, "표 " + tables.size() + "개 → " + out.getName());
        } catch (Throwable e) {
            String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getClass().getSimpleName() + ": " + e.getMessage();
            set(j, JobStatus.FAILED, m);
        }
    }

    private void set(ConvertJob j, JobStatus s, String msg) {
        j.status = s; j.message = msg;
        listener.accept(j);
    }

    File resolveOutput(File src) {
        File dir = settings.outputSameAsSource
                ? src.getAbsoluteFile().getParentFile()
                : new File(settings.outputDir.isBlank() ? Settings.defaultOutputDir() : settings.outputDir);
        dir.mkdirs();
        String base = src.getName().replaceFirst("(?i)\\.hwp$", "");
        File out = new File(dir, base + ".xlsx");
        if (settings.conflict == Settings.Conflict.NUMBER) {
            int k = 1;
            while (out.exists()) out = new File(dir, base + " (" + k++ + ").xlsx");
        }
        return out;
    }
}
