package kr.tableextract.ui;

import kr.tableextract.service.AppLog;
import kr.tableextract.ui.components.Card;
import kr.tableextract.ui.components.RLabel;
import kr.tableextract.ui.components.Ui;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;

/** 로그 뷰어 탭. 복사/저장/지우기/로그 폴더 열기. */
public class LogPanel extends Card {
    private final JTextArea area = new JTextArea();
    private final JCheckBox errorsOnly = new JCheckBox("경고·오류만");
    private final Consumer<String> listener;
    private final Component parent;
    private final RLabel count = Ui.muted("");

    public LogPanel(Component parent, HistoryPanel.JobActionsLite toast) {
        super(new BorderLayout());
        this.parent = parent;
        JPanel header = Ui.transparent(new BorderLayout(Ui.px(12), 0));
        header.setBorder(Ui.pad(12, 16, 12, 12));
        JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(10), 0));
        left.add(Ui.heading("로그"));
        left.add(count);
        header.add(left, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), 0));
        errorsOnly.setOpaque(false);
        errorsOnly.addActionListener(e -> reload());
        JButton copy = Ui.secondary("복사", Icons.of("copy", 16, Icons.TEXT));
        copy.addActionListener(e -> { Platform.copy(area.getText()); toast.toast("로그를 복사했습니다", false); });
        JButton save = Ui.secondary("저장…", Icons.of("save", 16, Icons.TEXT));
        save.addActionListener(e -> save(toast));
        JButton clear = Ui.secondary("지우기", Icons.of("trash", 16, Icons.TEXT));
        clear.addActionListener(e -> { AppLog.clearMemory(); reload(); });
        JButton folder = Ui.secondary("로그 폴더", Icons.of("folder-open", 16, Icons.TEXT));
        folder.addActionListener(e -> {
            try { Platform.openFolder(AppLog.dir().toFile()); } catch (Exception ex) { toast.toast(ex.getMessage(), true); }
        });
        right.add(errorsOnly); right.add(copy); right.add(save); right.add(clear); right.add(folder);
        header.add(right, BorderLayout.EAST);

        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, Math.round(UIManager.getFont("Label.font").getSize2D() - 1)));
        area.setBorder(Ui.pad(8, 14, 8, 14));
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.divider()));
        Theme.addListener(() -> sp.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.divider())));
        add(header, BorderLayout.NORTH);
        add(sp, BorderLayout.CENTER);
        listener = line -> SwingUtilities.invokeLater(() -> append(line));
        AppLog.addListener(listener);
        reload();
    }

    private boolean accept(String line) {
        return !errorsOnly.isSelected() || line.contains(" WARN ") || line.contains(" ERROR");
    }

    private void append(String line) {
        if (!accept(line)) return;
        area.append(line + "\n");
        if (area.getLineCount() > 3000) {
            try { area.replaceRange("", 0, area.getLineStartOffset(500)); } catch (Exception ignored) { }
        }
        area.setCaretPosition(area.getDocument().getLength());
        count.setText(area.getLineCount() - 1 + "줄");
    }

    public void reload() {
        area.setText("");
        List<String> s = AppLog.snapshot();
        StringBuilder sb = new StringBuilder();
        for (String l : s) if (accept(l)) sb.append(l).append('\n');
        area.setText(sb.toString());
        area.setCaretPosition(area.getDocument().getLength());
        count.setText(Math.max(0, area.getLineCount() - 1) + "줄");
    }

    private void save(HistoryPanel.JobActionsLite toast) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("table_extract-log.txt"));
        if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        try {
            Files.writeString(fc.getSelectedFile().toPath(), area.getText(), StandardCharsets.UTF_8);
            toast.toast("로그를 저장했습니다: " + fc.getSelectedFile().getName(), false);
        } catch (Exception ex) { toast.toast("저장하지 못했습니다: " + ex.getMessage(), true); }
    }
}