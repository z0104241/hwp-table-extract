package kr.tableextract.ui.components;

import com.formdev.flatlaf.util.UIScale;
import kr.tableextract.ui.theme.Icons;
import kr.tableextract.ui.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** 빈 상태 화면: 점선 드롭존 + 안내 + 주 행동 버튼. */
public class DropZone extends JPanel {
    private boolean highlight;

    public DropZone(Runnable addFiles, Runnable addFolder) {
        super(new GridBagLayout());
        setOpaque(false);
        JPanel col = Ui.transparent(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.insets = new Insets(0, 0, Ui.px(16), 0);
        col.add(new IconBadge(), c);
        c.gridy++; c.insets = new Insets(0, 0, Ui.px(6), 0);
        col.add(Ui.title("HWP 파일을 여기에 끌어다 놓으세요"), c);
        c.gridy++; c.insets = new Insets(0, 0, Ui.px(20), 0);
        col.add(Ui.muted("파일 여러 개, 또는 폴더를 통째로 놓을 수 있습니다. 폴더 안의 .hwp 를 모두 찾아 큐에 넣습니다."), c);
        JPanel btns = Ui.transparent(new FlowLayout(FlowLayout.CENTER, Ui.px(10), 0));
        JButton f = Ui.primary("파일 추가", Icons.of("file-plus", 18, Icons.ON_ACCENT));
        JButton d = Ui.secondary("폴더 추가", Icons.of("folder-plus", 18, Icons.TEXT));
        f.addActionListener(e -> addFiles.run());
        d.addActionListener(e -> addFolder.run());
        btns.add(f); btns.add(d);
        c.gridy++; c.insets = new Insets(0, 0, Ui.px(18), 0);
        col.add(btns, c);
        c.gridy++; c.insets = new Insets(0, 0, 0, 0);
        col.add(Ui.faint("지원 형식: HWP 5.x (.hwp)   ·   Ctrl+O 파일 추가   ·   Ctrl+Shift+O 폴더 추가"), c);
        add(col);
    }

    public void setHighlight(boolean h) { if (h != highlight) { highlight = h; repaint(); } }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int m = UIScale.scale(18);
        RoundRectangle2D r = new RoundRectangle2D.Float(m, m, getWidth() - 2 * m, getHeight() - 2 * m, UIScale.scale(16), UIScale.scale(16));
        g.setColor(highlight ? Theme.accentSoft() : Theme.alpha(Theme.muted(), Theme.isDark() ? 14 : 10));
        g.fill(r);
        g.setColor(highlight ? Theme.accent() : Theme.alpha(Theme.muted(), 120));
        float s = UIScale.scale(1.6f);
        g.setStroke(new BasicStroke(s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{s * 4, s * 4}, 0f));
        g.draw(r);
        g.dispose();
        super.paintComponent(g0);
    }

    private static final class IconBadge extends JComponent {
        private final Icon icon = Icons.of("upload", 34, Icons.ACCENT);
        @Override public Dimension getPreferredSize() { int s = UIScale.scale(76); return new Dimension(s, s); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.accentSoft());
            g.fill(new Ellipse2D.Float(0, 0, getWidth(), getHeight()));
            icon.paintIcon(this, g, (getWidth() - icon.getIconWidth()) / 2, (getHeight() - icon.getIconHeight()) / 2);
            g.dispose();
        }
    }
}