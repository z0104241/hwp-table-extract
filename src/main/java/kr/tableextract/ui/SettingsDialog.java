package kr.tableextract.ui;

import kr.tableextract.config.Settings;

import javax.swing.*;
import java.awt.*;

public class SettingsDialog extends JDialog {
    public SettingsDialog(Frame owner, Settings s) {
        super(owner, "설정", true);
        JRadioButton same = new JRadioButton("원본 HWP와 같은 폴더", s.outputSameAsSource);
        JRadioButton custom = new JRadioButton("지정 폴더 (기본: 다운로드 폴더)", !s.outputSameAsSource);
        ButtonGroup g = new ButtonGroup(); g.add(same); g.add(custom);
        JTextField dir = new JTextField(s.outputDir, 28);
        JButton browse = new JButton("찾아보기");
        browse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(dir.getText().isBlank() ? null : new java.io.File(dir.getText()));
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                dir.setText(fc.getSelectedFile().getAbsolutePath());
                custom.setSelected(true);
            }
        });
        JComboBox<String> conflict = new JComboBox<>(new String[]{"번호 붙이기 (파일 (1).xlsx)", "덮어쓰기"});
        conflict.setSelectedIndex(s.conflict == Settings.Conflict.NUMBER ? 0 : 1);
        JSpinner threads = new JSpinner(new SpinnerNumberModel(s.threads, 1, 8, 1));

        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4); c.anchor = GridBagConstraints.WEST; c.gridx = 0; c.gridy = 0;
        p.add(new JLabel("출력 위치"), c);
        c.gridx = 1; c.gridwidth = 2; p.add(same, c);
        c.gridy++; p.add(custom, c);
        c.gridy++; c.gridwidth = 1; p.add(dir, c); c.gridx = 2; p.add(browse, c);
        c.gridx = 0; c.gridy++; p.add(new JLabel("파일명 충돌"), c);
        c.gridx = 1; c.gridwidth = 2; p.add(conflict, c);
        c.gridx = 0; c.gridy++; c.gridwidth = 1; p.add(new JLabel("동시 처리 수"), c);
        c.gridx = 1; p.add(threads, c);

        JButton ok = new JButton("저장"), cancel = new JButton("취소");
        ok.addActionListener(e -> {
            s.outputSameAsSource = same.isSelected();
            s.outputDir = dir.getText().trim();
            s.conflict = conflict.getSelectedIndex() == 0 ? Settings.Conflict.NUMBER : Settings.Conflict.OVERWRITE;
            s.threads = (Integer) threads.getValue();
            s.save();
            dispose();
        });
        cancel.addActionListener(e -> dispose());
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        b.add(ok); b.add(cancel);
        add(p, BorderLayout.CENTER); add(b, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }
}
