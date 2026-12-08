package kr.tableextract.ui;

import kr.tableextract.ui.theme.AppIcon;

import java.awt.*;

/** 시스템 트레이 알림(가능한 환경에서만). 창이 가려져 있을 때 완료를 알리는 용도. */
public final class Notifier {
    private Notifier() { }

    public static void show(String title, String message) {
        try {
            if (!SystemTray.isSupported()) return;
            SystemTray tray = SystemTray.getSystemTray();
            Dimension d = tray.getTrayIconSize();
            TrayIcon icon = new TrayIcon(AppIcon.render(Math.max(16, d.width)), "HWP 표 → Excel 변환기");
            icon.setImageAutoSize(true);
            tray.add(icon);
            icon.displayMessage(title, message, TrayIcon.MessageType.INFO);
            javax.swing.Timer t = new javax.swing.Timer(9000, e -> tray.remove(icon));
            t.setRepeats(false);
            t.start();
        } catch (Exception ignored) { }
    }
}