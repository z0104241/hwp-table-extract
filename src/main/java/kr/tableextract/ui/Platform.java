package kr.tableextract.ui;

import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;

/** 파일 열기/탐색기 선택/클립보드 같은 OS 연동. */
public final class Platform {
    private Platform() { }

    public static void open(File f) throws IOException {
        if (!f.exists()) throw new IOException("파일을 찾을 수 없습니다: " + f);
        Desktop.getDesktop().open(f);
    }

    /** 탐색기에서 파일을 선택한 상태로 연다. 파일이 없으면 폴더만 연다. */
    public static void reveal(File f) throws IOException {
        if (f.exists() && f.isFile()) {
            new ProcessBuilder("explorer.exe", "/select," + f.getAbsolutePath()).start();
        } else {
            File d = f.isDirectory() ? f : f.getAbsoluteFile().getParentFile();
            if (d == null || !d.exists()) throw new IOException("폴더를 찾을 수 없습니다: " + f);
            Desktop.getDesktop().open(d);
        }
    }

    public static void openFolder(File dir) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("폴더를 만들 수 없습니다: " + dir);
        Desktop.getDesktop().open(dir);
    }

    public static void copy(String s) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s), null);
    }

    public static void beep() {
        try {
            Object o = Toolkit.getDefaultToolkit().getDesktopProperty("win.sound.asterisk");
            if (o instanceof Runnable r) { r.run(); return; }
        } catch (Exception ignored) { }
        Toolkit.getDefaultToolkit().beep();
    }
}