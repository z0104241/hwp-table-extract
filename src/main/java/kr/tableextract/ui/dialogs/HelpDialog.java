package kr.tableextract.ui.dialogs;

import kr.tableextract.ui.components.RLabel;
import kr.tableextract.ui.components.Ui;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** 도움말: 사용법, 지원 범위와 한계, 단축키, 문제 해결. */
public class HelpDialog extends JDialog {
    public static final String[][] SHORTCUTS = {
            {"Ctrl+O", "파일 추가"}, {"Ctrl+Shift+O", "폴더 추가"}, {"F5 / Ctrl+Enter", "변환 시작"},
            {"Ctrl+Shift+Enter", "선택한 항목만 변환"}, {"Ctrl+P", "일시정지 / 계속"}, {"Esc", "변환 중지 (진행 중인 파일은 마무리)"},
            {"Delete", "선택한 항목 큐에서 제거"}, {"Ctrl+A", "전체 선택"}, {"Ctrl+F", "목록 검색"},
            {"Enter / 더블클릭", "결과 xlsx 열기"}, {"Ctrl+E", "결과 폴더 열기"}, {"Ctrl+,", "설정"},
            {"Ctrl+1 / 2 / 3", "변환 큐 / 이력 / 로그 탭"}, {"Ctrl++ / Ctrl+- / Ctrl+0", "글자 크기 키우기 / 줄이기 / 기본"}, {"F1", "도움말"},
    };

    private final JEditorPane pane = new JEditorPane();
    private final Map<String, String> sections = new LinkedHashMap<>();

    public HelpDialog(Frame owner) {
        super(owner, "도움말", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        sections.put("시작하기", gettingStarted());
        sections.put("지원 범위와 한계", limits());
        sections.put("단축키", shortcuts());
        sections.put("문제 해결", troubleshooting());

        JList<String> list = new JList<>(sections.keySet().toArray(new String[0]));
        list.setFixedCellHeight(Ui.px(38));
        list.setBorder(Ui.pad(8, 8, 8, 8));
        list.setSelectedIndex(0);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, false);
                c.setBorder(Ui.pad(0, 14, 0, 8));
                if (sel) { c.setBackground(Theme.accentSoft()); c.setForeground(Theme.accent()); c.setFont(Theme.font(0, Font.BOLD)); }
                else { c.setBackground(Theme.bg()); c.setForeground(Theme.text()); }
                return c;
            }
        });
        list.setBackground(Theme.bg());
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) show(list.getSelectedValue()); });

        pane.setEditable(false);
        pane.setContentType("text/html");
        pane.setBorder(Ui.pad(8, 20, 20, 20));
        JScrollPane sp = new JScrollPane(pane);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getVerticalScrollBar().setUnitIncrement(Ui.px(16));

        JPanel left = new JPanel(new BorderLayout());
        left.setBackground(Theme.bg());
        left.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.border()));
        RLabel h = Ui.heading("도움말");
        h.setBorder(Ui.pad(16, 22, 8, 8));
        left.add(h, BorderLayout.NORTH);
        left.add(list, BorderLayout.CENTER);
        left.setPreferredSize(new Dimension(Ui.px(190), 10));

        JButton close = Ui.primary("닫기", null);
        close.addActionListener(e -> dispose());
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), Ui.px(10)));
        foot.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()));
        foot.add(close);
        getRootPane().setDefaultButton(close);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel root = new JPanel(new BorderLayout());
        root.add(left, BorderLayout.WEST);
        root.add(sp, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);
        show("시작하기");
        setSize(Ui.px(820), Ui.px(580));
        setLocationRelativeTo(owner);
    }

    /** 처음 열 때 특정 절로. */
    public void select(String name) { show(name); }

    private void show(String name) {
        if (name == null) return;
        String body = sections.get(name);
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet ss = kit.getStyleSheet();
        String fam = Theme.family();
        int base = UIManager.getFont("Label.font").getSize();
        ss.addRule("body{font-family:'" + fam + "';font-size:" + base + "pt;color:" + Theme.hex(Theme.text()) + ";}");
        ss.addRule("h2{font-size:" + (base + 6) + "pt;margin-top:8px;margin-bottom:6px;color:" + Theme.hex(Theme.text()) + ";}");
        ss.addRule("h3{font-size:" + (base + 1) + "pt;margin-top:14px;margin-bottom:2px;color:" + Theme.hex(Theme.accent()) + ";}");
        ss.addRule("p{margin-top:2px;margin-bottom:6px;}li{margin-bottom:4px;}");
        ss.addRule("td{padding:5px 12px 5px 0;border-bottom:1px solid " + Theme.hex(Theme.divider()) + ";}");
        ss.addRule("kbd{font-family:'" + fam + "';background:" + Theme.hex(Theme.hover()) + ";color:" + Theme.hex(Theme.text()) + ";}");
        ss.addRule(".m{color:" + Theme.hex(Theme.muted()) + ";}");
        pane.setEditorKit(kit);
        pane.setText("<html><body>" + body + "</body></html>");
        pane.setCaretPosition(0);
    }

    private static String gettingStarted() {
        return "<h2>시작하기</h2>"
                + "<h3>1. 파일 넣기</h3><p>HWP 파일이나 폴더를 창에 끌어다 놓거나, 위쪽 <b>파일 추가</b>·<b>폴더 추가</b> 단추를 누르세요. "
                + "폴더를 넣으면 안의 .hwp 를 모두 찾습니다(하위 폴더 포함 여부는 설정에서 바꿀 수 있습니다). 같은 파일은 한 번만 들어갑니다.</p>"
                + "<h3>2. 변환하기</h3><p><b>변환 시작</b>(F5)을 누르면 큐의 대기 중인 파일을 모두 변환합니다. 일부만 변환하려면 줄을 선택하고 "
                + "<b>선택 항목만 변환</b>(Ctrl+Shift+Enter)을 쓰세요. 변환 중에도 파일을 더 넣을 수 있고, <b>일시정지</b>와 <b>중지</b>가 가능합니다. "
                + "중지하면 진행 중인 파일은 끝까지 마치고 나머지는 ‘취소’로 표시됩니다.</p>"
                + "<h3>3. 결과 확인</h3><p>완료된 줄을 더블클릭하면 Excel 로 열립니다. 우클릭하면 폴더에서 보기, 경로 복사, 원본 열기 등을 쓸 수 있습니다. "
                + "오른쪽 <b>상세 정보</b>에서 시트·그림 수, 경고, 오류 내용을 볼 수 있습니다.</p>"
                + "<h3>4. 옵션과 프리셋</h3><p>설정 → 변환 옵션에서 서식 재현, 그림 포함, 시트 이름 규칙 등을 고르고 이름을 붙여 <b>프리셋</b>으로 저장해 두면 "
                + "도구 모음의 프리셋 목록에서 바로 바꿀 수 있습니다.</p>"
                + "<h3>5. 이력과 리포트</h3><p><b>이력</b> 탭에는 지금까지의 변환 기록이 저장되며 CSV 로 내보낼 수 있습니다. "
                + "<b>파일 → 변환 리포트 내보내기</b>로 현재 큐의 결과를 HTML/CSV 로 저장할 수 있습니다.</p>";
    }

    private static String limits() {
        return "<h2>지원 범위와 알려진 한계</h2>"
                + "<ul>"
                + "<li><b>HWP 5.x(.hwp)</b> 문서만 지원합니다. .hwpx, HWP 3.0 이하, 암호가 걸린 문서는 변환할 수 없습니다.</li>"
                + "<li><b>표만</b> 변환합니다. 표 밖의 본문 글, 글상자, 도형, 수식은 결과에 포함되지 않습니다.</li>"
                + "<li>시트는 쪽 단위로 나누며, <b>쪽 구분은 문서 안의 정보로 추정</b>하기 때문에 한글에서 보이는 쪽과 다를 수 있습니다.</li>"
                + "<li>표 안의 표(중첩표)는 펼쳐서 넣고, 떠 있는 표는 겹치는 위치를 맞춰 넣습니다. 복잡한 문서는 모양이 조금 다를 수 있습니다.</li>"
                + "<li>그림은 일반 이미지(PNG/JPG 등)를 넣습니다. 일부 벡터 그림(EMF/WMF)은 빠질 수 있습니다.</li>"
                + "<li>글꼴·색·테두리 등 서식은 Excel 에서 표현 가능한 범위로 근사합니다.</li>"
                + "</ul><p class=\"m\">변환 중 알게 된 누락·생략은 파일마다 <b>경고</b>로 표시됩니다(상세 정보 패널, 비고 열).</p>";
    }

    private static String shortcuts() {
        StringBuilder sb = new StringBuilder("<h2>단축키</h2><table cellspacing=0>");
        for (String[] s : SHORTCUTS) sb.append("<tr><td><kbd>&nbsp;").append(s[0]).append("&nbsp;</kbd></td><td>").append(s[1]).append("</td></tr>");
        return sb.append("</table>").toString();
    }

    private static String troubleshooting() {
        return "<h2>문제 해결</h2>"
                + "<h3>‘표 없음’으로 나와요</h3><p>문서에 표가 없거나, 표가 글상자·도형 안에 들어 있는 경우입니다. 한글에서 표가 맞는지 확인해 보세요.</p>"
                + "<h3>‘실패’로 나와요</h3><p>줄을 선택하고 오른쪽 상세 정보의 <b>오류</b>를 확인하세요. 흔한 원인은 다음과 같습니다.</p>"
                + "<ul><li>HWP 5.x 가 아니거나 손상·암호가 걸린 파일</li><li>같은 이름의 결과 xlsx 가 Excel 에서 열려 있는 경우 → 닫고 <b>다시 시도</b></li>"
                + "<li>메모리 부족 → 설정 → 성능에서 동시 처리 수를 줄이세요</li></ul>"
                + "<h3>결과 모양이 원본과 달라요</h3><p>설정 → 변환 옵션에서 서식 재현·그림 포함·시트 합치기를 바꿔 다시 변환해 보세요. 문제가 계속되면 아래 정보를 개발자에게 알려 주세요.</p>"
                + "<h3>진단 정보 보내기</h3><p><b>도움말 → 정보 → 진단 정보 복사</b>를 누르면 버전, OS, 설정, 최근 오류가 클립보드에 복사됩니다. "
                + "<b>로그</b> 탭에서 로그를 저장할 수도 있습니다. 파일 내용은 포함되지 않습니다.</p>"
                + "<h3>개인정보</h3><p>모든 변환은 이 PC 안에서만 이루어지며 인터넷으로 아무것도 전송하지 않습니다.</p>";
    }
}
