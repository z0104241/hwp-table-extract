package kr.tableextract;

import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.service.AppLog;
import kr.tableextract.service.ConvertService;
import kr.tableextract.ui.MainFrame;
import kr.tableextract.ui.dialogs.OnboardingDialog;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--cli")) { cli(args); return; }
        if (args.length > 0 && args[0].equals("--update-check")) { updateCli(false); return; }
        if (args.length > 0 && args[0].equals("--update-apply")) { updateCli(true); return; }
        if (args.length > 1 && args[0].equals("--gen-icons")) { kr.tableextract.ui.theme.AppIcon.generate(new File(args[1])); return; }
        if (args.length > 1 && args[0].equals("--screenshot")) { kr.tableextract.ui.dev.UiShots.run(new File(args[1])); return; }
        System.setProperty("file.encoding", "UTF-8");
        // 인자로 받은 .hwp / 폴더 경로는 큐에 추가
        List<File> initial = new ArrayList<>();
        for (String a : args) if (!a.startsWith("--")) initial.add(new File(a));
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> AppLog.error("처리되지 않은 오류 (" + t.getName() + ")", e));
        SwingUtilities.invokeLater(() -> {
            try {
                Settings s = Settings.load();
                AppLog.cleanOld();
                AppLog.info("앱 시작");
                JFrame.setDefaultLookAndFeelDecorated(true);
                JDialog.setDefaultLookAndFeelDecorated(true);
                Theme.apply(s);
                MainFrame f = new MainFrame(s);
                f.setVisible(true);
                if (!initial.isEmpty()) f.addPaths(initial);
                f.checkForUpdatesOnStart();
                if (!s.onboardingDone) {
                    s.onboardingDone = true;
                    s.save();
                    new OnboardingDialog(f, s).setVisible(true);
                }
            } catch (Throwable e) {
                AppLog.error("시작 실패", e);
                JOptionPane.showMessageDialog(null, "프로그램을 시작하지 못했습니다.\n" + e, "오류", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /** --update-check: 최신 릴리스 조회. --update-apply: 새 버전이면 내려받아 적용(재실행 없음, 종료 후 스크립트가 교체). 검증용. */
    private static void updateCli(boolean apply) throws Exception {
        var out = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8");
        var r = kr.tableextract.service.UpdateService.fetchLatest();
        out.println("current=" + kr.tableextract.service.AppInfo.VERSION + " latest=" + (r == null ? "(none)" : r.version())
                + " newer=" + (r != null && kr.tableextract.service.UpdateService.isNewer(r.version(), kr.tableextract.service.AppInfo.VERSION))
                + " auto=" + (r != null && r.autoApplicable()) + " canApply=" + kr.tableextract.service.UpdateService.canApply());
        if (!apply || r == null || !r.autoApplicable() || !kr.tableextract.service.UpdateService.isNewer(r.version(), kr.tableextract.service.AppInfo.VERSION)) return;
        java.nio.file.Path zip = kr.tableextract.service.UpdateService.download(r, b -> { }, () -> false);
        out.println("downloaded " + zip);
        kr.tableextract.service.UpdateService.apply(zip, false);
        out.println("apply started; exiting");
        System.exit(0);
    }

    /** --cli <출력폴더> <hwp...>  (테스트/검증용) */
    private static void cli(String[] args) throws Exception {
        Settings s = new Settings();
        s.outputSameAsSource = false;
        s.outputDir = args[1];
        s.conflict = Settings.Conflict.OVERWRITE;
        var out = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8");
        ConvertService svc = new ConvertService(s, j -> { });
        for (int i = 2; i < args.length; i++) {
            ConvertJob j = new ConvertJob(new File(args[i]));
            svc.run(j);
            out.println(j.status.label + " | tables=" + j.tableCount + " | " + j.source.getName() + " | " + j.message);
        }
    }

}