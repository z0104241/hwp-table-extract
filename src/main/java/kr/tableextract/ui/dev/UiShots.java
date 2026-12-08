package kr.tableextract.ui.dev;

import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.service.AppLog;
import kr.tableextract.service.History;
import kr.tableextract.ui.MainFrame;
import kr.tableextract.ui.components.Toasts;
import kr.tableextract.ui.dialogs.*;
import kr.tableextract.ui.theme.Theme;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 개발용: 창/다이얼로그를 PNG 로 렌더링한다. `--screenshot <폴더>` */
public final class UiShots {
    private UiShots() { }

    private static File out;

    public static void run(File dir) throws Exception {
        out = dir;
        dir.mkdirs();
        File home = new File(dir, "_home");
        home.mkdirs();
        System.setProperty("table_extract.home", home.getAbsolutePath());
        System.setProperty("file.encoding", "UTF-8");
        for (boolean dark : new boolean[]{false, true}) {
            String tag = dark ? "dark" : "light";
            Settings s = new Settings();
            s.outputDir = "D:\\변환결과";
            s.theme = dark ? Settings.ThemeMode.DARK : Settings.ThemeMode.LIGHT;
            on(() -> {
                JFrame.setDefaultLookAndFeelDecorated(true);
                JDialog.setDefaultLookAndFeelDecorated(true);
                Theme.apply(s);
            });
            fakeHistory();
            fakeLog();
            MainFrame[] fh = new MainFrame[1];
            on(() -> { fh[0] = new MainFrame(s); fh[0].setSize(1280, 800); fh[0].setLocation(20, 20); fh[0].setVisible(true); });
            MainFrame f = fh[0];
            Thread.sleep(700);
            shot(f.getRootPane(), tag + "-1-empty");

            on(() -> { f.addJobs(fakeJobs()); });
            Thread.sleep(300);
            on(() -> {
                f.queuePanel().table().setRowSelectionInterval(1, 1);
            });
            Thread.sleep(400);
            on(() -> f.toasts().show(Toasts.Kind.SUCCESS, "변환이 끝났습니다", "완료 9 · 표 없음 1 · 실패 1\n소요 12.4초"));
            Thread.sleep(300);
            shot(f.getRootPane(), tag + "-2-filled");

            on(() -> { f.queuePanel().table().setRowSelectionInterval(3, 3); });
            Thread.sleep(300);
            shot(f.getRootPane(), tag + "-3-detail-failed");

            on(() -> { f.queuePanel().table().setRowSelectionInterval(0, 4); });
            Thread.sleep(300);
            shot(f.getRootPane(), tag + "-4-multi");

            on(() -> {
                f.queuePanel().table().clearSelection();
                for (ConvertJob j : f.queuePanel().model().jobs()) if (j.status == JobStatus.DONE && j.tableCount % 2 == 0) { j.reset(); }
                int i = 0;
                for (ConvertJob j : f.queuePanel().model().jobs()) {
                    if (i++ == 2) { j.status = JobStatus.RUNNING; j.startedAt = System.currentTimeMillis(); }
                    if (i == 3) { j.status = JobStatus.RUNNING; }
                    f.queuePanel().model().touch(j);
                }
                f.demoRunning(5, 14, false);
            });
            Thread.sleep(500);
            shot(f.getRootPane(), tag + "-5-running");

            on(() -> { f.demoEmptyProgress(); f.tabs().setSelectedIndex(1); });
            Thread.sleep(400);
            shot(f.getRootPane(), tag + "-6-history");
            on(() -> f.tabs().setSelectedIndex(2));
            Thread.sleep(300);
            shot(f.getRootPane(), tag + "-7-log");
            on(() -> f.tabs().setSelectedIndex(0));

            String[] names = {"output", "options", "perf", "appearance", "notify", "advanced"};
            for (int p = 0; p < 6; p++) {
                if (dark && p != 0 && p != 3) continue;
                final int page = p;
                SettingsDialog[] sd = new SettingsDialog[1];
                on(() -> { sd[0] = new SettingsDialog(f, s, () -> { }); sd[0].showPage(page); sd[0].setLocation(80, 60); sd[0].setVisible(true); });
                Thread.sleep(500);
                shot(sd[0].getRootPane(), tag + "-8-settings-" + names[p]);
                on(() -> sd[0].dispose());
            }
            if (!dark) {
                HelpDialog[] hd = new HelpDialog[1];
                on(() -> { hd[0] = new HelpDialog(f); hd[0].setVisible(true); });
                Thread.sleep(500);
                shot(hd[0].getRootPane(), tag + "-9-help");
                on(() -> hd[0].dispose());
                AboutDialog[] ad = new AboutDialog[1];
                on(() -> { ad[0] = new AboutDialog(f, s, () -> "전체 14"); ad[0].setVisible(true); });
                Thread.sleep(500);
                shot(ad[0].getRootPane(), tag + "-9-about");
                on(() -> ad[0].dispose());
                OnboardingDialog[] od = new OnboardingDialog[1];
                on(() -> { od[0] = new OnboardingDialog(f, s); od[0].setVisible(true); });
                Thread.sleep(500);
                shot(od[0].getRootPane(), tag + "-9-onboarding");
                on(() -> od[0].dispose());
            }
            on(() -> { f.dispose(); });
        }
        if (System.getProperty("shots.perf") != null) perf();
        if (System.getProperty("shots.data") != null) real(new File(System.getProperty("shots.data")));
        System.exit(0);
    }

    /** 5000개 항목이 빠르게 갱신될 때 EDT 응답 지연을 잰다(-Dshots.perf=1). */
    private static void perf() throws Exception {
        Settings s = new Settings();
        on(() -> { JFrame.setDefaultLookAndFeelDecorated(true); Theme.apply(s); });
        MainFrame[] fh = new MainFrame[1];
        on(() -> { fh[0] = new MainFrame(s); fh[0].setSize(1280, 800); fh[0].setVisible(true); });
        MainFrame f = fh[0];
        List<ConvertJob> jobs = new ArrayList<>();
        for (int i = 0; i < 5000; i++) jobs.add(new ConvertJob(new File("D:\\perf\\폴더" + (i % 40), "문서-" + i + ".hwp")));
        long t0 = System.nanoTime();
        on(() -> f.addJobs(jobs));
        System.out.println("perf: add 5000 = " + (System.nanoTime() - t0) / 1_000_000 + "ms");
        on(() -> f.demoRunning(0, 5000, false));
        Thread worker = new Thread(() -> {
            for (ConvertJob j : jobs) {
                j.status = JobStatus.RUNNING; f.queuePanel().model().touch(j);
                j.status = JobStatus.DONE; j.tableCount = 2; j.elapsedMs = 500; j.outputBytes = 40_000; j.finishedAt = System.currentTimeMillis();
                f.queuePanel().model().touch(j);
                try { Thread.sleep(2); } catch (InterruptedException ignored) { }
            }
        });
        worker.start();
        long max = 0; int over = 0; List<Long> lat = new ArrayList<>();
        while (worker.isAlive()) {
            long a = System.nanoTime();
            SwingUtilities.invokeAndWait(() -> { });
            long d = (System.nanoTime() - a) / 1_000_000;
            max = Math.max(max, d); lat.add(d); if (d > 100) over++;
            Thread.sleep(50);
        }
        java.util.Collections.sort(lat); System.out.println("perf: EDT latency max=" + max + "ms p50=" + lat.get(lat.size() / 2) + "ms p95=" + lat.get(lat.size() * 95 / 100) + "ms over100=" + over + "/" + lat.size());
        t0 = System.nanoTime();
        SwingUtilities.invokeAndWait(() -> f.queuePanel().table().selectAll());
        Thread.sleep(300);
        System.out.println("perf: selectAll+detail = " + (System.nanoTime() - t0) / 1_000_000 + "ms");
        on(() -> f.queuePanel().setFilter(kr.tableextract.ui.QueuePanel.Filter.DONE));
        Thread.sleep(200);
        shot(f.getRootPane(), "perf-5000");
    }

    /** 실제 HWP 로 끝까지 돌려 본다(-Dshots.data=<hwp 폴더>). */
    private static void real(File data) throws Exception {
        Settings s = new Settings();
        File o = new File(out, "real-out");
        s.outputDir = o.getAbsolutePath();
        s.threads = 2;
        s.notifyDone = true;
        on(() -> { JFrame.setDefaultLookAndFeelDecorated(true); Theme.apply(s); });
        MainFrame[] fh = new MainFrame[1];
        on(() -> { fh[0] = new MainFrame(s); fh[0].setSize(1280, 800); fh[0].setLocation(20, 20); fh[0].setVisible(true); });
        MainFrame f = fh[0];
        on(() -> f.addPaths(List.of(data)));
        Thread.sleep(1500);
        shot(f.getRootPane(), "real-1-added");
        on(f::startAll);
        Thread.sleep(700);
        shot(f.getRootPane(), "real-2-running");
        for (int i = 0; i < 120; i++) {
            Thread.sleep(500);
            boolean[] fin = {false};
            on(() -> { int n = 0; for (ConvertJob j : f.queuePanel().model().jobs()) if (j.isFinished()) n++; fin[0] = n == f.queuePanel().model().getRowCount(); });
            if (fin[0]) break;
        }
        Thread.sleep(800);
        on(() -> f.queuePanel().table().setRowSelectionInterval(0, 0));
        Thread.sleep(400);
        shot(f.getRootPane(), "real-3-done");
        on(() -> f.queuePanel().table().setRowSelectionInterval(0, f.queuePanel().table().getRowCount() - 1));
        Thread.sleep(300);
        shot(f.getRootPane(), "real-4-done-multi");
    }

    // 모달 다이얼로그는 setVisible 이 블록하므로 별도 스레드에서 띄우고 EDT 로 그린다.
    private static void on(Runnable r) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) { r.run(); return; }
        // setVisible(true) 가 모달이면 invokeAndWait 가 영원히 반환되지 않으므로 invokeLater + 대기
        SwingUtilities.invokeLater(r);
        Thread.sleep(150);
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static void shot(JComponent c, String name) throws Exception {
        BufferedImage[] img = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            Dimension d = c.getSize();
            img[0] = new BufferedImage(Math.max(1, d.width), Math.max(1, d.height), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img[0].createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            c.printAll(g);
            g.dispose();
        });
        ImageIO.write(img[0], "png", new File(out, name + ".png"));
        System.out.println("saved " + name + ".png " + img[0].getWidth() + "x" + img[0].getHeight());
    }

    private static ConvertJob job(String dir, String name, JobStatus st, int sheets, int pics, long ms, long bytes, String msg, String... warns) {
        ConvertJob j = new ConvertJob(new File(dir, name));
        j.status = st; j.tableCount = sheets; j.pictureCount = pics; j.elapsedMs = ms; j.outputBytes = bytes; j.message = msg;
        if (st == JobStatus.DONE) j.output = new File("D:\\변환결과", name.replace(".hwp", ".xlsx"));
        for (String w : warns) j.warnings.add(w);
        j.finishedAt = System.currentTimeMillis();
        return j;
    }

    private static List<ConvertJob> fakeJobs() {
        String d1 = "D:\\문서\\안전보건\\2026년 정기교육";
        String d2 = "D:\\문서\\안전보건\\양식";
        List<ConvertJob> l = new ArrayList<>();
        l.add(job(d1, "T-0711-00-01 채용 시 안전보건교육 (근로자).hwp", JobStatus.DONE, 3, 1, 1840, 48_200, "표 3개 → T-0711-00-01 채용 시 안전보건교육 (근로자).xlsx"));
        l.add(job(d1, "T-0711-00-02 정기 안전보건교육 (관리감독자).hwp", JobStatus.DONE, 2, 2, 2310, 61_900, "표 2개",
                "글상자 2개는 변환하지 못했습니다", "그림 1개(EMF 형식)를 건너뛰었습니다"));
        l.add(job(d1, "T-0822-03-04 작업 전 안전점검표.hwp", JobStatus.DONE, 5, 0, 920, 33_100, "표 5개"));
        l.add(job(d2, "깨진 파일 샘플.hwp", JobStatus.FAILED, 0, 0, 120, 0, "HWP 5.x 문서가 아니거나 손상된 파일입니다 (IOException: Not a HWP file)"));
        l.get(3).detail = "java.io.IOException: Not a HWP file\n\tat kr.dogfoot.hwplib.reader.HWPReader.fromFile(HWPReader.java:42)\n\tat kr.tableextract.hwp.HwpTableExtractor.extract(HwpTableExtractor.java:58)\n\tat kr.tableextract.service.ConvertService.run(ConvertService.java:131)";
        l.add(job(d2, "회의록 (표 없음).hwp", JobStatus.NO_TABLE, 0, 0, 310, 0, "문서에 표가 없습니다"));
        l.add(job(d2, "T-0901-01-01 보호구 지급대장.hwp", JobStatus.DONE, 1, 0, 700, 21_000, "표 1개"));
        l.add(job(d2, "T-0901-01-02 보호구 점검표.hwp", JobStatus.DONE, 4, 3, 3050, 120_400, "표 4개"));
        l.add(job(d1, "T-1101-02-01 위험성평가 실시규정.hwp", JobStatus.WAITING, 0, 0, 0, 0, ""));
        l.add(job(d1, "T-1101-02-02 위험성평가 보고서.hwp", JobStatus.WAITING, 0, 0, 0, 0, ""));
        l.add(job(d1, "T-1101-02-03 유해위험요인 목록.hwp", JobStatus.WAITING, 0, 0, 0, 0, ""));
        l.add(job(d2, "취소된 문서.hwp", JobStatus.CANCELED, 0, 0, 0, 0, "취소됨"));
        l.add(job(d2, "이미 변환됨.hwp", JobStatus.SKIPPED, 0, 0, 0, 0, "이미 결과 파일이 있어 건너뜀"));
        l.add(job("D:\\문서\\아주 긴 폴더 이름이 이어지는 경로 예시\\하위 폴더 가\\하위 폴더 나", "안전보건관리규정 별지 제12호 서식 (매우 긴 파일 이름 예시 — 말줄임 확인).hwp", JobStatus.DONE, 6, 2, 4210, 210_000, "표 6개"));
        l.add(job(d1, "T-1201-04-01 비상조치계획.hwp", JobStatus.WAITING, 0, 0, 0, 0, ""));
        return l;
    }

    private static void fakeHistory() {
        History.clear();
        long now = System.currentTimeMillis();
        String[][] rows = {{"T-0711-00-01 채용 시 안전보건교육.hwp", "DONE"}, {"T-0822-03-04 작업 전 안전점검표.hwp", "DONE"}, {"깨진 파일.hwp", "FAILED"},
                {"회의록.hwp", "NO_TABLE"}, {"T-0901-01-02 보호구 점검표.hwp", "DONE"}, {"안전보건관리규정 별지.hwp", "DONE"}};
        int i = 0;
        for (String[] r : rows) {
            ConvertJob j = new ConvertJob(new File("D:\\문서\\안전보건", r[0]));
            j.status = JobStatus.valueOf(r[1]);
            j.finishedAt = now - (long) (rows.length - i) * 3_600_000L * 7;
            j.tableCount = j.status == JobStatus.DONE ? 2 + i : 0;
            j.pictureCount = j.status == JobStatus.DONE ? i % 3 : 0;
            j.elapsedMs = 600 + i * 411;
            j.outputBytes = j.status == JobStatus.DONE ? 30_000L + i * 17_000 : 0;
            j.message = j.status == JobStatus.FAILED ? "HWP 5.x 문서가 아니거나 손상된 파일입니다" : j.status == JobStatus.NO_TABLE ? "문서에 표가 없습니다" : "";
            if (j.status == JobStatus.DONE) j.output = new File("D:\\변환결과", r[0].replace(".hwp", ".xlsx"));
            History.append(j);
            i++;
        }
    }

    private static void fakeLog() {
        AppLog.clearMemory();
        AppLog.info("앱 시작");
        AppLog.info("큐에 14개 추가 (중복 0, HWPX 2)");
        AppLog.info("변환 시작: 14개, 동시 2개, 프리셋 원본 서식 그대로");
        AppLog.info("완료: T-0711-00-01 채용 시 안전보건교육 (근로자).hwp → T-0711-00-01 채용 시 안전보건교육 (근로자).xlsx (1840ms)");
        AppLog.warn("T-0711-00-02 정기 안전보건교육 (관리감독자).hwp: 글상자 2개는 변환하지 못했습니다");
        AppLog.error("실패: 깨진 파일 샘플.hwp — HWP 5.x 문서가 아니거나 손상된 파일입니다", new java.io.IOException("Not a HWP file"));
        AppLog.info("변환 종료: 완료 9 · 표 없음 1 · 실패 1  (12.4초)");
    }
}
