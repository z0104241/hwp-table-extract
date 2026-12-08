package kr.tableextract.ui;

import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.service.ConvertService;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class MainFrame extends JFrame {
    private final Settings settings;
    private final List<ConvertJob> jobs = new ArrayList<>();
    private final JobTableModel model = new JobTableModel();
    private final JTable table = new JTable(model);
    private final JProgressBar progress = new JProgressBar();
    private final JLabel summary = new JLabel(" ");
    private final JButton startBtn = new JButton("변환 시작");
    private ConvertService service;
    private boolean running;

    public MainFrame(Settings settings) {
        super("HWP 표 → Excel 변환기");
        this.settings = settings;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 560);
        setLocationRelativeTo(null);

        JButton addFiles = new JButton("파일 추가");
        JButton addFolder = new JButton("폴더 추가");
        JButton remove = new JButton("선택 삭제");
        JButton clear = new JButton("전체 삭제");
        JButton cfg = new JButton("설정");
        addFiles.addActionListener(e -> chooseFiles());
        addFolder.addActionListener(e -> chooseFolder());
        remove.addActionListener(e -> removeSelected());
        clear.addActionListener(e -> { if (!running) { jobs.clear(); model.fireTableDataChanged(); updateSummary(); } });
        cfg.addActionListener(e -> new SettingsDialog(this, settings).setVisible(true));
        startBtn.addActionListener(e -> { if (running) cancel(); else start(); });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        top.add(addFiles); top.add(addFolder); top.add(remove); top.add(clear); top.add(cfg);

        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(0).setPreferredWidth(380);
        table.getColumnModel().getColumn(1).setPreferredWidth(80);
        table.getColumnModel().getColumn(2).setPreferredWidth(50);
        table.getColumnModel().getColumn(3).setPreferredWidth(320);
        table.getColumnModel().getColumn(1).setCellRenderer(new StatusRenderer());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openSelected(false);
            }
            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
        });
        table.setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) { return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor); }
            @Override @SuppressWarnings("unchecked") public boolean importData(TransferSupport s) {
                try {
                    addPaths((List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor));
                    return true;
                } catch (Exception ex) { return false; }
            }
        });
        JScrollPane sp = new JScrollPane(table);
        sp.setTransferHandler(table.getTransferHandler());

        progress.setStringPainted(true);
        JPanel bottom = new JPanel(new BorderLayout(8, 4));
        bottom.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));
        bottom.add(summary, BorderLayout.NORTH);
        bottom.add(progress, BorderLayout.CENTER);
        bottom.add(startBtn, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(sp, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        updateSummary();
    }

    private void popup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int r = table.rowAtPoint(e.getPoint());
        if (r >= 0) table.setRowSelectionInterval(r, r);
        JPopupMenu m = new JPopupMenu();
        JMenuItem a = new JMenuItem("결과 파일 열기"), b = new JMenuItem("결과 폴더 열기");
        a.addActionListener(x -> openSelected(false));
        b.addActionListener(x -> openSelected(true));
        m.add(a); m.add(b);
        m.show(table, e.getX(), e.getY());
    }

    private void openSelected(boolean folder) {
        int r = table.getSelectedRow();
        if (r < 0) return;
        ConvertJob j = jobs.get(r);
        if (j.output == null || !j.output.exists()) return;
        try {
            if (folder) Desktop.getDesktop().open(j.output.getParentFile());
            else Desktop.getDesktop().open(j.output);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "열 수 없습니다: " + ex.getMessage());
        }
    }

    private void chooseFiles() {
        JFileChooser fc = new JFileChooser();
        fc.setMultiSelectionEnabled(true);
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("HWP 문서 (*.hwp)", "hwp"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) addPaths(List.of(fc.getSelectedFiles()));
    }

    private void chooseFolder() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) addPaths(List.of(fc.getSelectedFile()));
    }

    private void addPaths(List<File> paths) {
        if (running) return;
        for (File f : paths) {
            if (f.isDirectory()) {
                try (Stream<Path> s = Files.walk(f.toPath())) {
                    s.filter(p -> p.toString().toLowerCase().endsWith(".hwp")).sorted().forEach(p -> addFile(p.toFile()));
                } catch (Exception ignored) { }
            } else if (f.getName().toLowerCase().endsWith(".hwp")) addFile(f);
        }
        model.fireTableDataChanged();
        updateSummary();
    }

    private void addFile(File f) {
        for (ConvertJob j : jobs) if (j.source.equals(f)) return;
        jobs.add(new ConvertJob(f));
    }

    private void removeSelected() {
        if (running) return;
        int[] rows = table.getSelectedRows();
        for (int i = rows.length - 1; i >= 0; i--) jobs.remove(rows[i]);
        model.fireTableDataChanged();
        updateSummary();
    }

    private void start() {
        if (jobs.isEmpty()) { JOptionPane.showMessageDialog(this, "변환할 HWP 파일을 추가하세요."); return; }
        running = true;
        startBtn.setText("취소");
        progress.setMaximum(jobs.size());
        progress.setValue(0);
        List<ConvertJob> snapshot = new ArrayList<>(jobs);
        service = new ConvertService(settings, j -> SwingUtilities.invokeLater(() -> onJob(j)));
        service.start(snapshot, () -> SwingUtilities.invokeLater(() -> {
            running = false;
            startBtn.setText("변환 시작");
            updateSummary();
        }));
    }

    private void cancel() { if (service != null) service.cancel(); }

    private void onJob(ConvertJob j) {
        int i = jobs.indexOf(j);
        if (i >= 0) model.fireTableRowsUpdated(i, i);
        int done = 0;
        for (ConvertJob x : jobs) if (x.status != JobStatus.WAITING && x.status != JobStatus.RUNNING) done++;
        progress.setValue(done);
        progress.setString(done + " / " + jobs.size());
        updateSummary();
    }

    private void updateSummary() {
        int ok = 0, none = 0, fail = 0;
        for (ConvertJob j : jobs) {
            if (j.status == JobStatus.DONE) ok++;
            else if (j.status == JobStatus.NO_TABLE) none++;
            else if (j.status == JobStatus.FAILED) fail++;
        }
        summary.setText("파일 " + jobs.size() + "개 · 완료 " + ok + " · 표 없음 " + none + " · 실패 " + fail
                + "    (HWP 파일/폴더를 이 창에 끌어다 놓을 수 있습니다)");
    }

    private class JobTableModel extends AbstractTableModel {
        private final String[] cols = {"파일", "상태", "표", "결과 / 메시지"};
        @Override public int getRowCount() { return jobs.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Object getValueAt(int r, int c) {
            ConvertJob j = jobs.get(r);
            return switch (c) {
                case 0 -> j.source.getName();
                case 1 -> j.status;
                case 2 -> j.status == JobStatus.WAITING || j.status == JobStatus.RUNNING ? "" : String.valueOf(j.tableCount);
                default -> j.message;
            };
        }
    }

    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            JobStatus s = (JobStatus) v;
            super.getTableCellRendererComponent(t, s.label, sel, foc, r, c);
            setHorizontalAlignment(CENTER);
            if (!sel) setForeground(switch (s) {
                case DONE -> new Color(0x1B7F3B);
                case FAILED -> new Color(0xC62828);
                case RUNNING -> new Color(0x1565C0);
                case NO_TABLE -> new Color(0x9A6700);
                default -> Color.GRAY;
            });
            return this;
        }
    }
}
