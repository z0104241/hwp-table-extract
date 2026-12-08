package kr.tableextract;

import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.service.ConvertService;
import kr.tableextract.ui.MainFrame;

import javax.swing.*;
import java.io.File;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--cli")) { cli(args); return; }
        System.setProperty("file.encoding", "UTF-8");
        SwingUtilities.invokeLater(() -> {
            try { com.formdev.flatlaf.FlatLightLaf.setup(); } catch (Throwable ignored) { }
            UIManager.put("defaultFont", new java.awt.Font("맑은 고딕", java.awt.Font.PLAIN, 13));
            new MainFrame(Settings.load()).setVisible(true);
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
