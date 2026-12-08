package kr.tableextract.ui;

import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.service.Reports;
import kr.tableextract.ui.components.*;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/** 우측 상세 패널: 선택한 파일의 변환 결과(경로, 시트/그림 수, 경고, 오류 전문). */
public class DetailPanel extends Card {
    private final JobActions actions;
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final VPanel single = new VPanel();
    private final VPanel multi = new VPanel();
    private List<ConvertJob> shown = List.of();
    private String signature = "";
    private boolean showTrace;
    private JScrollPane singleScroll, multiScroll;

    public DetailPanel(JobActions actions) {
        super(new BorderLayout());
        this.actions = actions;
        JPanel head = Ui.transparent(new BorderLayout());
        head.setBorder(Ui.pad(12, 16, 12, 16));
        head.add(Ui.heading("상세 정보"), BorderLayout.WEST);
        add(head, BorderLayout.NORTH);

        body.setOpaque(false);
        JPanel none = Ui.transparent(new GridBagLayout());
        JPanel nc = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(6)));
        JLabel ic = new JLabel(Icons.of("panel", 36, Icons.FAINT));
        ic.setHorizontalAlignment(SwingConstants.CENTER);
        nc.add(ic);
        RLabel l1 = Ui.muted("파일을 선택하면");
        RLabel l2 = Ui.muted("변환 결과가 여기에 표시됩니다.");
        l1.setHorizontalAlignment(SwingConstants.CENTER);
        l2.setHorizontalAlignment(SwingConstants.CENTER);
        nc.add(l1); nc.add(l2);
        none.add(nc);
        single.setBorder(Ui.pad(4, 16, 16, 16));
        multi.setBorder(Ui.pad(4, 16, 16, 16));
        body.add(none, "none");
        singleScroll = scroll(single);
        multiScroll = scroll(multi);
        body.add(singleScroll, "single");
        body.add(multiScroll, "multi");
        add(body, BorderLayout.CENTER);
        setPreferredSize(new Dimension(Ui.px(340), 100));
        show(List.of());
    }

    private static JScrollPane scroll(JComponent c) {
        JScrollPane sp = new JScrollPane(c, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(Ui.px(16));
        return sp;
    }

    public void show(List<ConvertJob> jobs) {
        shown = List.copyOf(jobs);
        signature = "";
        showTrace = false;
        rebuild();
    }

    /** 표시 중인 항목의 상태가 바뀌었으면 다시 그린다. */
    public void refresh() {
        if (shown.isEmpty()) return;
        String sig = signatureOf();
        if (!sig.equals(signature)) rebuild();
    }

    private String signatureOf() {
        StringBuilder sb = new StringBuilder();
        for (ConvertJob j : shown) {
            sb.append(j.status).append('|').append(j.tableCount).append('|').append(j.pictureCount).append('|').append(j.elapsedMs)
                    .append('|').append(j.warnings.size()).append('|').append(j.message).append('|').append(j.output).append(';');
        }
        return sb.toString();
    }

    private void rebuild() {
        signature = signatureOf();
        if (shown.isEmpty()) { cards.show(body, "none"); return; }
        if (shown.size() == 1) { buildSingle(shown.get(0)); cards.show(body, "single"); }
        else { buildMulti(shown); cards.show(body, "multi"); }
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> { for (JScrollPane sp : new JScrollPane[]{singleScroll, multiScroll}) sp.getVerticalScrollBar().setValue(0); });
    }

    // ------------------------------------------------------------ 단일 선택

    private RLabel section(String t) {
        RLabel l = new RLabel(t, -1, true, Theme::faint);
        l.setBorder(Ui.pad(0, 0, 6, 0));
        return l;
    }

    private void buildSingle(ConvertJob j) {
        single.removeAll();
        single.add(new WrapText(j.source.getName(), 2, true, Theme::text));
        single.gap(8);
        Chip chip = new Chip();
        chip.setStatus(j.status, j.status.label);
        JPanel chipRow = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        chipRow.add(chip);
        chipRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, chip.getPreferredSize().height));
        single.add(chipRow);
        single.gap(16);

        single.add(section("경로"));
        single.add(pathRow("원본", j.source.getAbsolutePath(), true, () -> actions.openSource(j), () -> actions.copySourcePath(j), () -> actions.revealSource(j)));
        single.gap(10);
        boolean hasOut = j.output != null;
        single.add(pathRow("결과", hasOut ? j.output.getAbsolutePath() : "(아직 없음)", hasOut, () -> actions.openOutput(j), () -> actions.copyOutputPath(j), () -> actions.revealOutput(j)));
        single.gap(16);

        single.add(section("요약"));
        JPanel grid = Ui.transparent(new GridLayout(2, 2, Ui.px(8), Ui.px(8)));
        boolean fin = j.status == JobStatus.DONE;
        grid.add(mini("시트", fin ? String.valueOf(j.tableCount) : "–"));
        grid.add(mini("그림", fin ? String.valueOf(j.pictureCount) : "–"));
        grid.add(mini("소요 시간", j.elapsedMs > 0 ? Reports.fmtTime(j.elapsedMs) : "–"));
        grid.add(mini("결과 크기", j.outputBytes > 0 ? Reports.fmtSize(j.outputBytes) : "–"));
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(136)));
        single.add(grid);
        single.gap(16);

        List<String> ws = j.warnings;
        single.add(section("경고" + (ws.isEmpty() ? "" : " (" + ws.size() + ")")));
        if (ws.isEmpty()) {
            JPanel ok = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(6), 0));
            boolean done = j.status == JobStatus.DONE;
            ok.add(new JLabel(Icons.of(done ? "check-circle" : "info", 16, done ? Icons.SUCCESS : Icons.FAINT)));
            ok.add(Ui.muted(done ? "경고 없음 — 깨끗하게 변환되었습니다" : "해당 없음"));
            ok.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(26)));
            single.add(ok);
        } else {
            for (String w : ws) {
                JPanel row = Ui.transparent(new BorderLayout(Ui.px(8), 0));
                JLabel ic = new JLabel(Icons.of("alert", 14, Icons.WARNING));
                ic.setVerticalAlignment(SwingConstants.TOP);
                ic.setBorder(Ui.pad(2, 0, 0, 0));
                row.add(ic, BorderLayout.WEST);
                row.add(new WrapText(w, 0, false, Theme::text), BorderLayout.CENTER);
                row.setBorder(Ui.pad(0, 0, 6, 0));
                single.add(row);
            }
        }
        single.gap(16);

        boolean hasMsg = j.message != null && !j.message.isBlank() && j.status != JobStatus.DONE;
        if (hasMsg || (j.detail != null && !j.detail.isBlank())) {
            single.add(section(j.status == JobStatus.FAILED ? "오류" : "메시지"));
            if (hasMsg) {
                single.add(new WrapText(j.message, 0, false, j.status == JobStatus.FAILED ? Theme::danger : Theme::text));
                single.gap(6);
            }
            if (j.detail != null && !j.detail.isBlank()) {
                JPanel row = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(6), 0));
                JButton tgl = Ui.secondary(showTrace ? "상세 접기" : "기술 정보 보기", null);
                tgl.addActionListener(e -> { showTrace = !showTrace; rebuild(); });
                JButton cp = Ui.secondary("전문 복사", Icons.of("copy", 14, Icons.TEXT));
                cp.addActionListener(e -> Platform.copy(j.source.getName() + "\n" + j.message + "\n\n" + j.detail));
                row.add(tgl); row.add(cp);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(36)));
                single.add(row);
                if (showTrace) {
                    single.gap(6);
                    JTextArea ta = new JTextArea(j.detail);
                    ta.setEditable(false);
                    ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, Math.round(UIManager.getFont("Label.font").getSize2D() - 2)));
                    ta.setLineWrap(false);
                    ta.setCaretPosition(0);
                    JScrollPane sp = new JScrollPane(ta);
                    sp.setPreferredSize(new Dimension(10, Ui.px(180)));
                    sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(180)));
                    sp.setAlignmentX(LEFT_ALIGNMENT);
                    single.add(sp);
                }
            }
            single.gap(16);
        }

        // 동작 버튼
        JPanel btns = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(8)));
        if (hasOut) {
            JButton open = Ui.primary("결과 파일 열기", Icons.of("sheet", 18, Icons.ON_ACCENT));
            open.addActionListener(e -> actions.openOutput(j));
            btns.add(open);
            JButton rev = Ui.secondary("폴더에서 보기", Icons.of("folder-open", 18, Icons.TEXT));
            rev.addActionListener(e -> actions.revealOutput(j));
            btns.add(rev);
        }
        if (j.status != JobStatus.RUNNING && j.status != JobStatus.WAITING) {
            JButton re = Ui.secondary(j.status == JobStatus.FAILED ? "다시 시도" : "다시 변환", Icons.of("retry", 18, Icons.TEXT));
            re.addActionListener(e -> actions.retry(List.of(j)));
            btns.add(re);
        }
        btns.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(44) * Math.max(1, btns.getComponentCount())));
        single.add(btns);
    }

    private JComponent pathRow(String label, String path, boolean enabled, Runnable open, Runnable copy, Runnable reveal) {
        JPanel p = Ui.transparent(new BorderLayout(0, Ui.px(2)));
        JPanel top = Ui.transparent(new BorderLayout());
        top.add(Ui.faint(label), BorderLayout.WEST);
        JPanel ib = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, Ui.px(2), 0));
        JButton b1 = Ui.iconButton(Icons.of("external", 14), "파일 열기");
        JButton b2 = Ui.iconButton(Icons.of("folder-open", 14), "폴더에서 보기");
        JButton b3 = Ui.iconButton(Icons.of("copy", 14), "경로 복사");
        b1.addActionListener(e -> open.run());
        b2.addActionListener(e -> reveal.run());
        b3.addActionListener(e -> copy.run());
        b1.setEnabled(enabled); b2.setEnabled(enabled); b3.setEnabled(enabled);
        ib.add(b1); ib.add(b2); ib.add(b3);
        top.add(ib, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);
        p.add(new WrapText(path, -1, false, enabled ? Theme::text : Theme::faint), BorderLayout.CENTER);
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    private JComponent mini(String label, String value) {
        Card c = new Card(new GridLayout(0, 1, 0, Ui.px(2))).flat(true);
        c.setBorder(Ui.pad(10, 12, 10, 12));
        c.add(Ui.faint(label));
        c.add(new RLabel(value, 3, true, Theme::text));
        return c;
    }

    // ------------------------------------------------------------ 다중 선택

    private void buildMulti(List<ConvertJob> js) {
        multi.removeAll();
        multi.add(new RLabel(js.size() + "개 선택됨", 3, true, Theme::text));
        multi.gap(14);
        int[] n = new int[JobStatus.values().length];
        long bytes = 0, ms = 0; int sheets = 0, pics = 0, warns = 0;
        for (ConvertJob j : js) {
            n[j.status.ordinal()]++;
            bytes += j.outputBytes; ms += j.elapsedMs; sheets += j.status == JobStatus.DONE ? j.tableCount : 0;
            pics += j.pictureCount; warns += j.warnings.size();
        }
        multi.add(section("상태별"));
        for (JobStatus s : JobStatus.values()) {
            if (n[s.ordinal()] == 0) continue;
            JPanel row = Ui.transparent(new BorderLayout());
            Chip c = new Chip();
            c.setStatus(s, s.label);
            JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 2));
            left.add(c);
            row.add(left, BorderLayout.WEST);
            row.add(Ui.bold(n[s.ordinal()] + "개"), BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(30)));
            multi.add(row);
        }
        multi.gap(16);
        multi.add(section("합계"));
        JPanel grid = Ui.transparent(new GridLayout(2, 2, Ui.px(8), Ui.px(8)));
        grid.add(mini("시트", String.valueOf(sheets)));
        grid.add(mini("그림", String.valueOf(pics)));
        grid.add(mini("소요 시간 합", ms > 0 ? Reports.fmtTime(ms) : "–"));
        grid.add(mini("결과 크기 합", bytes > 0 ? Reports.fmtSize(bytes) : "–"));
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(136)));
        multi.add(grid);
        if (warns > 0) {
            multi.gap(12);
            JPanel w = Ui.transparent(new BorderLayout(Ui.px(8), 0));
            JLabel wi = new JLabel(Icons.of("alert", 14, Icons.WARNING));
            wi.setVerticalAlignment(SwingConstants.TOP);
            w.add(wi, BorderLayout.WEST);
            w.add(new WrapText("경고 " + warns + "건 — 파일을 하나만 선택하면 내용을 볼 수 있습니다.", -1, false, Theme::muted), BorderLayout.CENTER);
            multi.add(w);
        }
        multi.gap(16);
        JPanel btns = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(8)));
        JButton conv = Ui.primary("선택 항목 변환", Icons.of("play", 16, Icons.ON_ACCENT));
        conv.addActionListener(e -> actions.convert(js));
        JButton rm = Ui.secondary("큐에서 제거", Icons.of("trash", 16, Icons.TEXT));
        rm.addActionListener(e -> actions.remove(js));
        btns.add(conv); btns.add(rm);
        btns.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(88)));
        multi.add(btns);
    }
}
