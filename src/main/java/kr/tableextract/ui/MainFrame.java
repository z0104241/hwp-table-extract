package kr.tableextract.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.config.Presets;
import kr.tableextract.config.Settings;
import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;
import kr.tableextract.service.*;
import kr.tableextract.ui.components.*;
import kr.tableextract.ui.dialogs.*;
import kr.tableextract.ui.theme.AppIcon;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** 메인 창: 메뉴/툴바 + 변환 큐 + 상세 패널 + 이력/로그 탭 + 하단 요약/진행. */
public class MainFrame extends JFrame implements JobActions, HistoryPanel.JobActionsLite {
    private final Settings settings;
    private final QueuePanel queue;
    private final DetailPanel detail;
    private final HistoryPanel history;
    private final LogPanel log;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JSplitPane split;
    private final Toasts toasts;
    private final DropOverlay overlay = new DropOverlay();

    // 하단
    private final StatCard cTotal = new StatCard("전체", Theme::text);
    private final StatCard cWait = new StatCard("대기", Theme::muted);
    private final StatCard cDone = new StatCard("완료", Theme::success);
    private final StatCard cNone = new StatCard("표 없음", Theme::warning);
    private final StatCard cFail = new StatCard("실패", Theme::danger);
    private final JProgressBar progress = new JProgressBar(0, 1000);
    private final RLabel progressText = new RLabel("", 0, true, Theme::text);
    private final RLabel progressSub = Ui.muted("");
    private final JButton startBtn = Ui.primary("변환 시작", Icons.of("play", 16, Icons.ON_ACCENT));
    private final JButton pauseBtn = Ui.secondary("일시정지", Icons.of("pause", 16, Icons.TEXT));
    private final JButton stopBtn = Ui.secondary("중지", Icons.of("stop", 16, Icons.TEXT));
    private final JLabel outLabel = new JLabel();
    private final RLabel statusMsg = Ui.muted("준비됨");
    private final RLabel statusRight = Ui.muted("");
    private final JComboBox<String> presetBox = new JComboBox<>();
    private boolean presetUpdating;
    private JButton themeBtn;

    // 실행 상태
    private ConvertService service;
    private boolean running, paused, stopping;
    private final AtomicInteger sessionTotal = new AtomicInteger();
    private final AtomicInteger sessionDone = new AtomicInteger();
    private final List<ConvertJob> sessionJobs = new ArrayList<>();
    private long sessionStart;
    private String lastResult = "";
    private boolean statsDirty = true;
    private String lastOutHtml = "";
    private final javax.swing.Timer tick;

    // 동작(메뉴/툴바 공용)
    private final Action aAddFiles, aAddFolder, aStart, aPause, aStop, aConvertSel, aRetryFailed, aRemove, aClearDone, aClearAll,
            aOpenResult, aOpenFolder, aSettings, aSelectAll, aFind, aHelp, aAbout;
    private final JCheckBoxMenuItem miSub = new JCheckBoxMenuItem("폴더 추가 시 하위 폴더 포함");
    private final JCheckBoxMenuItem miDetail = new JCheckBoxMenuItem("상세 패널 표시");
    private JMenu recentMenu, presetMenu;

    public MainFrame(Settings settings) {
        super(AppInfo.NAME);
        this.settings = settings;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setIconImages(AppIcon.images());
        setMinimumSize(new Dimension(Ui.px(980), Ui.px(620)));

        queue = new QueuePanel(this::chooseFiles, this::chooseFolder);
        detail = new DetailPanel(this);
        history = new HistoryPanel(this, this);
        log = new LogPanel(this, this);
        toasts = new Toasts(getRootPane());

        aAddFiles = act("파일 추가…", "file-plus", "ctrl O", () -> chooseFiles());
        aAddFolder = act("폴더 추가…", "folder-plus", "ctrl shift O", () -> chooseFolder());
        aStart = act("변환 시작", "play", "F5", this::startAll);
        aPause = act("일시정지 / 계속", "pause", "ctrl P", this::togglePause);
        aStop = act("중지", "stop", "ESCAPE", this::stop);
        aConvertSel = act("선택 항목만 변환", "play", "ctrl shift ENTER", () -> convert(queue.selectedJobs()));
        aRetryFailed = act("실패 항목 다시 시도", "retry", null, this::retryFailed);
        aRemove = act("선택 항목 제거", "trash", "DELETE", () -> remove(queue.selectedJobs()));
        aClearDone = act("완료 항목 제거", "check", null, this::clearDone);
        aClearAll = act("큐 비우기", "trash", null, this::clearAll);
        aOpenResult = act("결과 파일 열기", "sheet", null, this::openSelectedResult);
        aOpenFolder = act("결과 폴더 열기", "folder-open", "ctrl E", this::openResultFolder);
        aSettings = act("설정…", "settings", "ctrl COMMA", this::showSettings);
        aSelectAll = act("전체 선택", null, "ctrl A", () -> { queue.table().requestFocusInWindow(); queue.table().selectAll(); });
        aFind = act("목록 검색", "search", "ctrl F", () -> { tabs.setSelectedIndex(0); queue.focusSearch(); });
        aHelp = act("도움말", "help", "F1", () -> new HelpDialog(this).setVisible(true));
        aAbout = act("정보…", "info", null, this::showAbout);

        setJMenuBar(buildMenuBar());
        JPanel root = new JPanel(new BorderLayout());
        root.add(buildToolbar(), BorderLayout.NORTH);

        // 중앙: 탭
        JPanel queueTab = new JPanel(new BorderLayout());
        queueTab.setBorder(Ui.pad(12, 14, 4, 14));
        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, queue, detail);
        split.setResizeWeight(1.0);
        split.setContinuousLayout(true);
        split.setBorder(null);
        split.setDividerSize(Ui.px(12));
        queueTab.add(split, BorderLayout.CENTER);
        queueTab.add(buildFooter(), BorderLayout.SOUTH);
        JPanel histTab = new JPanel(new BorderLayout());
        histTab.setBorder(Ui.pad(12, 14, 14, 14));
        histTab.add(history);
        JPanel logTab = new JPanel(new BorderLayout());
        logTab.setBorder(Ui.pad(12, 14, 14, 14));
        logTab.add(log);
        tabs.addTab("변환 큐", Icons.of("list", 16, Icons.MUTED), queueTab);
        tabs.addTab("이력", Icons.of("history", 16, Icons.MUTED), histTab);
        tabs.addTab("로그", Icons.of("terminal", 16, Icons.MUTED), logTab);
        tabs.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_TYPE, FlatClientProperties.TABBED_PANE_TAB_TYPE_UNDERLINED);
        tabs.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_HEIGHT, Ui.px(40));
        tabs.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_INSETS, new Insets(0, Ui.px(18), 0, Ui.px(18)));
        tabs.addChangeListener(e -> { if (tabs.getSelectedIndex() == 1) history.reload(); });
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            getRootPane().registerKeyboardAction(e -> tabs.setSelectedIndex(idx), KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        }
        root.add(tabs, BorderLayout.CENTER);
        root.add(buildStatusBar(), BorderLayout.SOUTH);
        setContentPane(root);

        // 큐 이벤트
        queue.setOnOpen(this::openOutput);
        queue.setPopupFactory(this::buildPopup);
        queue.setOnSelectionChanged(() -> { detail.show(queue.selectedJobs()); updateActions(); });
        queue.setOnFilterChanged(this::syncFilterCards);
        queue.model().addTableModelListener(e -> { statsDirty = true; });
        wireStatCards();
        queue.applySettings(settings);

        // 단축키(메뉴 외)
        getRootPane().registerKeyboardAction(e -> startAll(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);

        // 드래그&드롭 + 오버레이
        installDrop(getRootPane());
        getLayeredPane().add(overlay, JLayeredPane.DRAG_LAYER);
        getLayeredPane().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { overlay.setBounds(0, 0, getLayeredPane().getWidth(), getLayeredPane().getHeight()); }
        });

        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { queue.table().requestFocusInWindow(); }
            @Override public void windowClosing(WindowEvent e) { requestExit(); }
        });
        Theme.addListener(this::onThemeApplied);

        tick = new javax.swing.Timer(100, e -> tick());
        tick.start();
        applyWindowState();
        refreshPresetBox();
        updateAll();
    }

    // ------------------------------------------------------------ 공개 API (스크린샷/CLI 용)

    public QueuePanel queuePanel() { return queue; }
    public DetailPanel detailPanel() { return detail; }
    public JTabbedPane tabs() { return tabs; }
    public HistoryPanel historyPanel() { return history; }
    public LogPanel logPanel() { return log; }
    public Toasts toasts() { return toasts; }
    public Settings settings() { return settings; }

    /** 진행 상태를 흉내 낸다(스크린샷용). */
    public void demoRunning(int done, int total, boolean pausedState) {
        running = true; paused = pausedState;
        sessionTotal.set(total); sessionDone.set(done);
        sessionStart = System.currentTimeMillis() - 14_000;
        updateAll();
    }

    public void demoEmptyProgress() { running = false; updateAll(); }

    // ------------------------------------------------------------ 동작 만들기

    private Action act(String name, String icon, String key, Runnable r) {
        AbstractAction a = new AbstractAction(name, icon == null ? null : Icons.of(icon, 16, Icons.MUTED)) {
            @Override public void actionPerformed(ActionEvent e) { r.run(); }
        };
        if (key != null) a.putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke(key));
        return a;
    }

    private JMenuItem item(Action a) { return new JMenuItem(a); }

    private JMenuBar buildMenuBar() {
        JMenuBar mb = new JMenuBar();
        JMenu file = menu("파일", 'F');
        file.add(item(aAddFiles));
        file.add(item(aAddFolder));
        recentMenu = new JMenu("최근 사용한 폴더");
        file.add(recentMenu);
        file.addSeparator();
        JMenuItem rh = new JMenuItem("변환 리포트 내보내기 (HTML)…");
        rh.addActionListener(e -> exportReport(true));
        JMenuItem rc = new JMenuItem("변환 리포트 내보내기 (CSV)…");
        rc.addActionListener(e -> exportReport(false));
        file.add(rh); file.add(rc);
        file.addSeparator();
        JMenuItem exit = new JMenuItem("끝내기");
        exit.setAccelerator(KeyStroke.getKeyStroke("alt F4"));
        exit.addActionListener(e -> requestExit());
        file.add(exit);
        file.addMenuListener(new javax.swing.event.MenuListener() {
            public void menuSelected(javax.swing.event.MenuEvent e) { rebuildRecent(); }
            public void menuDeselected(javax.swing.event.MenuEvent e) { }
            public void menuCanceled(javax.swing.event.MenuEvent e) { }
        });

        JMenu edit = menu("편집", 'E');
        edit.add(item(aSelectAll));
        edit.add(item(aFind));
        edit.addSeparator();
        edit.add(item(aRemove));
        edit.add(item(aClearDone));
        edit.add(item(aClearAll));

        JMenu view = menu("보기", 'V');
        JMenu themeMenu = new JMenu("테마");
        ButtonGroup tg = new ButtonGroup();
        for (Object[] t : new Object[][]{{"라이트", Settings.ThemeMode.LIGHT}, {"다크", Settings.ThemeMode.DARK}, {"Windows 설정 따라가기", Settings.ThemeMode.AUTO}}) {
            JRadioButtonMenuItem r = new JRadioButtonMenuItem((String) t[0], settings.theme == t[1]);
            r.addActionListener(e -> { settings.theme = (Settings.ThemeMode) t[1]; Theme.apply(settings); settings.save(); });
            tg.add(r); themeMenu.add(r);
        }
        view.add(themeMenu);
        view.addSeparator();
        view.add(menuAction("글자 크게", "ctrl EQUALS", () -> changeFont(10)));
        view.add(menuAction("글자 작게", "ctrl MINUS", () -> changeFont(-10)));
        view.add(menuAction("글자 크기 기본", "ctrl 0", () -> changeFont(0)));
        view.addSeparator();
        miDetail.setSelected(settings.showDetail);
        miDetail.addActionListener(e -> setDetailVisible(miDetail.isSelected()));
        view.add(miDetail);
        miSub.setSelected(settings.includeSubfolders);
        miSub.addActionListener(e -> { settings.includeSubfolders = miSub.isSelected(); settings.save(); });
        view.add(miSub);
        JMenu cols = new JMenu("표시할 열");
        view.add(cols);
        cols.addMenuListener(new javax.swing.event.MenuListener() {
            public void menuSelected(javax.swing.event.MenuEvent e) {
                cols.removeAll();
                for (Component c : queue.columnMenu().getComponents()) if (c instanceof JCheckBoxMenuItem) cols.add(c);
            }
            public void menuDeselected(javax.swing.event.MenuEvent e) { }
            public void menuCanceled(javax.swing.event.MenuEvent e) { }
        });
        view.addSeparator();
        JMenuItem t1 = new JMenuItem("변환 큐 탭"), t2 = new JMenuItem("이력 탭"), t3 = new JMenuItem("로그 탭");
        t1.setAccelerator(KeyStroke.getKeyStroke("ctrl 1")); t2.setAccelerator(KeyStroke.getKeyStroke("ctrl 2")); t3.setAccelerator(KeyStroke.getKeyStroke("ctrl 3"));
        t1.addActionListener(e -> tabs.setSelectedIndex(0)); t2.addActionListener(e -> tabs.setSelectedIndex(1)); t3.addActionListener(e -> tabs.setSelectedIndex(2));
        view.add(t1); view.add(t2); view.add(t3);

        JMenu tools = menu("도구", 'T');
        tools.add(item(aStart));
        tools.add(item(aConvertSel));
        tools.add(item(aPause));
        tools.add(item(aStop));
        tools.add(item(aRetryFailed));
        tools.addSeparator();
        tools.add(item(aOpenResult));
        tools.add(item(aOpenFolder));
        tools.addSeparator();
        presetMenu = new JMenu("변환 프리셋");
        tools.add(presetMenu);
        presetMenu.addMenuListener(new javax.swing.event.MenuListener() {
            public void menuSelected(javax.swing.event.MenuEvent e) { rebuildPresetMenu(); }
            public void menuDeselected(javax.swing.event.MenuEvent e) { }
            public void menuCanceled(javax.swing.event.MenuEvent e) { }
        });
        JMenuItem logs = new JMenuItem("로그 폴더 열기");
        logs.addActionListener(e -> { try { Platform.openFolder(AppLog.dir().toFile()); } catch (Exception ex) { toast(ex.getMessage(), true); } });
        tools.add(logs);
        tools.addSeparator();
        tools.add(item(aSettings));

        JMenu help = menu("도움말", 'H');
        help.add(item(aHelp));
        JMenuItem onb = new JMenuItem("시작 안내 보기");
        onb.addActionListener(e -> new OnboardingDialog(this, settings).setVisible(true));
        help.add(onb);
        JMenuItem diag = new JMenuItem("진단 정보 복사");
        diag.addActionListener(e -> { Platform.copy(Diagnostics.text(settings, queueSummary())); toast("진단 정보를 클립보드에 복사했습니다", false); });
        help.add(diag);
        JMenuItem upd = new JMenuItem("업데이트 확인…");
        upd.addActionListener(e -> checkForUpdates(true));
        help.add(upd);
        help.addSeparator();
        help.add(item(aAbout));

        mb.add(file); mb.add(edit); mb.add(view); mb.add(tools); mb.add(help);
        return mb;
    }

    private JMenu menu(String name, char mn) {
        JMenu m = new JMenu(name + "(" + mn + ")");
        m.setMnemonic(mn);
        return m;
    }

    private JMenuItem menuAction(String text, String key, Runnable r) {
        JMenuItem i = new JMenuItem(text);
        i.setAccelerator(KeyStroke.getKeyStroke(key));
        i.addActionListener(e -> r.run());
        return i;
    }

    private void rebuildRecent() {
        recentMenu.removeAll();
        if (settings.recentDirs.isEmpty()) {
            JMenuItem none = new JMenuItem("(없음)");
            none.setEnabled(false);
            recentMenu.add(none);
            return;
        }
        for (String d : settings.recentDirs) {
            JMenuItem it = new JMenuItem(d);
            it.addActionListener(e -> addPaths(List.of(new File(d))));
            recentMenu.add(it);
        }
        recentMenu.addSeparator();
        JMenuItem clr = new JMenuItem("목록 지우기");
        clr.addActionListener(e -> { settings.recentDirs.clear(); settings.save(); });
        recentMenu.add(clr);
    }

    private void rebuildPresetMenu() {
        presetMenu.removeAll();
        String cur = Presets.match(settings.options);
        for (String n : Presets.names()) {
            JRadioButtonMenuItem r = new JRadioButtonMenuItem(n, n.equals(cur));
            r.addActionListener(e -> applyPreset(n));
            presetMenu.add(r);
        }
        presetMenu.addSeparator();
        JMenuItem more = new JMenuItem("프리셋 관리…");
        more.addActionListener(e -> showSettings());
        presetMenu.add(more);
    }

    private JComponent buildToolbar() {
        Bar bar = new Bar(new BorderLayout(), false, true);
        bar.setBorder(Ui.pad(6, 10, 6, 10));
        JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, Ui.px(2), 0));
        left.add(bind(Ui.tool("파일 추가", Icons.of("file-plus", 18, Icons.ACCENT), "HWP 파일 추가 (Ctrl+O)"), aAddFiles));
        left.add(bind(Ui.tool("폴더 추가", Icons.of("folder-plus", 18, Icons.ACCENT), "폴더 안의 HWP 모두 추가 (Ctrl+Shift+O)"), aAddFolder));
        left.add(Ui.hgap(6)); left.add(Ui.vsep()); left.add(Ui.hgap(6));
        left.add(bind(Ui.tool("변환 시작", Icons.of("play", 18, Icons.SUCCESS), "변환 시작 (F5)"), aStart));
        left.add(bind(Ui.tool("일시정지", Icons.of("pause", 18, Icons.MUTED), "일시정지 / 계속 (Ctrl+P)"), aPause));
        left.add(bind(Ui.tool("중지", Icons.of("stop", 18, Icons.DANGER), "중지 (Esc) — 진행 중인 파일은 마무리합니다"), aStop));
        left.add(Ui.hgap(6)); left.add(Ui.vsep()); left.add(Ui.hgap(6));
        left.add(bind(Ui.tool("결과 폴더", Icons.of("folder-open", 18, Icons.MUTED), "결과 폴더 열기 (Ctrl+E)"), aOpenFolder));
        left.add(bind(Ui.tool("설정", Icons.of("settings", 18, Icons.MUTED), "설정 (Ctrl+,)"), aSettings));
        bar.add(left, BorderLayout.WEST);

        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), 0));
        right.add(Ui.muted("프리셋"));
        presetBox.setPreferredSize(new Dimension(Ui.px(190), Ui.px(32)));
        presetBox.setToolTipText("변환 옵션 프리셋 — 다음 변환부터 적용됩니다");
        presetBox.addActionListener(e -> {
            if (presetUpdating) return;
            String n = (String) presetBox.getSelectedItem();
            if (n != null && !Presets.CUSTOM.equals(n)) applyPreset(n);
        });
        right.add(presetBox);
        right.add(Ui.hgap(2));
        themeBtn = Ui.iconButton(themeIcon(), "라이트/다크 전환");
        themeBtn.addActionListener(e -> {
            settings.theme = Theme.isDark() ? Settings.ThemeMode.LIGHT : Settings.ThemeMode.DARK;
            Theme.apply(settings);
            settings.save();
        });
        right.add(themeBtn);
        JButton help = Ui.iconButton(Icons.of("help", 18), "도움말 (F1)");
        help.addActionListener(aHelp);
        right.add(help);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private Icon themeIcon() { return Icons.of(Theme.isDark() ? "sun" : "moon", 18); }

    private JButton bind(JButton b, Action a) {
        b.addActionListener(a);
        b.setEnabled(a.isEnabled());
        a.addPropertyChangeListener(e -> { if ("enabled".equals(e.getPropertyName())) b.setEnabled(a.isEnabled()); });
        return b;
    }

    private JComponent buildFooter() {
        JPanel footer = Ui.transparent(new BorderLayout(0, Ui.px(10)));
        footer.setBorder(Ui.pad(10, 0, 8, 0));
        JPanel cards = Ui.transparent(new GridLayout(1, 5, Ui.px(10), 0));
        cards.add(cTotal); cards.add(cWait); cards.add(cDone); cards.add(cNone); cards.add(cFail);
        footer.add(cards, BorderLayout.NORTH);

        Card pc = new Card(new BorderLayout(Ui.px(16), 0));
        pc.setBorder(Ui.pad(12, 16, 12, 16));
        JPanel mid = Ui.transparent(new BorderLayout(0, Ui.px(6)));
        JPanel texts = Ui.transparent(new BorderLayout());
        texts.add(progressText, BorderLayout.WEST);
        texts.add(progressSub, BorderLayout.EAST);
        mid.add(texts, BorderLayout.NORTH);
        progress.setStringPainted(false);
        progress.setPreferredSize(new Dimension(Ui.px(100), Ui.px(8)));
        JPanel barWrap = Ui.transparent(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1;
        barWrap.add(progress, c);
        mid.add(barWrap, BorderLayout.CENTER);
        pc.add(mid, BorderLayout.CENTER);
        JPanel btns = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, Ui.px(8), 0));
        btns.add(pauseBtn); btns.add(stopBtn); btns.add(startBtn);
        pc.add(btns, BorderLayout.EAST);
        footer.add(pc, BorderLayout.CENTER);
        startBtn.addActionListener(e -> startAll());
        pauseBtn.addActionListener(e -> togglePause());
        stopBtn.addActionListener(e -> stop());
        startBtn.setToolTipText("변환 시작 (F5 / Ctrl+Enter)");
        return footer;
    }

    private JComponent buildStatusBar() {
        Bar bar = new Bar(new BorderLayout(Ui.px(16), 0), true, false);
        bar.setBorder(Ui.pad(5, 14, 5, 14));
        outLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        outLabel.setToolTipText("클릭하면 출력 폴더를 엽니다");
        outLabel.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openOutputDir(); }
        });
        outLabel.setFont(Theme.font(-1, Font.PLAIN));
        bar.add(outLabel, BorderLayout.WEST);
        bar.add(statusMsg, BorderLayout.CENTER);
        bar.add(statusRight, BorderLayout.EAST);
        return bar;
    }

    private void wireStatCards() {
        cTotal.setOnClick(() -> queue.setFilter(QueuePanel.Filter.ALL));
        cWait.setOnClick(() -> toggleFilter(QueuePanel.Filter.WAITING));
        cDone.setOnClick(() -> toggleFilter(QueuePanel.Filter.DONE));
        cNone.setOnClick(() -> toggleFilter(QueuePanel.Filter.NO_TABLE));
        cFail.setOnClick(() -> toggleFilter(QueuePanel.Filter.FAILED));
        cTotal.setToolTipText("전체 보기");
        cWait.setToolTipText("클릭하면 대기·변환 중인 항목만 표시");
        cDone.setToolTipText("클릭하면 완료 항목만 표시");
        cNone.setToolTipText("클릭하면 ‘표 없음’ 항목만 표시");
        cFail.setToolTipText("클릭하면 실패 항목만 표시");
        syncFilterCards();
    }

    private void toggleFilter(QueuePanel.Filter f) {
        queue.setFilter(queue.filter() == f ? QueuePanel.Filter.ALL : f);
    }

    private void syncFilterCards() {
        QueuePanel.Filter f = queue.filter();
        cTotal.setSelected(f == QueuePanel.Filter.ALL);
        cWait.setSelected(f == QueuePanel.Filter.WAITING);
        cDone.setSelected(f == QueuePanel.Filter.DONE);
        cNone.setSelected(f == QueuePanel.Filter.NO_TABLE);
        cFail.setSelected(f == QueuePanel.Filter.FAILED);
    }

    // ------------------------------------------------------------ 창 상태

    private void applyWindowState() {
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w = Math.min(Math.max(settings.winW, Ui.px(980)), screen.width);
        int h = Math.min(Math.max(settings.winH, Ui.px(620)), screen.height);
        setSize(w, h);
        boolean ok = false;
        if (settings.winX != Integer.MIN_VALUE) {
            Rectangle r = new Rectangle(settings.winX, settings.winY, w, h);
            for (GraphicsDevice d : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
                Rectangle inter = d.getDefaultConfiguration().getBounds().intersection(r);
                if (inter.width > 200 && inter.height > 100) ok = true;
            }
            if (ok) setLocation(settings.winX, settings.winY);
        }
        if (!ok) setLocationRelativeTo(null);
        if (settings.winMaximized) setExtendedState(MAXIMIZED_BOTH);
        setDetailVisible(settings.showDetail);
        int dw = settings.splitPos > 200 ? settings.splitPos : Ui.px(360);
        SwingUtilities.invokeLater(() -> split.setDividerLocation(Math.max(200, split.getWidth() - dw - split.getDividerSize())));
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { if (!split.isShowing()) return; }
        });
    }

    private void storeWindowState() {
        boolean max = (getExtendedState() & MAXIMIZED_BOTH) == MAXIMIZED_BOTH;
        settings.winMaximized = max;
        if (!max) {
            settings.winX = getX(); settings.winY = getY(); settings.winW = getWidth(); settings.winH = getHeight();
        }
        if (detail.isVisible() && split.getWidth() > 0) settings.splitPos = split.getWidth() - split.getDividerLocation() - split.getDividerSize();
        settings.showDetail = detail.isVisible();
        queue.storeSettings(settings);
        settings.save();
    }

    private void setDetailVisible(boolean v) {
        detail.setVisible(v);
        split.setDividerSize(v ? Ui.px(12) : 0);
        miDetail.setSelected(v);
        split.revalidate();
        if (v) {
            int dw = settings.splitPos > 200 ? settings.splitPos : Ui.px(360);
            SwingUtilities.invokeLater(() -> split.setDividerLocation(Math.max(200, split.getWidth() - dw - split.getDividerSize())));
        }
    }


    // ------------------------------------------------------------ 업데이트
    /** 변환 중인지(업데이트 창이 설치 가능 여부를 판단할 때 사용). */
    public boolean isBusy() { return running; }

    /** 업데이트 적용을 위해 확인 없이 종료한다(설정·창 상태는 저장). */
    public void exitForUpdate() {
        storeWindowState();
        settings.save();
        AppLog.info("앱 종료 (업데이트)");
        dispose();
        System.exit(0);
    }

    /** 시작 시 자동 확인. 설정에서 끄면 아무것도 하지 않는다. 새 버전이 아니면 조용히 끝난다. */
    public void checkForUpdatesOnStart() {
        if (settings.checkUpdates) checkForUpdates(false);
    }

    /** manual=true 면 결과(최신/실패)도 알린다. 네트워크는 백그라운드 스레드에서만 사용. */
    public void checkForUpdates(boolean manual) {
        if (!manual && !UpdateService.isNewer("999", AppInfo.VERSION)) return;   // dev 빌드는 자동 확인 안 함
        Thread t = new Thread(() -> {
            try {
                UpdateService.Release r = UpdateService.fetchLatest();
                SwingUtilities.invokeLater(() -> {
                    if (r == null || !UpdateService.isNewer(r.version(), AppInfo.VERSION)) {
                        if (manual) toast("최신 버전입니다 (" + AppInfo.VERSION + ")", false);
                        return;
                    }
                    if (!manual && r.version().equals(settings.skipVersion)) return;
                    if (!manual && running) { toasts.show(Toasts.Kind.INFO, "새 버전 " + r.version() + " 이 있습니다", "도움말 → 업데이트 확인에서 설치할 수 있습니다."); return; }
                    new UpdateDialog(this, settings, r, this::isBusy, this::exitForUpdate).setVisible(true);
                });
            } catch (Exception e) {
                AppLog.info("업데이트 확인 실패: " + e);
                if (manual) SwingUtilities.invokeLater(() -> toast("업데이트를 확인하지 못했습니다. 인터넷 연결을 확인해 주세요.", true));
            }
        }, "update-check");
        t.setDaemon(true);
        t.start();
    }

    private void requestExit() {
        if (running) {
            int r = JOptionPane.showConfirmDialog(this, "변환이 진행 중입니다. 중지하고 종료할까요?\n(진행 중인 파일은 마무리되지 않을 수 있습니다)", "종료",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r != JOptionPane.OK_OPTION) return;
            if (service != null) service.cancel();
        }
        storeWindowState();
        AppLog.info("앱 종료");
        dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------ 파일 추가

    private void chooseFiles() {
        FileDialog fd = new FileDialog(this, "HWP 파일 선택", FileDialog.LOAD);
        fd.setMultipleMode(true);
        fd.setFile("*.hwp");
        if (!settings.lastDir.isBlank() && new File(settings.lastDir).isDirectory()) fd.setDirectory(settings.lastDir);
        fd.setVisible(true);
        File[] fs = fd.getFiles();
        if (fs == null || fs.length == 0) return;
        File parent = fs[0].getParentFile();
        if (parent != null) { settings.lastDir = parent.getAbsolutePath(); }
        addPaths(List.of(fs));
    }

    private void chooseFolder() {
        JFileChooser fc = new JFileChooser(settings.lastDir.isBlank() ? null : new File(settings.lastDir));
        fc.setDialogTitle("HWP 파일이 있는 폴더 선택");
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        JCheckBox sub = new JCheckBox("하위 폴더 포함", settings.includeSubfolders);
        fc.setAccessory(sub);
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        settings.includeSubfolders = sub.isSelected();
        miSub.setSelected(sub.isSelected());
        File d = fc.getSelectedFile();
        settings.addRecentDir(d.getAbsolutePath());
        settings.save();
        addPaths(List.of(d));
    }

    /** 파일/폴더를 큐에 추가. 폴더는 백그라운드에서 탐색한다. 변환 중이어도 가능. */
    public void addPaths(List<File> paths) {
        final boolean sub = settings.includeSubfolders;
        setStatus("파일을 찾는 중…");
        Thread t = new Thread(() -> {
            List<ConvertJob> found = new ArrayList<>();
            int hwpx = 0, other = 0;
            for (File p : paths) {
                FileKinds.Scan s = FileKinds.scan(p, sub);
                hwpx += s.hwpx;
                if (!p.isDirectory()) other += s.other;
                for (File f : s.hwp) {
                    ConvertJob j = new ConvertJob(f);
                    if (p.isDirectory()) j.baseDir = p;
                    found.add(j);
                }
            }
            final int fx = hwpx, fo = other;
            SwingUtilities.invokeLater(() -> afterScan(found, fx, fo));
        }, "scan");
        t.setDaemon(true);
        t.start();
    }

    private void afterScan(List<ConvertJob> found, int hwpx, int other) {
        int added = queue.model().addAll(found);
        int dup = found.size() - added;
        setStatus(null);
        if (added > 0) {
            AppLog.info("큐에 " + added + "개 추가 (중복 " + dup + ", HWPX " + hwpx + ")");
            tabs.setSelectedIndex(0);
            if (running && service != null) {
                for (ConvertJob j : found) {
                    if (queue.model().indexOf(j) >= 0 && service.add(j)) { sessionTotal.incrementAndGet(); sessionJobs.add(j); }
                }
            }
        }
        List<String> notes = new ArrayList<>();
        if (dup > 0) notes.add("이미 있는 파일 " + dup + "개는 건너뜀");
        if (hwpx > 0) notes.add(".hwpx " + hwpx + "개는 지원하지 않아 건너뜀 (HWP 5.x 만 지원)");
        if (other > 0) notes.add("HWP 가 아닌 파일 " + other + "개는 무시함");
        if (added > 0) {
            toasts.show(Toasts.Kind.SUCCESS, added + "개 파일을 추가했습니다", String.join("\n", notes));
        } else if (hwpx > 0) {
            toasts.show(Toasts.Kind.WARNING, "변환할 수 있는 파일이 없습니다", String.join("\n", notes));
        } else if (dup > 0) {
            toasts.show(Toasts.Kind.INFO, "이미 큐에 있는 파일입니다", dup + "개 건너뜀");
        } else {
            toasts.show(Toasts.Kind.INFO, "추가할 .hwp 파일이 없습니다", String.join("\n", notes));
        }
        updateAll();
    }

    /** 스크린샷/테스트용: 이미 만들어진 ConvertJob 을 그대로 큐에 넣는다. */
    public void addJobs(List<ConvertJob> jobs) {
        queue.model().addAll(jobs);
        updateAll();
    }

    // ------------------------------------------------------------ 변환 제어

    public void startAll() {
        if (running) { if (paused) togglePause(); return; }
        List<ConvertJob> todo = new ArrayList<>();
        for (ConvertJob j : queue.model().jobs()) if (j.status == JobStatus.WAITING) todo.add(j);
        if (todo.isEmpty()) {
            if (queue.model().isEmpty()) {
                toasts.show(Toasts.Kind.INFO, "변환할 HWP 파일이 없습니다", "파일을 끌어다 놓거나 ‘파일 추가’를 누르세요.");
                return;
            }
            int r = JOptionPane.showConfirmDialog(this, "대기 중인 파일이 없습니다.\n큐의 모든 파일을 다시 변환할까요?", "다시 변환", JOptionPane.OK_CANCEL_OPTION);
            if (r != JOptionPane.OK_OPTION) return;
            todo.addAll(queue.model().jobs());
        }
        runJobs(todo);
    }

    @Override public void convert(List<ConvertJob> jobs) {
        if (jobs.isEmpty()) { toasts.show(Toasts.Kind.INFO, "선택한 항목이 없습니다", null); return; }
        runJobs(jobs);
    }

    @Override public void retry(List<ConvertJob> jobs) { runJobs(jobs); }

    private void retryFailed() {
        List<ConvertJob> f = new ArrayList<>();
        for (ConvertJob j : queue.model().jobs()) if (j.status == JobStatus.FAILED) f.add(j);
        if (f.isEmpty()) { toasts.show(Toasts.Kind.INFO, "실패한 항목이 없습니다", null); return; }
        runJobs(f);
    }

    private void runJobs(List<ConvertJob> in) {
        List<ConvertJob> js = new ArrayList<>();
        for (ConvertJob j : in) if (j.status != JobStatus.RUNNING) js.add(j);
        if (js.isEmpty()) return;
        if (running && service != null && !stopping) {
            int n = 0;
            for (ConvertJob j : js) if (service.add(j)) { sessionTotal.incrementAndGet(); sessionJobs.add(j); n++; }
            if (n > 0) toasts.show(Toasts.Kind.INFO, n + "개를 진행 중인 변환에 추가했습니다", null);
            return;
        }
        if (stopping) { toasts.show(Toasts.Kind.INFO, "중지하는 중입니다. 잠시 후 다시 시도하세요.", null); return; }
        if (!outputReady()) return;
        sessionJobs.clear();
        sessionJobs.addAll(js);
        sessionTotal.set(js.size());
        sessionDone.set(0);
        sessionStart = System.currentTimeMillis();
        running = true; paused = false; stopping = false;
        lastResult = "";
        service = new ConvertService(settings, this::onJobEvent);
        AppLog.info("변환 시작: " + js.size() + "개, 동시 " + settings.threads + "개, 프리셋 " + (Presets.match(settings.options) == null ? "사용자 지정" : Presets.match(settings.options)));
        service.start(js, () -> SwingUtilities.invokeLater(this::onAllDone));
        updateAll();
    }

    private boolean outputReady() {
        if (settings.outputSameAsSource) return true;
        File d = new File(settings.outputDir);
        if (d.isDirectory()) return true;
        if (d.exists()) {
            JOptionPane.showMessageDialog(this, "출력 경로가 폴더가 아닙니다:\n" + d + "\n설정에서 출력 폴더를 바꾸세요.", "출력 폴더", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        if (d.mkdirs()) return true;
        JOptionPane.showMessageDialog(this, "출력 폴더를 만들 수 없습니다:\n" + d + "\n설정에서 출력 폴더를 바꾸세요.", "출력 폴더", JOptionPane.WARNING_MESSAGE);
        return false;
    }

    /** 작업 스레드에서 호출됨. */
    private void onJobEvent(ConvertJob j) {
        queue.model().touch(j);
        if (j.isFinished()) {
            sessionDone.incrementAndGet();
            if (j.status != JobStatus.CANCELED) {
                History.append(j);
                if (j.status == JobStatus.FAILED) AppLog.error("실패: " + j.source.getName() + " — " + j.message, null);
                else if (j.status == JobStatus.DONE) AppLog.info("완료: " + j.source.getName() + " → " + (j.output == null ? "" : j.output.getName()) + " (" + j.elapsedMs + "ms)");
                else AppLog.info(j.status.label + ": " + j.source.getName() + " — " + j.message);
                for (String w : j.warnings) AppLog.warn(j.source.getName() + ": " + w);
            }
        }
    }

    private void togglePause() {
        if (!running || service == null || stopping) return;
        if (paused) { service.resume(); paused = false; setStatus("변환을 계속합니다"); }
        else { service.pause(); paused = true; setStatus("일시정지됨 — 진행 중인 파일은 마무리합니다"); }
        updateAll();
    }

    private void stop() {
        if (!running || service == null || stopping) return;
        stopping = true;
        service.cancel();
        toasts.show(Toasts.Kind.INFO, "변환을 중지하는 중입니다", "진행 중인 파일은 끝까지 마치고 나머지는 취소됩니다.");
        updateAll();
    }

    private void onAllDone() {
        queue.flush();
        long ms = System.currentTimeMillis() - sessionStart;
        int done = 0, none = 0, fail = 0, cancel = 0, skip = 0, warn = 0;
        File firstOut = null;
        for (ConvertJob j : sessionJobs) {
            switch (j.status) {
                case DONE -> { done++; if (firstOut == null) firstOut = j.output; }
                case NO_TABLE -> none++;
                case FAILED -> fail++;
                case CANCELED -> cancel++;
                case SKIPPED -> skip++;
                default -> { }
            }
            if (!j.warnings.isEmpty()) warn++;
        }
        boolean wasStopping = stopping;
        running = false; paused = false; stopping = false;
        StringBuilder sb = new StringBuilder();
        sb.append("완료 ").append(done);
        if (none > 0) sb.append(" · 표 없음 ").append(none);
        if (fail > 0) sb.append(" · 실패 ").append(fail);
        if (skip > 0) sb.append(" · 건너뜀 ").append(skip);
        if (cancel > 0) sb.append(" · 취소 ").append(cancel);
        if (warn > 0) sb.append(" · 경고 있는 파일 ").append(warn);
        lastResult = sb + "  (" + Reports.fmtTime(Math.max(ms, 1)) + ")";
        AppLog.info("변환 종료: " + lastResult);
        String title = wasStopping ? "변환을 중지했습니다" : (fail > 0 ? "변환이 끝났습니다 (실패 있음)" : "변환이 끝났습니다");
        Toasts.Kind kind = fail > 0 ? (done == 0 ? Toasts.Kind.ERROR : Toasts.Kind.WARNING) : (done > 0 ? Toasts.Kind.SUCCESS : Toasts.Kind.INFO);
        if (settings.notifyDone) {
            toasts.show(kind, title, sb + "\n소요 " + Reports.fmtTime(Math.max(ms, 1)));
            if (!isActive()) Notifier.show(title, sb.toString());
        }
        if (settings.notifySound) Platform.beep();
        if (settings.openFolderWhenDone && firstOut != null) {
            try { Platform.reveal(firstOut); } catch (Exception ex) { AppLog.warn("결과 폴더 열기 실패: " + ex.getMessage()); }
        }
        history.reload();
        updateAll();
    }

    // ------------------------------------------------------------ 큐 관리

    @Override public void remove(List<ConvertJob> jobs) {
        List<ConvertJob> rm = new ArrayList<>();
        int blocked = 0;
        for (ConvertJob j : jobs) {
            if (j.status == JobStatus.RUNNING) { blocked++; continue; }
            if (running && j.status == JobStatus.WAITING) j.status = JobStatus.CANCELED; // 서비스가 건너뛰도록
            rm.add(j);
        }
        queue.model().remove(rm);
        if (blocked > 0) toasts.show(Toasts.Kind.INFO, "변환 중인 " + blocked + "개는 제거하지 않았습니다", null);
        updateAll();
    }

    private void clearDone() {
        List<ConvertJob> rm = new ArrayList<>();
        for (ConvertJob j : queue.model().jobs()) if (j.status == JobStatus.DONE) rm.add(j);
        if (rm.isEmpty()) { toasts.show(Toasts.Kind.INFO, "완료된 항목이 없습니다", null); return; }
        queue.model().remove(rm);
        toasts.show(Toasts.Kind.INFO, "완료된 " + rm.size() + "개를 큐에서 제거했습니다", "결과 파일은 그대로 있습니다.");
        updateAll();
    }

    private void clearAll() {
        if (queue.model().isEmpty()) return;
        if (running) { toasts.show(Toasts.Kind.INFO, "변환 중에는 비울 수 없습니다", "먼저 중지하세요."); return; }
        int r = JOptionPane.showConfirmDialog(this, "큐의 " + queue.model().getRowCount() + "개 항목을 모두 제거할까요?\n(파일은 삭제되지 않습니다)", "큐 비우기",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        queue.model().clear();
        updateAll();
    }

    // ------------------------------------------------------------ 결과 열기

    private void openSelectedResult() {
        List<ConvertJob> s = queue.selectedJobs();
        if (s.isEmpty()) { toasts.show(Toasts.Kind.INFO, "항목을 선택하세요", null); return; }
        openOutput(s.get(0));
    }

    @Override public void openOutput(ConvertJob j) {
        if (j.output == null || !j.output.exists()) {
            toasts.show(Toasts.Kind.INFO, j.status == JobStatus.DONE ? "결과 파일을 찾을 수 없습니다" : "아직 열 수 있는 결과가 없습니다",
                    j.status == JobStatus.DONE ? "삭제되었거나 옮겨졌을 수 있습니다." : "변환이 완료된 항목만 열 수 있습니다.");
            return;
        }
        try { Platform.open(j.output); } catch (Exception ex) { fail("결과 파일을 열 수 없습니다", ex); }
    }

    @Override public void revealOutput(ConvertJob j) {
        if (j.output == null) { toasts.show(Toasts.Kind.INFO, "아직 결과 파일이 없습니다", null); return; }
        try { Platform.reveal(j.output); } catch (Exception ex) { fail("폴더를 열 수 없습니다", ex); }
    }

    @Override public void openSource(ConvertJob j) {
        try { Platform.open(j.source); } catch (Exception ex) { fail("원본을 열 수 없습니다 (한글이 설치되어 있어야 합니다)", ex); }
    }

    @Override public void revealSource(ConvertJob j) {
        try { Platform.reveal(j.source); } catch (Exception ex) { fail("폴더를 열 수 없습니다", ex); }
    }

    @Override public void copyOutputPath(ConvertJob j) {
        if (j.output == null) return;
        Platform.copy(j.output.getAbsolutePath());
        toasts.show(Toasts.Kind.INFO, "결과 경로를 복사했습니다", null);
    }

    @Override public void copySourcePath(ConvertJob j) {
        Platform.copy(j.source.getAbsolutePath());
        toasts.show(Toasts.Kind.INFO, "원본 경로를 복사했습니다", null);
    }

    private void fail(String msg, Exception ex) {
        AppLog.warn(msg + ": " + ex.getMessage());
        toasts.show(Toasts.Kind.ERROR, msg, ex.getMessage());
    }

    @Override public void toast(String msg, boolean error) {
        toasts.show(error ? Toasts.Kind.ERROR : Toasts.Kind.INFO, msg, null);
    }

    private void openResultFolder() {
        List<ConvertJob> s = queue.selectedJobs();
        for (ConvertJob j : s) if (j.output != null) { revealOutput(j); return; }
        openOutputDir();
    }

    private void openOutputDir() {
        try {
            if (settings.outputSameAsSource) {
                ConvertJob last = null;
                for (ConvertJob j : queue.model().jobs()) if (j.output != null) last = j;
                if (last == null) { toasts.show(Toasts.Kind.INFO, "결과가 아직 없습니다", "출력 위치가 ‘원본과 같은 폴더’입니다."); return; }
                Platform.reveal(last.output);
            } else Platform.openFolder(new File(settings.outputDir));
        } catch (Exception ex) { fail("폴더를 열 수 없습니다", ex); }
    }

    private void exportReport(boolean html) {
        if (queue.model().isEmpty()) { toasts.show(Toasts.Kind.INFO, "내보낼 항목이 없습니다", null); return; }
        JFileChooser fc = new JFileChooser(settings.lastDir.isBlank() ? null : new File(settings.lastDir));
        fc.setSelectedFile(new File(html ? "변환리포트.html" : "변환리포트.csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        try {
            if (html) Reports.exportHtml(queue.model().jobs(), f.toPath()); else Reports.exportCsv(queue.model().jobs(), f.toPath());
            toasts.show(Toasts.Kind.SUCCESS, "리포트를 저장했습니다", f.getName());
            if (html) Platform.open(f);
        } catch (Exception ex) { fail("리포트를 저장하지 못했습니다", ex); }
    }

    // ------------------------------------------------------------ 우클릭 메뉴

    private JPopupMenu buildPopup() {
        List<ConvertJob> sel = queue.selectedJobs();
        JPopupMenu m = new JPopupMenu();
        if (sel.isEmpty()) {
            m.add(item(aAddFiles)); m.add(item(aAddFolder)); m.addSeparator(); m.add(item(aSelectAll));
            return m;
        }
        ConvertJob j = sel.get(0);
        boolean one = sel.size() == 1;
        boolean hasOut = j.output != null && j.output.exists();
        JMenuItem open = new JMenuItem("결과 파일 열기");
        open.setIcon(Icons.of("sheet", 16));
        open.setEnabled(one && hasOut);
        open.addActionListener(e -> openOutput(j));
        JMenuItem rev = new JMenuItem("폴더에서 보기");
        rev.setIcon(Icons.of("folder-open", 16));
        rev.setEnabled(one && hasOut);
        rev.addActionListener(e -> revealOutput(j));
        JMenuItem src = new JMenuItem("원본 열기");
        src.setIcon(Icons.of("doc", 16));
        src.setEnabled(one);
        src.addActionListener(e -> openSource(j));
        JMenuItem srcDir = new JMenuItem("원본 폴더 열기");
        srcDir.setEnabled(one);
        srcDir.addActionListener(e -> revealSource(j));
        m.add(open); m.add(rev); m.addSeparator(); m.add(src); m.add(srcDir); m.addSeparator();
        JMenu copy = new JMenu("경로 복사");
        copy.setIcon(Icons.of("copy", 16));
        JMenuItem c1 = new JMenuItem("결과 경로"), c2 = new JMenuItem("원본 경로");
        c1.setEnabled(one && j.output != null);
        c1.addActionListener(e -> copyOutputPath(j));
        c2.setEnabled(one);
        c2.addActionListener(e -> copySourcePath(j));
        copy.add(c1); copy.add(c2);
        m.add(copy);
        m.addSeparator();
        boolean anyRunning = false, anyFailed = false;
        for (ConvertJob x : sel) { if (x.status == JobStatus.RUNNING) anyRunning = true; if (x.status == JobStatus.FAILED) anyFailed = true; }
        JMenuItem conv = new JMenuItem(sel.size() > 1 ? "선택한 " + sel.size() + "개 변환" : "이 파일 변환");
        conv.setIcon(Icons.of("play", 16));
        conv.setEnabled(!anyRunning);
        conv.addActionListener(e -> convert(sel));
        m.add(conv);
        if (anyFailed) {
            JMenuItem re = new JMenuItem("다시 시도");
            re.setIcon(Icons.of("retry", 16));
            re.addActionListener(e -> retry(sel));
            m.add(re);
        }
        JMenuItem rm = new JMenuItem(sel.size() > 1 ? "선택한 " + sel.size() + "개 큐에서 제거" : "큐에서 제거");
        rm.setIcon(Icons.of("trash", 16));
        rm.setAccelerator(KeyStroke.getKeyStroke("DELETE"));
        rm.setEnabled(!anyRunning);
        rm.addActionListener(e -> remove(sel));
        m.add(rm);
        return m;
    }

    // ------------------------------------------------------------ 설정/프리셋/테마

    private void showSettings() {
        if (running && !stopping) {
            toasts.show(Toasts.Kind.INFO, "변환 중에 바꾼 설정은 다음 변환부터 적용됩니다", null);
        }
        new SettingsDialog(this, settings, this::onSettingsApplied).setVisible(true);
    }

    private void onSettingsApplied() {
        Theme.apply(settings);
        miSub.setSelected(settings.includeSubfolders);
        refreshPresetBox();
        updateAll();
        toasts.show(Toasts.Kind.SUCCESS, "설정을 저장했습니다", null);
    }

    private void applyPreset(String name) {
        var o = Presets.all().get(name);
        if (o == null) return;
        Presets.apply(o, settings.options);
        settings.activePreset = name;
        settings.save();
        refreshPresetBox();
        updateAll();
        toasts.show(Toasts.Kind.INFO, "프리셋 ‘" + name + "’ 적용", "다음 변환부터 반영됩니다.");
    }

    private void refreshPresetBox() {
        presetUpdating = true;
        presetBox.removeAllItems();
        for (String n : Presets.names()) presetBox.addItem(n);
        presetBox.addItem(Presets.CUSTOM);
        String m = Presets.match(settings.options);
        presetBox.setSelectedItem(m == null ? Presets.CUSTOM : m);
        presetUpdating = false;
    }

    private void changeFont(int delta) {
        int v = delta == 0 ? 100 : Math.max(90, Math.min(140, settings.fontScale + delta));
        if (v == settings.fontScale) return;
        settings.fontScale = v;
        Theme.apply(settings);
        settings.save();
        toasts.show(Toasts.Kind.INFO, "글자 크기 " + v + "%", null);
    }

    private void onThemeApplied() {
        if (themeBtn != null) themeBtn.setIcon(themeIcon());
        queue.table().getTableHeader().repaint();
        detail.show(queue.selectedJobs());
        tick.restart();
        SwingUtilities.invokeLater(() -> {
            split.setDividerSize(detail.isVisible() ? Ui.px(12) : 0);
            revalidate(); repaint();
        });
    }

    private void showAbout() { new AboutDialog(this, settings, this::queueSummary).setVisible(true); }

    private String queueSummary() {
        QueueModel m = queue.model();
        return "전체 " + m.getRowCount() + ", 대기 " + m.count(JobStatus.WAITING) + ", 완료 " + m.count(JobStatus.DONE) + ", 표 없음 "
                + m.count(JobStatus.NO_TABLE) + ", 실패 " + m.count(JobStatus.FAILED) + (lastResult.isEmpty() ? "" : "\n마지막 결과: " + lastResult);
    }

    // ------------------------------------------------------------ 갱신

    private void setStatus(String msg) { statusMsg.setText(msg == null ? (running ? "변환 중…" : "준비됨") : msg); }

    private void tick() {
        boolean changed = queue.flush();
        if (changed) { statsDirty = true; detail.refresh(); }
        if (running || changed || statsDirty) updateAll();
    }

    private void updateAll() {
        QueueModel m = queue.model();
        int total = 0, wait = 0, done = 0, none = 0, fail = 0;
        for (ConvertJob j : m.jobs()) {
            total++;
            switch (j.status) {
                case WAITING, RUNNING -> wait++;
                case DONE -> done++;
                case NO_TABLE -> none++;
                case FAILED -> fail++;
                default -> { }
            }
        }
        statsDirty = false;
        cTotal.setValue(total); cWait.setValue(wait); cDone.setValue(done); cNone.setValue(none); cFail.setValue(fail);

        int st = sessionTotal.get(), sd = Math.min(sessionDone.get(), st);
        if (running) {
            progress.setValue(st == 0 ? 0 : sd * 1000 / st);
            progressText.setText(stopping ? "중지하는 중…  " + sd + " / " + st : (paused ? "일시정지됨  " + sd + " / " + st : "변환 중  " + sd + " / " + st));
            long el = System.currentTimeMillis() - sessionStart;
            String eta = "";
            if (sd > 0 && sd < st && !paused) eta = "남은 시간 약 " + Reports.fmtTime(Math.max(1000, el * (st - sd) / sd)) + "  ·  ";
            progressSub.setText(eta + "경과 " + Reports.fmtTime(Math.max(el, 1)));
        } else {
            if (!lastResult.isEmpty() && sessionTotal.get() > 0) {
                progress.setValue(1000);
                progressText.setText("마지막 변환 결과");
                progressSub.setText(lastResult);
            } else {
                progress.setValue(0);
                progressText.setText(total == 0 ? "대기 중" : (wait > 0 ? wait + "개 변환 대기 중" : "모든 항목 처리됨"));
                progressSub.setText(total == 0 ? "HWP 파일이나 폴더를 끌어다 놓으세요" : "‘변환 시작’(F5)을 누르세요");
            }
        }
        startBtn.setText(running && paused ? "계속" : (running ? "변환 중…" : "변환 시작"));
        updateActions();
        String outHtml = "<html><span style='color:" + Theme.hex(Theme.muted()) + "'>출력 폴더:</span> <span style='font-family:" + Theme.pathFamily() + "; color:" + Theme.hex(Theme.accent()) + "'>"
                + esc(settings.outputSameAsSource ? "원본과 같은 폴더" : settings.outputDir) + "</span></html>";
        if (!outHtml.equals(lastOutHtml)) { lastOutHtml = outHtml; outLabel.setText(outHtml); }
        String preset = Presets.match(settings.options);
        statusRight.setText("동시 처리 " + settings.threads + "개  ·  프리셋: " + (preset == null ? Presets.CUSTOM : preset));
        if (!running && statusMsg.getText().equals("변환 중…")) statusMsg.setText("준비됨");
        setTitle((running ? "(" + sd + "/" + st + ") " : "") + AppInfo.NAME);
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;"); }

    private void updateActions() {
        boolean has = !queue.model().isEmpty();
        List<ConvertJob> sel = queue.selectedJobs();
        aStart.setEnabled(has && !(running && !paused));
        aPause.setEnabled(running && !stopping);
        aStop.setEnabled(running && !stopping);
        aConvertSel.setEnabled(!sel.isEmpty());
        aRetryFailed.setEnabled(queue.model().count(JobStatus.FAILED) > 0);
        aRemove.setEnabled(!sel.isEmpty());
        aClearDone.setEnabled(queue.model().count(JobStatus.DONE) > 0);
        aClearAll.setEnabled(has && !running);
        startBtn.setEnabled(has && !(running && !paused));
        pauseBtn.setEnabled(running && !paused && !stopping);
        stopBtn.setEnabled(running && !stopping);
        pauseBtn.setVisible(running);
        stopBtn.setVisible(running);
    }

    // ------------------------------------------------------------ 드래그 앤 드롭

    private void installDrop(Container c) {
        TransferHandler h = new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) {
                boolean ok = s.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
                if (ok) overlay.arm();
                return ok;
            }

            @Override @SuppressWarnings("unchecked") public boolean importData(TransferSupport s) {
                overlay.disarm();
                try {
                    List<File> files = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    addPaths(files);
                    for (File f : files) if (f.isDirectory()) { settings.addRecentDir(f.getAbsolutePath()); }
                    return true;
                } catch (Exception ex) { return false; }
            }
        };
        setHandler(c, h);
    }

    private void setHandler(Component c, TransferHandler h) {
        if (c instanceof JComponent jc && !(c instanceof JTextComponent)) jc.setTransferHandler(h);
        if (c instanceof Container ct) for (Component k : ct.getComponents()) setHandler(k, h);
    }

    /** 끌어오는 동안 창 전체에 보이는 안내 막. */
    private final class DropOverlay extends JComponent {
        private boolean on;
        private final javax.swing.Timer off = new javax.swing.Timer(350, e -> disarm());

        DropOverlay() { setOpaque(false); off.setRepeats(false); setVisible(false); }

        void arm() {
            if (!on) { on = true; setVisible(true); queue.dropZone().setHighlight(true); }
            off.restart();
        }

        void disarm() { on = false; setVisible(false); queue.dropZone().setHighlight(false); off.stop(); }

        @Override public boolean contains(int x, int y) { return false; }

        @Override protected void paintComponent(Graphics g0) {
            if (!on) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Theme.alpha(Theme.accent(), 28));
            g.fillRect(0, 0, getWidth(), getHeight());
            int m = Ui.px(10);
            g.setColor(Theme.accent());
            float s = UIScale.scale(2.5f);
            g.setStroke(new BasicStroke(s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{s * 4, s * 3}, 0));
            g.drawRoundRect(m, m, getWidth() - 2 * m, getHeight() - 2 * m, Ui.px(16), Ui.px(16));
            String t = "여기에 놓으면 큐에 추가됩니다";
            g.setFont(Theme.font(5, Font.BOLD));
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(t) + Ui.px(48), h = fm.getHeight() + Ui.px(24);
            int x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
            g.setColor(Theme.accent());
            g.fillRoundRect(x, y, w, h, h, h);
            g.setColor(Theme.isDark() ? new Color(0x10151C) : Color.WHITE);
            g.drawString(t, x + Ui.px(24), y + Ui.px(12) + fm.getAscent());
            g.dispose();
        }
    }
}
