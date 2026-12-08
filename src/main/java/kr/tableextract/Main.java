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