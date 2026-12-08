package kr.tableextract.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.service.Reports;
import kr.tableextract.ui.components.Card;
import kr.tableextract.ui.components.Chip;
import kr.tableextract.ui.components.DropZone;
import kr.tableextract.ui.components.RLabel;
import kr.tableextract.ui.components.Ui;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** 변환 큐 카드: 헤더(제목·검색) + 파일 테이블 / 빈 상태 드롭존. */
public class QueuePanel extends Card {
    public enum Filter { ALL, WAITING, DONE, NO_TABLE, FAILED }

    private final QueueModel model = new QueueModel();
    private final JTable table = new JTable(model) {
        @Override public String getToolTipText(MouseEvent e) { return QueuePanel.this.tooltipAt(e.getPoint()); }
    };
    private final TableRowSorter<QueueModel> sorter = new TableRowSorter<>(model);
    private final CardLayout stackLayout = new CardLayout();
    private final JPanel stack = new JPanel(stackLayout);
    private final DropZone dropZone;
    private final JTextField search = new JTextField();
    private final RLabel countLabel = Ui.muted("");
    private final TableColumn[] allCols = new TableColumn[QueueModel.NAMES.length];
    private final boolean[] visible = new boolean[QueueModel.NAMES.length];
    private final javax.swing.Timer anim;

    private Filter filter = Filter.ALL;
    private String query = "";
    private int hoverRow = -1;
    private Font fMain, fSub, fChip, fPath;
    private Consumer<ConvertJob> onOpen = j -> { };
    private Supplier<JPopupMenu> popupFactory = () -> null;
    private Runnable onSelectionChanged = () -> { };
    private Runnable onFilterChanged = () -> { };

    public QueuePanel(Runnable addFiles, Runnable addFolder) {
        super(new BorderLayout());
        dropZone = new DropZone(addFiles, addFolder);
        setBorder(BorderFactory.createEmptyBorder());
        Arrays.fill(visible, true);

        // ---- 헤더
        JPanel header = Ui.transparent(new BorderLayout(Ui.px(12), 0));
        header.setBorder(Ui.pad(12, 16, 12, 12));
        JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(10), 0));
        left.add(Ui.heading("변환 큐"));
        left.add(countLabel);
        header.add(left, BorderLayout.WEST);
        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "파일명 검색  (Ctrl+F)");
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Icons.of("search", 16, Icons.FAINT));
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        search.setPreferredSize(new Dimension(Ui.px(260), Ui.px(32)));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void ch() { query = search.getText().trim(); applyFilter(); }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { ch(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { ch(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { ch(); }
        });
        search.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clearSearch");
        search.getActionMap().put("clearSearch", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { search.setText(""); table.requestFocusInWindow(); }
        });
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(search);
        header.add(right, BorderLayout.EAST);

        // ---- 테이블
        setupTable();
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.divider()));
        sp.getViewport().setBackground(Theme.card());
        Theme.addListener(() -> { sp.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.divider())); sp.getViewport().setBackground(Theme.card()); });

        JPanel noMatch = Ui.transparent(new GridBagLayout());
        JPanel nm = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(4)));
        RLabel nm1 = Ui.heading("조건에 맞는 항목이 없습니다");
        nm1.setHorizontalAlignment(SwingConstants.CENTER);
        RLabel nm2 = Ui.muted("검색어나 상태 필터를 바꿔 보세요.");
        nm2.setHorizontalAlignment(SwingConstants.CENTER);
        nm.add(nm1); nm.add(nm2);
        noMatch.add(nm);
        JPanel tablePane = new JPanel(new CardLayout());
        tablePane.setOpaque(false);
        tablePane.add(sp, "t");
        tablePane.add(noMatch, "n");
        this.noMatchPane = tablePane;

        stack.setOpaque(false);
        stack.add(dropZone, "empty");
        stack.add(tablePane, "table");
        add(header, BorderLayout.NORTH);
        add(stack, BorderLayout.CENTER);

        refreshFonts();
        Theme.addListener(this::refreshFonts);
        anim = new javax.swing.Timer(80, e -> { if (running > 0 && table.isShowing()) table.repaint(); });
        anim.start();
        model.addTableModelListener(e -> updateStack());
        updateStack();
    }

    private final JPanel noMatchPane;
    private int running;

    // ------------------------------------------------------------ API

    public QueueModel model() { return model; }
    public JTable table() { return table; }
    public JTextField searchField() { return search; }
    public DropZone dropZone() { return dropZone; }
    public void setOnOpen(Consumer<ConvertJob> c) { onOpen = c; }
    public void setPopupFactory(Supplier<JPopupMenu> f) { popupFactory = f; }
    public void setOnSelectionChanged(Runnable r) { onSelectionChanged = r; }
    public void setOnFilterChanged(Runnable r) { onFilterChanged = r; }
    public Filter filter() { return filter; }

    public List<ConvertJob> selectedJobs() {
        List<ConvertJob> l = new ArrayList<>();
        for (int r : table.getSelectedRows()) {
            int m = table.convertRowIndexToModel(r);
            if (m >= 0) l.add(model.get(m));
        }
        return l;
    }

    /** 현재 보이는(필터 적용) 항목, 화면 순서. */
    public List<ConvertJob> visibleJobs() {
        List<ConvertJob> l = new ArrayList<>();
        for (int r = 0; r < table.getRowCount(); r++) l.add(model.get(table.convertRowIndexToModel(r)));
        return l;
    }

    public void selectJobs(Collection<ConvertJob> js) {
        table.clearSelection();
        for (ConvertJob j : js) {
            int m = model.indexOf(j);
            if (m < 0) continue;
            int v = table.convertRowIndexToView(m);
            if (v >= 0) table.addRowSelectionInterval(v, v);
        }
    }

    public void setFilter(Filter f) {
        filter = f;
        applyFilter();
        onFilterChanged.run();
    }

    /** EDT: 모아 둔 변경을 반영. */
    public boolean flush() {
        running = model.count(JobStatus.RUNNING);
        if (model.flush()) { updateCount(); return true; }
        return false;
    }

    public void focusSearch() { search.requestFocusInWindow(); search.selectAll(); }

    private void updateStack() {
        stackLayout.show(stack, model.isEmpty() ? "empty" : "table");
        ((CardLayout) noMatchPane.getLayout()).show(noMatchPane, table.getRowCount() == 0 && !model.isEmpty() ? "n" : "t");
        updateCount();
    }

    private void updateCount() {
        int total = model.getRowCount(), shown = table.getRowCount();
        countLabel.setText(total == 0 ? "" : (shown == total ? total + "개" : shown + " / " + total + "개 표시"));
    }

    private void applyFilter() {
        final String q = query.toLowerCase(Locale.ROOT);
        final Filter f = filter;
        if (f == Filter.ALL && q.isEmpty()) {
            sorter.setRowFilter(null);
            sorter.setSortsOnUpdates(false);
        } else {
            sorter.setSortsOnUpdates(true);
            sorter.setRowFilter(new RowFilter<QueueModel, Integer>() {
                @Override public boolean include(Entry<? extends QueueModel, ? extends Integer> e) {
                    ConvertJob j = e.getModel().get(e.getIdentifier());
                    boolean ok = switch (f) {
                        case ALL -> true;
                        case WAITING -> j.status == JobStatus.WAITING || j.status == JobStatus.RUNNING;
                        case DONE -> j.status == JobStatus.DONE;
                        case NO_TABLE -> j.status == JobStatus.NO_TABLE;
                        case FAILED -> j.status == JobStatus.FAILED;
                    };
                    return ok && (q.isEmpty() || j.source.getAbsolutePath().toLowerCase(Locale.ROOT).contains(q));
                }
            });
        }
        updateStack();
    }

    // ------------------------------------------------------------ 테이블 설정

    private void setupTable() {
        table.setModel(model);
        ToolTipManager.sharedInstance().registerComponent(table);
        table.setRowSorter(sorter);
        sorter.setSortsOnUpdates(false);
        sorter.setMaxSortKeys(1);
        sorter.setComparator(QueueModel.C_FILE, Comparator.comparing((ConvertJob j) -> j.source.getName(), String.CASE_INSENSITIVE_ORDER));
        sorter.setComparator(QueueModel.C_STATUS, Comparator.comparingInt((ConvertJob j) -> j.status.ordinal()));
        sorter.setComparator(QueueModel.C_SHEETS, Comparator.comparingInt((ConvertJob j) -> j.tableCount));
        sorter.setComparator(QueueModel.C_PICS, Comparator.comparingInt((ConvertJob j) -> j.pictureCount));
        sorter.setComparator(QueueModel.C_TIME, Comparator.comparingLong((ConvertJob j) -> j.elapsedMs));
        sorter.setComparator(QueueModel.C_SIZE, Comparator.comparingLong((ConvertJob j) -> j.outputBytes));
        sorter.setComparator(QueueModel.C_NOTE, Comparator.comparingInt((ConvertJob j) -> j.warnings.size())
                .thenComparing(j -> j.message == null ? "" : j.message));
        table.setAutoCreateColumnsFromModel(true);
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.getTableHeader().setReorderingAllowed(true);
        table.setDragEnabled(false);
        int[] widths = {300, 118, 56, 56, 84, 84, 210};
        TableColumnModel cm = table.getColumnModel();
        for (int i = 0; i < allCols.length; i++) {
            TableColumn tc = cm.getColumn(i);
            allCols[i] = tc;
            tc.setPreferredWidth(widths[i]);
            tc.setMinWidth(i == QueueModel.C_FILE ? 160 : 44);
            tc.setCellRenderer(new CellView(i));
        }
        table.getTableHeader().setDefaultRenderer(new HeaderView(table.getTableHeader().getDefaultRenderer()));
        table.getTableHeader().setPreferredSize(new Dimension(10, Ui.px(34)));

        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) onSelectionChanged.run(); });
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { setHover(table.rowAtPoint(e.getPoint())); }
            @Override public void mouseExited(MouseEvent e) { setHover(-1); }
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    int r = table.rowAtPoint(e.getPoint());
                    if (r >= 0) onOpen.accept(model.get(table.convertRowIndexToModel(r)));
                }
            }
            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
        };
        table.addMouseListener(ma);
        table.addMouseMotionListener(ma);
        table.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { if (e.isPopupTrigger()) columnMenu().show(e.getComponent(), e.getX(), e.getY()); }
            @Override public void mouseReleased(MouseEvent e) { if (e.isPopupTrigger()) columnMenu().show(e.getComponent(), e.getX(), e.getY()); }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openJob");
        table.getActionMap().put("openJob", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { List<ConvertJob> s = selectedJobs(); if (!s.isEmpty()) onOpen.accept(s.get(0)); }
        });
    }

    private void setHover(int r) {
        if (r == hoverRow) return;
        int old = hoverRow;
        hoverRow = r;
        repaintRow(old); repaintRow(r);
    }

    private void repaintRow(int r) {
        if (r < 0 || r >= table.getRowCount()) return;
        Rectangle rc = table.getCellRect(r, 0, true);
        table.repaint(0, rc.y, table.getWidth(), rc.height);
    }

    private void popup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int r = table.rowAtPoint(e.getPoint());
        if (r >= 0 && !table.isRowSelected(r)) table.setRowSelectionInterval(r, r);
        if (r < 0) table.clearSelection();
        JPopupMenu m = popupFactory.get();
        if (m != null) m.show(table, e.getX(), e.getY());
    }

    private String tooltipAt(Point p) {
        int r = table.rowAtPoint(p), c = table.columnAtPoint(p);
        if (r < 0 || c < 0) return null;
        ConvertJob j = model.get(table.convertRowIndexToModel(r));
        int mc = table.convertColumnIndexToModel(c);
        if (mc == QueueModel.C_FILE) return "<html>" + esc(j.source.getAbsolutePath()) + "</html>";
        if (mc == QueueModel.C_NOTE) {
            StringBuilder sb = new StringBuilder("<html>");
            if (j.message != null && !j.message.isBlank()) sb.append(esc(j.message));
            for (String w : j.warnings) sb.append("<br>⚠ ").append(esc(w));
            return sb.length() > 6 ? sb.append("</html>").toString() : null;
        }
        return null;
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    // ------------------------------------------------------------ 열 표시/너비

    public JPopupMenu columnMenu() {
        JPopupMenu m = new JPopupMenu();
        JLabel t = new JLabel("  표시할 열");
        t.setFont(Theme.font(-1, Font.BOLD));
        t.setForeground(Theme.muted());
        t.setBorder(Ui.pad(6, 6, 4, 6));
        m.add(t);
        for (int i = 0; i < QueueModel.NAMES.length; i++) {
            final int idx = i;
            JCheckBoxMenuItem it = new JCheckBoxMenuItem(QueueModel.NAMES[i], visible[i]);
            it.setEnabled(i != QueueModel.C_FILE);
            it.addActionListener(e -> setColumnVisible(idx, it.isSelected()));
            m.add(it);
        }
        return m;
    }

    public void setColumnVisible(int idx, boolean v) {
        if (visible[idx] == v) return;
        visible[idx] = v;
        TableColumnModel cm = table.getColumnModel();
        if (!v) { cm.removeColumn(allCols[idx]); return; }
        cm.addColumn(allCols[idx]);
        int pos = 0;
        for (int i = 0; i < idx; i++) if (visible[i]) pos++;
        cm.moveColumn(cm.getColumnCount() - 1, pos);
    }

    public void applySettings(Settings s) {
        for (String p : s.hiddenCols.split(",")) {
            try { int i = Integer.parseInt(p.trim()); if (i > 0 && i < visible.length) setColumnVisible(i, false); } catch (NumberFormatException ignored) { }
        }
        String[] w = s.colWidths.split(",");
        for (int i = 0; i < w.length && i < allCols.length; i++) {
            try { int v = Integer.parseInt(w[i].trim()); if (v > 20) allCols[i].setPreferredWidth(v); } catch (NumberFormatException ignored) { }
        }
    }

    public void storeSettings(Settings s) {
        StringBuilder h = new StringBuilder(), w = new StringBuilder();
        for (int i = 0; i < visible.length; i++) {
            if (!visible[i]) h.append(h.length() > 0 ? "," : "").append(i);
            w.append(i > 0 ? "," : "").append(visible[i] ? allCols[i].getWidth() : allCols[i].getPreferredWidth());
        }
        s.hiddenCols = h.toString();
        s.colWidths = w.toString();
    }

    private void refreshFonts() {
        fMain = Theme.font(0, Font.PLAIN);
        fSub = Theme.font(-1, Font.PLAIN);
        fChip = Theme.font(-1, Font.BOLD);
        fPath = new Font(Theme.pathFamily(), Font.PLAIN, fSub.getSize());
        FontMetrics a = table.getFontMetrics(fMain), b = table.getFontMetrics(fSub);
        table.setRowHeight(a.getHeight() + b.getHeight() + Ui.px(18));
        table.getTableHeader().setPreferredSize(new Dimension(10, Ui.px(34)));
    }

    // ------------------------------------------------------------ 셀 그리기

    private static String stem(String n) { int i = n.lastIndexOf('.'); return i > 0 ? n.substring(0, i) : n; }

    private static String clip(String s, FontMetrics fm, int maxW, boolean keepTail) {
        if (s == null) return "";
        if (maxW <= 0) return "";
        if (fm.stringWidth(s) <= maxW) return s;
        String ell = "…";
        int ew = fm.stringWidth(ell);
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            String part = keepTail ? s.substring(s.length() - mid) : s.substring(0, mid);
            if (fm.stringWidth(part) + ew <= maxW) lo = mid; else hi = mid - 1;
        }
        return keepTail ? ell + s.substring(s.length() - lo) : s.substring(0, lo) + ell;
    }

    private final class CellView extends JComponent implements TableCellRenderer {
        private final int col;
        private ConvertJob job;
        private boolean sel, hover;
        private final Icon docIcon = Icons.of("doc", 18, Icons.ACCENT);
        private final Icon warnIcon = Icons.of("alert", 12, Icons.WARNING);

        CellView(int col) { this.col = col; setOpaque(false); }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean isSel, boolean foc, int row, int c) {
            job = (ConvertJob) v; sel = isSel || t.isRowSelected(row); hover = row == hoverRow;
            return this;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setColor(Theme.card());
            g.fillRect(0, 0, w, h);
            if (sel) { g.setColor(Theme.accentSelect()); g.fillRect(0, 0, w, h); }
            else if (hover) { g.setColor(Theme.hover()); g.fillRect(0, 0, w, h); }
            if (job == null) { g.dispose(); return; }
            int pad = Ui.px(14), cy = h / 2;
            switch (col) {
                case QueueModel.C_FILE -> paintFile(g, w, h, pad);
                case QueueModel.C_STATUS -> Chip.paint(g, job.status, job.status.label, Ui.px(6), cy, fChip);
                case QueueModel.C_SHEETS -> center(g, w, h, job.status == JobStatus.DONE ? String.valueOf(job.tableCount) : (job.status == JobStatus.NO_TABLE ? "0" : ""), fMain, Theme.text());
                case QueueModel.C_PICS -> center(g, w, h, job.status == JobStatus.DONE ? String.valueOf(job.pictureCount) : "", fMain, job.pictureCount == 0 ? Theme.faint() : Theme.text());
                case QueueModel.C_TIME -> center(g, w, h, job.elapsedMs > 0 ? Reports.fmtTime(job.elapsedMs) : "", fMain, Theme.muted());
                case QueueModel.C_SIZE -> center(g, w, h, Reports.fmtSize(job.outputBytes), fMain, Theme.muted());
                default -> paintNote(g, w, h, pad);
            }
            g.dispose();
        }

        private void center(Graphics2D g, int w, int h, String s, Font f, Color c) {
            if (s.isEmpty()) {
                if (job.status == JobStatus.WAITING || job.status == JobStatus.RUNNING) return;
                s = "–"; c = Theme.faint();
            }
            g.setFont(f); g.setColor(c);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(s, (w - fm.stringWidth(s)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
        }

        private void paintFile(Graphics2D g, int w, int h, int pad) {
            if (sel) { g.setColor(Theme.accent()); g.fillRect(0, Ui.px(6), Ui.px(3), h - Ui.px(12)); }
            int tile = Ui.px(32), x = pad;
            g.setColor(Theme.accentSoft());
            g.fill(new RoundRectangle2D.Float(x, (h - tile) / 2f, tile, tile, Ui.px(8), Ui.px(8)));
            docIcon.paintIcon(this, g, x + (tile - docIcon.getIconWidth()) / 2, (h - docIcon.getIconHeight()) / 2);
            int tx = x + tile + Ui.px(12), maxW = w - tx - Ui.px(10);
            g.setFont(fMain);
            FontMetrics fm = g.getFontMetrics();
            FontMetrics fs = g.getFontMetrics(fSub);
            int total = fm.getHeight() + fs.getHeight();
            int top = (h - total) / 2;
            g.setColor(Theme.text());
            g.drawString(clip(job.source.getName(), fm, maxW, false), tx, top + fm.getAscent());
            g.setFont(fSub);
            g.setColor(Theme.faint());
            String dir = job.source.getParent() == null ? "" : job.source.getParent();
            g.setFont(fPath);
            g.drawString(clip(dir, g.getFontMetrics(), maxW, true), tx, top + fm.getHeight() + fs.getAscent());
        }

        private void paintNote(Graphics2D g, int w, int h, int pad) {
            int x = Ui.px(8), cy = h / 2;
            g.setFont(fSub);
            FontMetrics fs = g.getFontMetrics();
            int base = cy + (fs.getAscent() - fs.getDescent()) / 2;
            int nw = job.warnings.size();
            if (nw > 0) {
                String t = nw + "건";
                int cw = fs.stringWidth(t) + Ui.px(8 + 12 + 4 + 8);
                int ch = Ui.px(22);
                g.setColor(Theme.statusBg(JobStatus.NO_TABLE));
                g.fill(new RoundRectangle2D.Float(x, cy - ch / 2f, cw, ch, ch, ch));
                warnIcon.paintIcon(this, g, x + Ui.px(8), cy - warnIcon.getIconHeight() / 2);
                g.setColor(Theme.warning());
                g.setFont(fChip);
                g.drawString(t, x + Ui.px(8 + 12 + 4), base);
                x += cw + Ui.px(8);
                g.setFont(fSub);
            }
            String msg = switch (job.status) {
                case DONE -> nw > 0 ? job.warnings.get(0) : (job.output != null && !stem(job.output.getName()).equals(stem(job.source.getName())) ? "→ " + job.output.getName() : "");
                case FAILED, NO_TABLE, CANCELED, SKIPPED -> job.message == null ? "" : job.message;
                default -> "";
            };
            if (msg.isEmpty() && nw == 0) return;
            g.setColor(job.status == JobStatus.FAILED ? Theme.danger() : Theme.muted());
            g.drawString(clip(msg, fs, w - x - Ui.px(8), false), x, base);
        }
    }

    private final class HeaderView implements TableCellRenderer {
        private final TableCellRenderer base;
        HeaderView(TableCellRenderer base) { this.base = base; }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int row, int c) {
            JLabel l = (JLabel) base.getTableCellRendererComponent(t, v, s, f, row, c);
            int mc = t.convertColumnIndexToModel(c);
            l.setFont(Theme.font(-1, Font.BOLD));
            l.setForeground(Theme.muted());
            l.setHorizontalAlignment(mc == QueueModel.C_FILE || mc == QueueModel.C_NOTE ? SwingConstants.LEFT : (mc == QueueModel.C_STATUS ? SwingConstants.LEFT : SwingConstants.CENTER));
            l.setBorder(BorderFactory.createEmptyBorder(0, mc == QueueModel.C_FILE ? Ui.px(14) : (mc == QueueModel.C_STATUS || mc == QueueModel.C_NOTE ? Ui.px(10) : Ui.px(4)), 0, Ui.px(4)));
            return l;
        }
    }
}
