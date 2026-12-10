package kr.tableextract.ui.dialogs;

import com.formdev.flatlaf.FlatClientProperties;
import kr.tableextract.config.Presets;
import kr.tableextract.config.Settings;
import kr.tableextract.excel.XlsxOptions;
import kr.tableextract.service.AppLog;
import kr.tableextract.service.ConvertService;
import kr.tableextract.service.History;
import kr.tableextract.ui.Platform;
import kr.tableextract.ui.components.*;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.io.File;
import java.nio.file.Path;
import java.util.Map;

/** 설정 화면: 왼쪽 분류 + 오른쪽 내용. 저장을 눌러야 반영된다. */
public class SettingsDialog extends JDialog {
    private final Settings target;
    private final Settings w;
    private final Runnable onApplied;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final java.util.List<AbstractButton> side = new java.util.ArrayList<>();

    // 출력
    private JRadioButton rbDown, rbSame, rbCustom;
    private JTextField dirField, tplField;
    private JCheckBox chkKeep, chkSub;
    private JComboBox<String> conflict;
    private RLabel tplPreview;
    // 옵션
    private JComboBox<String> presetBox;
    private JCheckBox oMerge, oPrefix, oFooter, oPics, oFmt, oBody;
    private JRadioButton nAuto, nNum;
    private boolean presetLoading;
    // 성능
    private JSlider threads;
    private RLabel threadsLabel;
    // 모양
    private JRadioButton tLight, tDark, tAuto;
    private JSlider fontSlider;
    private RLabel fontLabel;
    private String accent;
    private final java.util.List<JToggleButton> swatches = new java.util.ArrayList<>();
    // 알림
    private JCheckBox nDone, nSound, nOpen, uCheck;

    private boolean saved;

    public SettingsDialog(Frame owner, Settings settings, Runnable onApplied) {
        super(owner, "설정", true);
        this.target = settings;
        this.w = settings.copy();
        this.onApplied = onApplied;
        this.accent = w.accent;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        String[][] cats = {{"출력", "folder-open"}, {"변환 옵션", "sheet"}, {"성능", "zap"}, {"모양", "palette"}, {"알림", "bell"}, {"고급", "wrench"}};
        JComponent[] pages = {pageOutput(), pageOptions(), pagePerformance(), pageAppearance(), pageNotify(), pageAdvanced()};

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.border()), Ui.pad(16, 12, 12, 12)));
        sidebar.setBackground(Theme.bg());
        ButtonGroup bg = new ButtonGroup();
        RLabel head = Ui.heading("설정");
        head.setBorder(Ui.pad(0, 8, 12, 0));
        head.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(head);
        for (int i = 0; i < cats.length; i++) {
            JToggleButton b = new SideButton(cats[i][0], cats[i][1]);
            b.setAlignmentX(LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, Ui.px(38)));
            final int idx = i;
            b.addActionListener(e -> cards.show(content, "p" + idx));
            bg.add(b);
            side.add(b);
            sidebar.add(b);
            sidebar.add(Box.createVerticalStrut(Ui.px(2)));
            JScrollPane sp = new JScrollPane(pages[i], ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setBorder(BorderFactory.createEmptyBorder());
            sp.getVerticalScrollBar().setUnitIncrement(Ui.px(16));
            content.add(sp, "p" + i);
        }
        side.get(0).setSelected(true);
        sidebar.add(Box.createVerticalGlue());
        sidebar.setPreferredSize(new Dimension(Ui.px(200), 10));

        JButton cancel = Ui.secondary("취소", null);
        cancel.addActionListener(e -> dispose());
        JButton ok = Ui.primary("저장", null);
        ok.addActionListener(e -> save());
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), Ui.px(10)));
        foot.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()));
        foot.add(cancel); foot.add(ok);
        getRootPane().setDefaultButton(ok);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel root = new JPanel(new BorderLayout());
        root.add(sidebar, BorderLayout.WEST);
        root.add(content, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);
        setSize(Ui.px(860), Ui.px(640));
        setMinimumSize(new Dimension(Ui.px(720), Ui.px(520)));
        setLocationRelativeTo(owner);
    }

    public boolean wasSaved() { return saved; }

    /** 분류 페이지로 이동(0 출력, 1 변환 옵션, 2 성능, 3 모양, 4 알림, 5 고급). */
    public void showPage(int i) { cards.show(content, "p" + i); side.get(i).setSelected(true); }

    /** 설정 왼쪽 분류 단추. */
    private static final class SideButton extends JToggleButton {
        private final Icon icon, iconSel;
        private boolean hover;

        SideButton(String text, String iconName) {
            super(text);
            icon = Icons.of(iconName, 18, Icons.MUTED);
            iconSel = Icons.of(iconName, 18, Icons.ACCENT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusable(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override public Dimension getPreferredSize() { return new Dimension(Ui.px(170), Ui.px(38)); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            boolean sel = isSelected();
            if (sel || hover) {
                g.setColor(sel ? Theme.accentSoft() : Theme.hover());
                g.fillRoundRect(0, 0, getWidth(), getHeight(), Ui.px(8), Ui.px(8));
            }
            Icon ic = sel ? iconSel : icon;
            ic.paintIcon(this, g, Ui.px(12), (getHeight() - ic.getIconHeight()) / 2);
            g.setFont(Theme.font(0, sel ? Font.BOLD : Font.PLAIN));
            g.setColor(sel ? Theme.accent() : Theme.text());
            FontMetrics fm = g.getFontMetrics();
            g.drawString(getText(), Ui.px(12 + 18 + 10), (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g.dispose();
        }
    }

    // ------------------------------------------------------------ 출력
    private JComponent pageOutput() {
        FormPanel f = new FormPanel();
        f.title("출력", "변환한 xlsx 를 어디에, 어떤 이름으로 저장할지 정합니다.");
        f.section("저장 위치");
        String dl = Settings.defaultOutputDir();
        boolean isDefault = !w.outputSameAsSource && new File(w.outputDir).equals(new File(dl));
        rbDown = FormPanel.radio("다운로드 폴더 (기본)", isDefault);
        rbSame = FormPanel.radio("원본 HWP 와 같은 폴더", w.outputSameAsSource);
        rbCustom = FormPanel.radio("지정한 폴더", !w.outputSameAsSource && !isDefault);
        ButtonGroup g = new ButtonGroup();
        g.add(rbDown); g.add(rbSame); g.add(rbCustom);
        f.line(rbDown);
        f.describe(dl);
        f.line(rbSame);
        f.gap(6);
        f.line(rbCustom);
        dirField = new JTextField(w.outputDir);
        dirField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "저장할 폴더 경로");
        JButton browse = Ui.secondary("찾아보기…", Icons.of("folder-open", 16, Icons.TEXT));
        browse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(dirField.getText().isBlank() ? null : new File(dirField.getText()));
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) { dirField.setText(fc.getSelectedFile().getAbsolutePath()); rbCustom.setSelected(true); }
        });
        JPanel row = Ui.transparent(new BorderLayout(Ui.px(8), 0));
        row.setBorder(Ui.pad(4, 26, 0, 0));
        row.add(dirField, BorderLayout.CENTER);
        row.add(browse, BorderLayout.EAST);
        f.line(row);
        f.gap(8);
        chkKeep = FormPanel.check("폴더를 추가하면 하위 폴더 구조를 출력 폴더에도 그대로 만들기", w.keepStructure);
        f.line(chkKeep);
        f.describe("‘원본과 같은 폴더’일 때는 이미 원본 옆에 저장되므로 적용되지 않습니다.");

        f.section("파일 이름");
        conflict = new JComboBox<>(new String[]{"번호 붙이기  (보고서 (1).xlsx)", "덮어쓰기", "건너뛰기  (이미 있으면 변환 안 함)"});
        conflict.setSelectedIndex(w.conflict == Settings.Conflict.NUMBER ? 0 : w.conflict == Settings.Conflict.OVERWRITE ? 1 : 2);
        f.field("같은 이름이 있을 때", conflict);
        tplField = new JTextField(w.nameTemplate, 22);
        tplField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "{이름}");
        tplPreview = Ui.muted("");
        tplField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { updatePreview(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { updatePreview(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { updatePreview(); }
        });
        f.field("파일명 템플릿", tplField);
        JPanel chips = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(6), 0));
        chips.setBorder(Ui.pad(0, 132, 0, 0));
        for (String tk : new String[]{"{이름}", "{날짜}", "{시각}"}) {
            JButton b = Ui.secondary(tk, null);
            b.addActionListener(e -> { tplField.replaceSelection(tk); tplField.requestFocusInWindow(); });
            chips.add(b);
        }
        f.line(chips);
        f.gap(6);
        JPanel pv = Ui.transparent(new BorderLayout());
        pv.setBorder(Ui.pad(0, 132, 0, 0));
        pv.add(tplPreview, BorderLayout.CENTER);
        f.line(pv);
        updatePreview();

        f.section("폴더 추가");
        chkSub = FormPanel.check("폴더를 추가하거나 끌어놓을 때 하위 폴더까지 포함", w.includeSubfolders);
        f.line(chkSub);
        f.describe(".hwp 파일만 큐에 넣습니다. .hwpx 는 지원하지 않아 건너뛰고 안내합니다.");
        return f;
    }

    private void updatePreview() {
        String t = tplField.getText();
        String r = ConvertService.applyTemplate(t, "보고서");
        tplPreview.setText("예)  보고서.hwp  →  " + r + ".xlsx");
    }

    // ------------------------------------------------------------ 변환 옵션

    private JComponent pageOptions() {
        FormPanel f = new FormPanel();
        f.title("변환 옵션", "결과 xlsx 의 모양을 정합니다. 이름을 붙여 프리셋으로 저장해 두고 한 번에 바꿀 수 있습니다.");
        f.section("프리셋");
        presetBox = new JComboBox<>();
        presetBox.setPreferredSize(new Dimension(Ui.px(240), Ui.px(32)));
        JButton save = Ui.secondary("현재 옵션을 프리셋으로 저장…", Icons.of("save", 16, Icons.TEXT));
        JButton del = Ui.secondary("삭제", Icons.of("trash", 16, Icons.TEXT));
        JPanel pr = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(8), 0));
        pr.add(presetBox); pr.add(save); pr.add(del);
        f.line(pr);
        f.gap(4);
        f.describe("기본 제공 프리셋은 수정·삭제할 수 없습니다.");

        f.section("시트");
        oMerge = FormPanel.check("같은 쪽에 세로로 이어진 표를 한 시트로 합치기", w.options.mergePageTables);
        f.line(oMerge);
        f.describe("끄면 표마다 시트가 따로 만들어집니다.");
        oPrefix = FormPanel.check("시트 이름 앞에 쪽(표) 번호 붙이기", w.options.prefixNumber);
        f.line(oPrefix);
        f.gap(8);
        nAuto = FormPanel.radio("시트 이름: 자동  (표 앞 문단 → 첫 셀 글자 → 표N)", w.options.sheetNaming == XlsxOptions.SheetNaming.AUTO);
        nNum = FormPanel.radio("시트 이름: 번호만  (표1, 표2 …)", w.options.sheetNaming == XlsxOptions.SheetNaming.NUMBERED);
        ButtonGroup g = new ButtonGroup();
        g.add(nAuto); g.add(nNum);
        f.line(nAuto); f.line(nNum);

        f.section("내용");
        oFmt = FormPanel.check("글자 크기·굵기·색·배경색 등 HWP 서식 재현", w.options.keepFormatting);
        f.line(oFmt);
        f.describe("끄면 기본 서식의 단순한 표가 됩니다.");
        oBody = FormPanel.check("표 밖의 제목·안내문·서명란 글자도 시트에 넣기", w.options.includeBodyText);
        f.line(oBody);
        oPics = FormPanel.check("표 안의 그림(로고·사진) 넣기", w.options.includePictures);
        f.line(oPics);
        f.gap(8);
        oFooter = FormPanel.check("꼬리말(로고·문서코드·규격)을 시트 아래에 넣기", w.options.includeFooter);
        f.line(oFooter);
        f.gap(8);

        presetLoading = true;
        refreshPresetBox();
        presetLoading = false;
        presetBox.addActionListener(e -> {
            if (presetLoading) return;
            String n = (String) presetBox.getSelectedItem();
            XlsxOptions o = n == null ? null : Presets.all().get(n);
            if (o != null) { writeOptions(o); }
        });
        for (AbstractButton b : new AbstractButton[]{oMerge, oPrefix, oFooter, oPics, oFmt, oBody, nAuto, nNum})
            b.addActionListener(e -> syncPresetBox());
        save.addActionListener(e -> {
            String name = JOptionPane.showInputDialog(this, "프리셋 이름을 입력하세요.", "프리셋 저장", JOptionPane.PLAIN_MESSAGE);
            if (name == null || name.isBlank()) return;
            name = name.trim();
            if (Presets.isBuiltin(name)) { JOptionPane.showMessageDialog(this, "기본 제공 프리셋과 같은 이름은 쓸 수 없습니다."); return; }
            Presets.saveUser(name, readOptions());
            refreshPresetBox();
            presetBox.setSelectedItem(name);
        });
        del.addActionListener(e -> {
            String n = (String) presetBox.getSelectedItem();
            if (n == null || Presets.isBuiltin(n) || Presets.CUSTOM.equals(n)) { JOptionPane.showMessageDialog(this, "삭제할 수 있는 사용자 프리셋을 선택하세요."); return; }
            if (JOptionPane.showConfirmDialog(this, "프리셋 ‘" + n + "’을(를) 삭제할까요?", "프리셋 삭제", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                Presets.deleteUser(n);
                refreshPresetBox();
            }
        });
        return f;
    }

    private void refreshPresetBox() {
        presetLoading = true;
        presetBox.removeAllItems();
        for (String n : Presets.names()) presetBox.addItem(n);
        presetBox.addItem(Presets.CUSTOM);
        String m = Presets.match(readOptions());
        presetBox.setSelectedItem(m == null ? Presets.CUSTOM : m);
        presetLoading = false;
    }

    private void syncPresetBox() {
        presetLoading = true;
        String m = Presets.match(readOptions());
        presetBox.setSelectedItem(m == null ? Presets.CUSTOM : m);
        presetLoading = false;
    }

    private XlsxOptions readOptions() {
        XlsxOptions o = new XlsxOptions();
        o.mergePageTables = oMerge.isSelected(); o.prefixNumber = oPrefix.isSelected(); o.includeFooter = oFooter.isSelected();
        o.includePictures = oPics.isSelected(); o.keepFormatting = oFmt.isSelected(); o.includeBodyText = oBody.isSelected();
        o.sheetNaming = nNum.isSelected() ? XlsxOptions.SheetNaming.NUMBERED : XlsxOptions.SheetNaming.AUTO;
        return o;
    }

    private void writeOptions(XlsxOptions o) {
        oMerge.setSelected(o.mergePageTables); oPrefix.setSelected(o.prefixNumber); oFooter.setSelected(o.includeFooter);
        oPics.setSelected(o.includePictures); oFmt.setSelected(o.keepFormatting); oBody.setSelected(o.includeBodyText);
        nAuto.setSelected(o.sheetNaming == XlsxOptions.SheetNaming.AUTO); nNum.setSelected(o.sheetNaming == XlsxOptions.SheetNaming.NUMBERED);
    }

    // ------------------------------------------------------------ 성능

    private JComponent pagePerformance() {
        FormPanel f = new FormPanel();
        f.title("성능", "여러 파일을 동시에 몇 개까지 처리할지 정합니다.");
        f.section("동시 처리 수");
        threads = new JSlider(1, 8, w.threads);
        threads.setMajorTickSpacing(1);
        threads.setPaintTicks(true);
        threads.setPaintLabels(true);
        threads.setSnapToTicks(true);
        threads.setOpaque(false);
        threads.setPreferredSize(new Dimension(Ui.px(380), Ui.px(56)));
        threadsLabel = new RLabel("", 3, true, Theme::accent);
        threads.addChangeListener(e -> threadsLabel.setText(threads.getValue() + "개 동시"));
        threadsLabel.setText(threads.getValue() + "개 동시");
        JPanel row = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(16), 0));
        row.add(threads); row.add(threadsLabel);
        f.line(row);
        int cores = Runtime.getRuntime().availableProcessors();
        f.gap(8);
        f.note("이 PC 의 CPU 코어는 " + cores + "개입니다. 보통 2~" + Math.max(2, Math.min(4, cores / 2)) + "개가 적당합니다.");
        f.note("그림이 많은 큰 문서를 한꺼번에 처리하면 메모리를 많이 쓰므로, 느려지거나 ‘메모리 부족’ 오류가 나면 값을 낮추세요. 변경은 다음 변환부터 적용됩니다.");
        return f;
    }

    // ------------------------------------------------------------ 모양

    private JComponent pageAppearance() {
        FormPanel f = new FormPanel();
        f.title("모양", "테마, 강조색, 글자 크기를 바꿉니다. 저장하면 바로 적용됩니다.");
        f.section("테마");
        tLight = FormPanel.radio("라이트", w.theme == Settings.ThemeMode.LIGHT);
        tDark = FormPanel.radio("다크", w.theme == Settings.ThemeMode.DARK);
        tAuto = FormPanel.radio("Windows 설정 따라가기", w.theme == Settings.ThemeMode.AUTO);
        ButtonGroup g = new ButtonGroup();
        g.add(tLight); g.add(tDark); g.add(tAuto);
        f.line(tLight); f.line(tDark); f.line(tAuto);

        f.section("강조색");
        JPanel sw = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(10), 0));
        ButtonGroup sg = new ButtonGroup();
        for (String[] a : Theme.ACCENTS) {
            JToggleButton b = new Swatch(Color.decode(a[1]), a[0]);
            b.setSelected(a[1].equalsIgnoreCase(accent));
            b.addActionListener(e -> accent = a[1]);
            sg.add(b); swatches.add(b); sw.add(b);
        }
        f.line(sw);

        f.section("글자 크기");
        fontSlider = new JSlider(90, 140, w.fontScale);
        fontSlider.setMajorTickSpacing(10);
        fontSlider.setPaintTicks(true);
        fontSlider.setSnapToTicks(true);
        fontSlider.setOpaque(false);
        fontSlider.setPreferredSize(new Dimension(Ui.px(340), Ui.px(40)));
        fontLabel = new RLabel(w.fontScale + "%", 3, true, Theme::accent);
        fontSlider.addChangeListener(e -> fontLabel.setText(fontSlider.getValue() + "%"));
        JPanel row = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(16), 0));
        row.add(fontSlider); row.add(fontLabel);
        f.line(row);
        f.gap(4);
        f.note("화면 배율(DPI)은 자동으로 맞춰집니다. 여기서는 그 위에 글자만 더 키우거나 줄입니다.");
        return f;
    }

    /** 색 견본 단추. */
    private static final class Swatch extends JToggleButton {
        private final Color color;
        Swatch(Color c, String name) {
            this.color = c;
            setToolTipText(name);
            setFocusable(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setPreferredSize(new Dimension(Ui.px(32), Ui.px(32)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int s = Math.min(getWidth(), getHeight());
            if (isSelected()) {
                g.setColor(color);
                g.setStroke(new BasicStroke(2f));
                g.draw(new Ellipse2D.Float(1, 1, s - 2, s - 2));
            }
            int m = Ui.px(5);
            g.setColor(color);
            g.fill(new Ellipse2D.Float(m, m, s - 2 * m, s - 2 * m));
            if (isSelected()) {
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawPolyline(new int[]{s / 2 - Ui.px(5), s / 2 - Ui.px(1), s / 2 + Ui.px(5)}, new int[]{s / 2, s / 2 + Ui.px(4), s / 2 - Ui.px(4)}, 3);
            }
            g.dispose();
        }
    }

    // ------------------------------------------------------------ 알림

    private JComponent pageNotify() {
        FormPanel f = new FormPanel();
        f.title("알림", "변환이 끝났을 때 알려 주는 방법입니다.");
        f.section("완료 알림");
        nDone = FormPanel.check("변환이 끝나면 알림 표시 (창이 가려져 있으면 시스템 트레이 알림)", w.notifyDone);
        f.line(nDone);
        f.gap(6);
        nSound = FormPanel.check("완료음 재생", w.notifySound);
        f.line(nSound);
        f.gap(6);
        nOpen = FormPanel.check("변환이 끝나면 결과 폴더 자동으로 열기", w.openFolderWhenDone);
        f.line(nOpen);
        f.describe("완료된 파일이 하나도 없으면 열지 않습니다.");
        return f;
    }

    // ------------------------------------------------------------ 고급

    private JComponent pageAdvanced() {
        FormPanel f = new FormPanel();
        f.title("고급", "업데이트, 로그, 설정 파일, 초기화");
        f.section("업데이트");
        uCheck = FormPanel.check("프로그램을 시작할 때 새 버전 확인", w.checkUpdates);
        f.line(uCheck);
        f.describe("공개 GitHub 저장소(" + kr.tableextract.service.UpdateService.REPO + ")의 최신 릴리스 번호만 조회합니다. 문서나 개인 정보는 보내지 않습니다.");
        f.gap(10);
        f.section("폴더");
        JPanel r1 = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(8), 0));
        JButton logs = Ui.secondary("로그 폴더 열기", Icons.of("folder-open", 16, Icons.TEXT));
        logs.addActionListener(e -> openDir(AppLog.dir()));
        JButton cfg = Ui.secondary("설정 폴더 열기", Icons.of("folder-open", 16, Icons.TEXT));
        cfg.addActionListener(e -> openDir(Settings.appDir()));
        r1.add(logs); r1.add(cfg);
        f.line(r1);
        f.gap(6);
        f.note("설정 위치: " + Settings.file());

        f.section("설정 백업");
        JPanel r2 = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(8), 0));
        JButton exp = Ui.secondary("설정 내보내기…", Icons.of("download", 16, Icons.TEXT));
        exp.addActionListener(e -> exportSettings());
        JButton imp = Ui.secondary("설정 가져오기…", Icons.of("file-out", 16, Icons.TEXT));
        imp.addActionListener(e -> importSettings());
        r2.add(exp); r2.add(imp);
        f.line(r2);

        f.section("초기화");
        JPanel r3 = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(8), 0));
        JButton hist = Ui.secondary("변환 이력 삭제", Icons.of("trash", 16, Icons.TEXT));
        hist.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this, "변환 이력을 모두 삭제할까요?", "이력 삭제", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) History.clear();
        });
        JButton reset = Ui.secondary("설정 기본값으로 되돌리기", Icons.of("retry", 16, Icons.TEXT));
        reset.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this, "모든 설정을 기본값으로 되돌립니다.\n(프리셋과 변환 이력은 그대로 둡니다)", "설정 초기화",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
            Settings d = new Settings();
            d.onboardingDone = true;
            target.copyFrom(d);
            target.save();
            saved = true;
            onApplied.run();
            dispose();
        });
        JButton onb = Ui.secondary("시작 안내 다시 보기", null);
        onb.addActionListener(e -> { target.onboardingDone = false; target.save(); JOptionPane.showMessageDialog(this, "다음 실행 때 시작 안내가 다시 나타납니다."); });
        r3.add(hist); r3.add(reset); r3.add(onb);
        f.line(r3);
        return f;
    }

    private void openDir(Path p) {
        try { Platform.openFolder(p.toFile()); } catch (Exception ex) { JOptionPane.showMessageDialog(this, "열 수 없습니다: " + ex.getMessage()); }
    }

    private void exportSettings() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("table_extract-settings.properties"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        collect(w);
        if (w.saveTo(fc.getSelectedFile().toPath())) JOptionPane.showMessageDialog(this, "설정을 내보냈습니다.");
        else JOptionPane.showMessageDialog(this, "내보내지 못했습니다.", "오류", JOptionPane.ERROR_MESSAGE);
    }

    private void importSettings() {
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Settings in = Settings.load(fc.getSelectedFile().toPath());
        in.onboardingDone = true;
        target.copyFrom(in);
        target.save();
        saved = true;
        onApplied.run();
        JOptionPane.showMessageDialog(getOwner(), "설정을 가져와 적용했습니다.");
        dispose();
    }

    // ------------------------------------------------------------ 저장

    private void collect(Settings s) {
        s.outputSameAsSource = rbSame.isSelected();
        if (rbDown.isSelected()) s.outputDir = Settings.defaultOutputDir();
        else if (rbCustom.isSelected()) s.outputDir = dirField.getText().trim();
        s.keepStructure = chkKeep.isSelected();
        s.includeSubfolders = chkSub.isSelected();
        s.conflict = switch (conflict.getSelectedIndex()) { case 0 -> Settings.Conflict.NUMBER; case 1 -> Settings.Conflict.OVERWRITE; default -> Settings.Conflict.SKIP; };
        String t = tplField.getText().trim();
        s.nameTemplate = t.isEmpty() ? "{이름}" : t;
        s.options = readOptions();
        String m = Presets.match(s.options);
        s.activePreset = m == null ? "" : m;
        s.threads = threads.getValue();
        s.theme = tDark.isSelected() ? Settings.ThemeMode.DARK : tAuto.isSelected() ? Settings.ThemeMode.AUTO : Settings.ThemeMode.LIGHT;
        s.accent = accent;
        s.fontScale = fontSlider.getValue();
        s.notifyDone = nDone.isSelected();
        s.notifySound = nSound.isSelected();
        s.openFolderWhenDone = nOpen.isSelected();
        s.checkUpdates = uCheck.isSelected();
    }

    private void save() {
        collect(w);
        if (rbCustom.isSelected()) {
            String d = w.outputDir;
            if (d.isBlank()) { warn("저장할 폴더를 입력하세요.", 0); return; }
            File df = new File(d);
            if (df.exists() && !df.isDirectory()) { warn("지정한 경로가 폴더가 아닙니다.", 0); return; }
        }
        if (!w.nameTemplate.contains("{이름}") && !w.nameTemplate.contains("{날짜}") && !w.nameTemplate.contains("{시각}")) {
            int r = JOptionPane.showConfirmDialog(this, "파일명 템플릿에 {이름}이 없어서 모든 파일이 같은 이름이 됩니다.\n(충돌 규칙에 따라 번호가 붙거나 덮어씁니다) 계속할까요?",
                    "파일명 템플릿", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r != JOptionPane.OK_OPTION) { cards.show(content, "p0"); side.get(0).setSelected(true); return; }
        }
        target.copyFrom(w);
        target.save();
        saved = true;
        onApplied.run();
        dispose();
    }

    private void warn(String msg, int page) {
        cards.show(content, "p" + page);
        side.get(page).setSelected(true);
        JOptionPane.showMessageDialog(this, msg, "설정", JOptionPane.WARNING_MESSAGE);
    }
}
