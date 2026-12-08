package kr.tableextract.ui.dialogs;

import kr.tableextract.config.Settings;
import kr.tableextract.ui.components.*;
import kr.tableextract.ui.theme.AppIcon;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.io.File;

/** 첫 실행 안내(2장). */
public class OnboardingDialog extends JDialog {
    private final CardLayout cards = new CardLayout();
    private final JPanel pages = Ui.transparent(cards);
    private int page;
    private final JButton next;
    private final JButton skip;
    private final Settings settings;
    private final RLabel dots = new RLabel("", 0, true, Theme::accent);

    public OnboardingDialog(Frame owner, Settings settings) {
        super(owner, "시작 안내", true);
        this.settings = settings;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(Ui.pad(28, 36, 20, 36));

        pages.add(north(page1()), "1");
        pages.add(north(page2()), "2");
        root.add(pages, BorderLayout.CENTER);

        skip = Ui.secondary("건너뛰기", null);
        skip.addActionListener(e -> dispose());
        next = Ui.primary("다음", null);
        next.addActionListener(e -> {
            if (page == 0) { page = 1; cards.show(pages, "2"); update(); } else dispose();
        });
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.setBorder(Ui.pad(18, 0, 0, 0));
        foot.add(skip, BorderLayout.WEST);
        foot.add(dots, BorderLayout.CENTER);
        dots.setHorizontalAlignment(SwingConstants.CENTER);
        foot.add(next, BorderLayout.EAST);
        root.add(foot, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(next);
        setContentPane(root);
        update();
        setSize(Ui.px(620), Ui.px(500));
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private static JComponent north(JComponent c) {
        JPanel p = Ui.transparent(new BorderLayout());
        p.add(c, BorderLayout.NORTH);
        return p;
    }

    private void update() {
        next.setText(page == 0 ? "다음" : "시작하기");
        skip.setVisible(page == 0);
        dots.setText(page == 0 ? "●  ○" : "○  ●");
    }

    private JComponent logo(int size) {
        return new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(Ui.px(size), Ui.px(size)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                AppIcon.draw(g, 0, 0, Math.min(getWidth(), getHeight()));
                g.dispose();
            }
        };
    }

    private JComponent page1() {
        VPanel p = new VPanel();
        JPanel top = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(16), 0));
        top.add(logo(64));
        JPanel tt = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(2)));
        tt.add(new RLabel("HWP 표 → Excel 변환기", 6, true, Theme::text));
        tt.add(Ui.muted("한글 문서 속 표를 Excel 파일로 한 번에 바꿔 드립니다."));
        top.add(tt);
        p.add(top);
        p.gap(22);
        p.add(step("1", "파일 추가", "HWP 파일이나 폴더를 창에 끌어다 놓거나 ‘파일 추가’·‘폴더 추가’를 누르세요."));
        p.gap(12);
        p.add(step("2", "변환 시작", "‘변환 시작’(F5)을 누르면 여러 파일을 동시에 변환합니다. 중간에 멈추거나 파일을 더 넣을 수 있어요."));
        p.gap(12);
        p.add(step("3", "결과 열기", "완료된 줄을 더블클릭하면 Excel 로 열립니다. 오른쪽 상세 패널에서 경고와 오류를 볼 수 있어요."));
        return p;
    }

    private JComponent step(String n, String title, String desc) {
        JPanel row = Ui.transparent(new BorderLayout(Ui.px(14), 0));
        JComponent badge = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(Ui.px(34), Ui.px(34)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(Theme.accentSoft());
                g.fill(new Ellipse2D.Float(0, 0, getWidth(), getHeight()));
                g.setColor(Theme.accent());
                g.setFont(Theme.font(2, Font.BOLD));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(n, (getWidth() - fm.stringWidth(n)) / 2, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g.dispose();
            }
        };
        JPanel wrap = Ui.transparent(new BorderLayout());
        wrap.add(badge, BorderLayout.NORTH);
        row.add(wrap, BorderLayout.WEST);
        JPanel t = Ui.transparent(new BorderLayout(0, Ui.px(2)));
        t.add(Ui.heading(title), BorderLayout.NORTH);
        t.add(new WrapText(desc, 0, false, Theme::muted), BorderLayout.CENTER);
        row.add(t, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(80)));
        return row;
    }

    private JComponent page2() {
        VPanel p = new VPanel();
        p.add(new RLabel("저장 위치와 알아 둘 점", 6, true, Theme::text));
        p.gap(16);
        p.add(Ui.heading("결과는 여기에 저장됩니다"));
        p.gap(6);
        String where = settings.outputSameAsSource ? "원본 HWP 와 같은 폴더" : settings.outputDir;
        Card c = new Card(new BorderLayout(Ui.px(10), 0));
        c.setBorder(Ui.pad(12, 14, 12, 14));
        c.add(new JLabel(Icons.of("folder-open", 20, Icons.ACCENT)), BorderLayout.WEST);
        c.add(new WrapText(where, 0, false, Theme::text), BorderLayout.CENTER);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(60)));
        p.add(c);
        p.gap(4);
        p.add(Ui.faint("설정(Ctrl+,)에서 언제든 바꿀 수 있습니다."));
        p.gap(20);
        p.add(Ui.heading("알아 두세요"));
        p.gap(8);
        p.add(bullet("한글 5.x 형식(.hwp)만 지원합니다. .hwpx 는 건너뜁니다."));
        p.add(bullet("문서 안의 ‘표’만 변환합니다. 본문 글, 글상자, 도형은 포함되지 않습니다."));
        p.add(bullet("쪽 구분은 문서 정보로 추정하므로 한글에서 보이는 쪽과 다를 수 있습니다."));
        p.add(bullet("모든 처리는 이 PC 안에서만 이루어지며 파일이 외부로 전송되지 않습니다."));
        return p;
    }

    private JComponent bullet(String t) {
        JPanel row = Ui.transparent(new BorderLayout(Ui.px(8), 0));
        JLabel dot = new JLabel(Icons.of("check", 14, Icons.ACCENT));
        dot.setVerticalAlignment(SwingConstants.TOP);
        dot.setBorder(Ui.pad(2, 0, 0, 0));
        row.add(dot, BorderLayout.WEST);
        row.add(new WrapText(t, 0, false, Theme::text), BorderLayout.CENTER);
        row.setBorder(Ui.pad(0, 0, 8, 0));
        return row;
    }
}