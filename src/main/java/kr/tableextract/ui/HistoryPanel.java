package kr.tableextract.ui;

import com.formdev.flatlaf.FlatClientProperties;
import kr.tableextract.model.JobStatus;
import kr.tableextract.service.AppLog;
import kr.tableextract.service.History;
import kr.tableextract.service.Reports;
import kr.tableextract.ui.components.Card;
import kr.tableextract.ui.components.Chip;
import kr.tableextract.ui.components.RLabel;
import kr.tableextract.ui.components.Ui;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** 변환 이력 탭(영속 저장된 이력). */
public class HistoryPanel extends Card {
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final String[] COLS = {"시각", "파일", "상태", "시트", "그림", "소요 시간", "결과 크기", "결과 / 메시지"};

    private List<History.Entry> all = new ArrayList<>();
    private List<History.Entry> shown = new ArrayList<>();
    private final AbstractTableModel model = new AbstractTableModel() {
        @Override public int getRowCount() { return shown.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }
        @Override public Object getValueAt(int r, int c) { return shown.get(r); }
        @Override public Class<?> getColumnClass(int c) { return History.Entry.class; }
    };
    private final JTable table = new JTable(model);
    private final JComboBox<String> statusBox = new JComboBox<>(new String[]{"모든 상태", "완료", "표 없음", "실패"});
    private final JTextField search = new JTextField();
    private final RLabel count = Ui.muted("");
    private final Component parentForDialogs;
    private final JobActionsLite actions;

    /** 이력 항목 열기 동작(MainFrame 이 구현). */
    public interface JobActionsLite {
        void toast(String msg, boolean error);
    }

    public HistoryPanel(Component parent, JobActionsLite actions) {
        super(new BorderLayout());
        this.parentForDialogs = parent;
        this.actions = actions;
        JPanel header = Ui.transparent(new BorderLayout(Ui.px(12), 0));
        header.setBorder(Ui.pad(12, 16, 12, 12));
        JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(10), 0));
        left.add(Ui.heading("변환 이력"));
        left.add(count);
        header.add(left, BorderLayout.WEST);

        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), 0));
        statusBox.addActionListener(e -> applyFilter());
        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "파일명 검색");
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Icons.of("search", 16, Icons.FAINT));
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        search.setPreferredSize(new Dimension(Ui.px(200), Ui.px(32)));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
        });
        JButton csv = Ui.secondary("CSV 내보내기", Icons.of("download", 16, Icons.TEXT));
        csv.addActionListener(e -> exportCsv());
        JButton refresh = Ui.iconButton(Icons.of("retry", 16), "새로 고침");
        refresh.addActionListener(e -> reload());
        JButton clear = Ui.iconButton(Icons.of("trash", 16), "이력 모두 삭제");
        clear.addActionListener(e -> clearAll());
        right.add(statusBox); right.add(search); right.add(csv); right.add(refresh); right.add(clear);
        header.add(right, BorderLayout.EAST);

        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setRowHeight(Ui.px(38));
        table.setAutoCreateRowSorter(true);
        int[] w = {150, 300, 100, 56, 56, 90, 90, 280};
        for (int i = 0; i < COLS.length; i++) {
            TableColumn tc = table.getColumnModel().getColumn(i);
            tc.setPreferredWidth(w[i]);
            tc.setCellRenderer(new Cell(i));
        }
        TableRowSorter<TableModel> sorter = (TableRowSorter<TableModel>) table.getRowSorter();
        sorter.setComparator(0, java.util.Comparator.comparingLong((History.Entry e) -> e.time));
        for (int i = 0; i < COLS.length; i++) {
            final int c = i;
            if (i == 0) continue;
            sorter.setComparator(i, (History.Entry a, History.Entry b) -> switch (c) {
                case 1 -> a.file.compareToIgnoreCase(b.file);
                case 2 -> a.status.compareTo(b.status);
                case 3 -> Integer.compare(a.sheets, b.sheets);
                case 4 -> Integer.compare(a.pictures, b.pictures);
                case 5 -> Long.compare(a.elapsedMs, b.elapsedMs);
                case 6 -> Long.compare(a.bytes, b.bytes);
                default -> a.message.compareToIgnoreCase(b.message);
            });
        }
        table.getTableHeader().setPreferredSize(new Dimension(10, Ui.px(34)));
        final TableCellRenderer baseHdr = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((tb, v, s, fo, r, c) -> {
            JLabel l = (JLabel) baseHdr.getTableCellRendererComponent(tb, v, s, fo, r, c);
            int mc = tb.convertColumnIndexToModel(c);
            boolean lft = mc == 0 || mc == 1 || mc == 2 || mc == 7;
            l.setFont(Theme.font(-1, Font.BOLD));
            l.setForeground(Theme.muted());
            l.setHorizontalAlignment(lft ? SwingConstants.LEFT : SwingConstants.CENTER);
            l.setBorder(BorderFactory.createEmptyBorder(0, lft ? Ui.px(10) : Ui.px(4), 0, Ui.px(4)));
            return l;
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) openSelected(false); }
            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
        });
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.divider()));
        Theme.addListener(() -> sp.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.divider())));
        add(header, BorderLayout.NORTH);
        add(sp, BorderLayout.CENTER);
        reload();
    }

    public void reload() { setEntries(History.load()); }

    public void setEntries(List<History.Entry> list) {
        all = new ArrayList<>(list);
        Collections.reverse(all);
        applyFilter();
    }

    private void applyFilter() {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        int s = statusBox.getSelectedIndex();
        String want = s == 1 ? "DONE" : s == 2 ? "NO_TABLE" : s == 3 ? "FAILED" : null;
        shown = new ArrayList<>();
        for (History.Entry e : all) {
            if (want != null && !want.equals(e.status)) continue;
            if (!q.isEmpty() && !e.file.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown.add(e);
        }
        model.fireTableDataChanged();
        count.setText(all.isEmpty() ? "기록 없음" : (shown.size() == all.size() ? all.size() + "건" : shown.size() + " / " + all.size() + "건"));
    }

    private History.Entry selected() {
        int r = table.getSelectedRow();
        return r < 0 ? null : shown.get(table.convertRowIndexToModel(r));
    }

    private void openSelected(boolean reveal) {
        History.Entry e = selected();
        if (e == null || e.output.isBlank()) return;
        File f = new File(e.output);
        try {
            if (reveal) Platform.reveal(f); else Platform.open(f);
        } catch (Exception ex) {
            actions.toast("열 수 없습니다: " + ex.getMessage(), true);
        }
    }

    private void popup(MouseEvent ev) {
        if (!ev.isPopupTrigger()) return;
        int r = table.rowAtPoint(ev.getPoint());
        if (r < 0) return;
        table.setRowSelectionInterval(r, r);
        History.Entry e = selected();
        JPopupMenu m = new JPopupMenu();
        boolean has = e != null && !e.output.isBlank() && new File(e.output).exists();
        JMenuItem a = new JMenuItem("결과 파일 열기"), b = new JMenuItem("폴더에서 보기"), c = new JMenuItem("원본 경로 복사");
        a.setEnabled(has); b.setEnabled(has);
        a.addActionListener(x -> openSelected(false));
        b.addActionListener(x -> openSelected(true));
        c.addActionListener(x -> { if (e != null) Platform.copy(e.file); });
        m.add(a); m.add(b); m.addSeparator(); m.add(c);
        m.show(table, ev.getX(), ev.getY());
    }

    private void exportCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("변환이력.csv"));
        if (fc.showSaveDialog(parentForDialogs) != JFileChooser.APPROVE_OPTION) return;
        try {
            Reports.exportHistoryCsv(shown, fc.getSelectedFile().toPath());
            actions.toast("이력을 내보냈습니다: " + fc.getSelectedFile().getName(), false);
        } catch (Exception ex) {
            AppLog.error("이력 내보내기 실패", ex);
            actions.toast("내보내지 못했습니다: " + ex.getMessage(), true);
        }
    }

    private void clearAll() {
        if (all.isEmpty()) return;
        int r = JOptionPane.showConfirmDialog(parentForDialogs, "변환 이력을 모두 삭제할까요?\n(결과 xlsx 파일은 삭제되지 않습니다)", "이력 삭제",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r == JOptionPane.OK_OPTION) { History.clear(); reload(); }
    }

    private static final class Cell extends JComponent implements TableCellRenderer {
        private final int col;
        private History.Entry e;
        private boolean sel;

        Cell(int col) { this.col = col; setOpaque(false); }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int row, int c) {
            e = (History.Entry) v; sel = s;
            return this;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setColor(Theme.card()); g.fillRect(0, 0, w, h);
            if (sel) { g.setColor(Theme.accentSelect()); g.fillRect(0, 0, w, h); }
            if (e == null) { g.dispose(); return; }
            Font f = Theme.font(0, Font.PLAIN);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            int base = (h + fm.getAscent() - fm.getDescent()) / 2;
            String s;
            Color c = Theme.text();
            boolean center = false;
            switch (col) {
                case 0 -> { s = DT.format(Instant.ofEpochMilli(e.time)); c = Theme.muted(); }
                case 1 -> { s = new File(e.file).getName(); }
                case 2 -> {
                    JobStatus st;
                    try { st = JobStatus.valueOf(e.status); } catch (Exception ex) { st = JobStatus.WAITING; }
                    Chip.paint(g, st, st.label, Ui.px(4), h / 2, Theme.font(-1, Font.BOLD));
                    g.dispose();
                    return;
                }
                case 3 -> { s = e.status.equals("DONE") ? String.valueOf(e.sheets) : "–"; center = true; }
                case 4 -> { s = e.status.equals("DONE") ? String.valueOf(e.pictures) : "–"; center = true; }
                case 5 -> { s = e.elapsedMs > 0 ? Reports.fmtTime(e.elapsedMs) : "–"; c = Theme.muted(); center = true; }
                case 6 -> { s = e.bytes > 0 ? Reports.fmtSize(e.bytes) : "–"; c = Theme.muted(); center = true; }
                default -> {
                    s = e.status.equals("DONE") && !e.output.isBlank() ? new File(e.output).getName() : e.message;
                    c = e.status.equals("FAILED") ? Theme.danger() : Theme.muted();
                }
            }
            g.setColor(c);
            int pad = Ui.px(10);
            int maxW = w - pad * 2;
            if (fm.stringWidth(s) > maxW) {
                while (s.length() > 1 && fm.stringWidth(s + "…") > maxW) s = s.substring(0, s.length() - 1);
                s += "…";
            }
            g.drawString(s, center ? (w - fm.stringWidth(s)) / 2 : pad, base);
            g.dispose();
        }
    }
}