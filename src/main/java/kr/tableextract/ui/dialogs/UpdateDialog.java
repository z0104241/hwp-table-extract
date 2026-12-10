package kr.tableextract.ui.dialogs;

import kr.tableextract.config.Settings;
import kr.tableextract.service.AppInfo;
import kr.tableextract.service.AppLog;
import kr.tableextract.service.UpdateService;
import kr.tableextract.service.UpdateService.Release;
import kr.tableextract.ui.components.RLabel;
import kr.tableextract.ui.components.Ui;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.net.URI;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** 새 버전 안내: 변경 내용 보기 → 지금 업데이트 / 나중에 / 이 버전 건너뛰기. */
public class UpdateDialog extends JDialog {
    private final Settings settings;
    private final Release rel;
    private final BooleanSupplier busy;
    private final Runnable exitApp;
    private final boolean auto;
    private final AtomicBoolean cancel = new AtomicBoolean();
    private final JButton update, later, skip;
    private final JProgressBar bar = new JProgressBar();
    private final RLabel status = Ui.muted(" ");

    public UpdateDialog(Frame owner, Settings settings, Release rel, BooleanSupplier busy, Runnable exitApp) {
        super(owner, "새 버전", true);
        this.settings = settings; this.rel = rel; this.busy = busy; this.exitApp = exitApp;
        this.auto = rel.autoApplicable() && UpdateService.canApply();
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { close(); }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(Ui.pad(22, 26, 16, 26));

        JPanel head = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(4)));
        head.add(new RLabel("새 버전이 있습니다", 6, true, Theme::text));
        head.add(Ui.muted("현재 " + AppInfo.VERSION + "  →  최신 " + rel.version()
                + (rel.zipSize() > 0 ? "  ·  " + mb(rel.zipSize()) : "")));
        root.add(head, BorderLayout.NORTH);

        JTextArea notes = new JTextArea(rel.notes().isEmpty() ? "(변경 내용이 적혀 있지 않습니다)" : rel.notes());
        notes.setEditable(false);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        notes.setCaretPosition(0);
        notes.setBorder(Ui.pad(10));
        JScrollPane sp = new JScrollPane(notes);
        sp.setPreferredSize(new Dimension(Ui.px(520), Ui.px(200)));
        JPanel mid = Ui.transparent(new BorderLayout(0, Ui.px(6)));
        mid.setBorder(Ui.pad(14, 0, 0, 0));
        mid.add(Ui.heading("변경 내용"), BorderLayout.NORTH);
        mid.add(sp, BorderLayout.CENTER);
        JPanel south = Ui.transparent(new BorderLayout(0, Ui.px(4)));
        bar.setVisible(false);
        south.add(bar, BorderLayout.NORTH);
        south.add(auto ? status : Ui.faint(rel.autoApplicable()
                ? "이 폴더에는 쓸 수 없어 자동 설치가 안 됩니다. 다운로드 페이지에서 받아 직접 덮어써 주세요."
                : "이 릴리스는 자동 설치 정보가 없어 다운로드 페이지로 안내합니다."), BorderLayout.CENTER);
        mid.add(south, BorderLayout.SOUTH);
        root.add(mid, BorderLayout.CENTER);

        skip = Ui.secondary("이 버전 건너뛰기", null);
        later = Ui.secondary("나중에", null);
        update = Ui.primary(auto ? "지금 업데이트" : "다운로드 페이지 열기", null);
        skip.addActionListener(e -> { settings.skipVersion = rel.version(); settings.save(); dispose(); });
        later.addActionListener(e -> close());
        update.addActionListener(e -> go());
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.setBorder(Ui.pad(14, 0, 0, 0));
        foot.add(skip, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), 0));
        right.add(later); right.add(update);
        foot.add(right, BorderLayout.EAST);
        root.add(foot, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(update);
        setContentPane(root);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void close() { cancel.set(true); dispose(); }

    private void go() {
        if (!auto) { openPage(); dispose(); return; }
        if (busy.getAsBoolean()) {
            JOptionPane.showMessageDialog(this, "변환이 진행 중입니다. 끝난 뒤에 다시 시도해 주세요.", "업데이트", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        update.setEnabled(false); skip.setEnabled(false);
        later.setText("취소");
        bar.setVisible(true);
        bar.setIndeterminate(rel.zipSize() <= 0);
        bar.setMaximum(100);
        status.setText("내려받는 중…");
        pack();
        SwingWorker<Path, Long> w = new SwingWorker<>() {
            @Override protected Path doInBackground() throws Exception {
                return UpdateService.download(rel, this::publish, cancel::get);
            }
            @Override protected void process(java.util.List<Long> chunks) {
                long b = chunks.get(chunks.size() - 1);
                if (rel.zipSize() > 0) bar.setValue((int) Math.min(100, b * 100 / rel.zipSize()));
                status.setText("내려받는 중… " + mb(b) + (rel.zipSize() > 0 ? " / " + mb(rel.zipSize()) : ""));
            }
            @Override protected void done() {
                try {
                    Path zip = get();
                    if (zip == null || cancel.get()) return;
                    status.setText("설치하려고 프로그램을 다시 시작합니다…");
                    bar.setIndeterminate(true);
                    UpdateService.apply(zip, true);
                    dispose();
                    exitApp.run();
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    AppLog.error("업데이트 실패", c);
                    bar.setVisible(false);
                    status.setText("실패: " + c.getMessage());
                    update.setEnabled(true); skip.setEnabled(true);
                    later.setText("닫기");
                    update.setText("다시 시도");
                    pack();
                }
            }
        };
        w.execute();
    }

    private void openPage() {
        try { Desktop.getDesktop().browse(URI.create(rel.pageUrl())); } catch (Exception e) { AppLog.error("릴리스 페이지를 열지 못했습니다", e); }
    }

    private static String mb(long b) { return String.format("%.1f MB", b / 1048576.0); }
}
