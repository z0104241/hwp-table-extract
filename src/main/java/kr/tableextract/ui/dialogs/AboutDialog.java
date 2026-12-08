package kr.tableextract.ui.dialogs;

import kr.tableextract.config.Settings;
import kr.tableextract.service.AppInfo;
import kr.tableextract.ui.Diagnostics;
import kr.tableextract.ui.Platform;
import kr.tableextract.ui.components.*;
import kr.tableextract.ui.theme.AppIcon;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.function.Supplier;

/** 정보 창: 버전, 빌드, 오픈소스 라이선스, 진단 정보 복사. */
public class AboutDialog extends JDialog {
    private static final String[][] LIBS = {
            {"hwplib", "1.1.11", "Apache-2.0", "HWP 5.x 파일 읽기"},
            {"Apache POI (poi, poi-ooxml)", "6.0.0", "Apache-2.0", "xlsx 파일 쓰기"},
            {"Apache XMLBeans", "5.4.1", "Apache-2.0", "POI 의존 라이브러리"},
            {"Apache Commons (Codec, Collections, Compress, IO, Lang, Math)", "각 최신", "Apache-2.0", "POI 의존 라이브러리"},
            {"Apache Log4j API", "2.x", "Apache-2.0", "POI 로그 → SLF4J 연결"},
            {"SLF4J (api, nop)", "2.0.16", "MIT", "로그 출력 끄기"},
            {"SparseBitSet", "1.3", "Apache-2.0", "POI 의존 라이브러리"},
            {"curvesapi", "1.08", "BSD-3-Clause", "POI 의존 라이브러리"},
            {"FlatLaf, FlatLaf Extras", "3.8", "Apache-2.0", "화면 테마와 SVG 아이콘"},
            {"JSVG", "2.2.0", "MIT", "SVG 아이콘 그리기"},
            {"Lucide 아이콘 (선 아이콘 형태 참고)", "-", "ISC", "툴바/버튼 아이콘"},
    };

    public AboutDialog(Frame owner, Settings settings, Supplier<String> queueSummary) {
        super(owner, "정보", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(Ui.pad(24, 28, 16, 28));

        JPanel head = Ui.transparent(new BorderLayout(Ui.px(18), 0));
        JComponent logo = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(Ui.px(84), Ui.px(84)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                AppIcon.draw(g, 0, 0, Math.min(getWidth(), getHeight()));
                g.dispose();
            }
        };
        head.add(logo, BorderLayout.WEST);
        JPanel t = Ui.transparent(new GridLayout(0, 1, 0, Ui.px(3)));
        t.add(new RLabel(AppInfo.NAME, 6, true, Theme::text));
        t.add(Ui.muted("버전 " + AppInfo.VERSION + (AppInfo.BUILD_DATE.isEmpty() ? "" : "  ·  빌드 " + AppInfo.BUILD_DATE)));
        t.add(Ui.muted("Java " + System.getProperty("java.version") + "  ·  " + System.getProperty("os.name")));
        t.add(Ui.muted("한글(HWP) 문서의 표를 Excel(xlsx)로 일괄 변환합니다. 모든 처리는 이 PC 안에서만 이루어집니다."));
        head.add(t, BorderLayout.CENTER);
        root.add(head, BorderLayout.NORTH);

        JPanel mid = Ui.transparent(new BorderLayout(0, Ui.px(8)));
        mid.setBorder(Ui.pad(18, 0, 0, 0));
        mid.add(Ui.heading("오픈소스 라이선스"), BorderLayout.NORTH);
        DefaultTableModel m = new DefaultTableModel(new String[]{"구성 요소", "버전", "라이선스", "용도"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (String[] r : LIBS) m.addRow(r);
        JTable tb = new JTable(m);
        tb.setRowHeight(Ui.px(28));
        tb.setShowHorizontalLines(true);
        tb.setFocusable(false);
        tb.getColumnModel().getColumn(0).setPreferredWidth(Ui.px(300));
        tb.getColumnModel().getColumn(1).setPreferredWidth(Ui.px(60));
        tb.getColumnModel().getColumn(2).setPreferredWidth(Ui.px(90));
        tb.getColumnModel().getColumn(3).setPreferredWidth(Ui.px(170));
        JScrollPane sp = new JScrollPane(tb);
        sp.setPreferredSize(new Dimension(Ui.px(640), Ui.px(250)));
        mid.add(sp, BorderLayout.CENTER);
        mid.add(Ui.faint("각 라이브러리의 라이선스 전문은 해당 프로젝트 사이트에서 확인할 수 있습니다."), BorderLayout.SOUTH);
        root.add(mid, BorderLayout.CENTER);

        JButton diag = Ui.secondary("진단 정보 복사", Icons.of("copy", 16, Icons.TEXT));
        diag.addActionListener(e -> {
            Platform.copy(Diagnostics.text(settings, queueSummary.get()));
            diag.setText("복사했습니다");
        });
        JButton close = Ui.primary("닫기", null);
        close.addActionListener(e -> dispose());
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.setBorder(Ui.pad(14, 0, 0, 0));
        foot.add(diag, BorderLayout.WEST);
        foot.add(close, BorderLayout.EAST);
        root.add(foot, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(close);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        setContentPane(root);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }
}