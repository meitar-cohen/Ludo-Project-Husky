package View;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.io.IOException;
import java.util.function.IntConsumer;
import java.util.Objects;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;

import Controller.QuestionController;
import static Controller.QuestionController.*;

/**
 * חלון עריכת שאלה עצמאי בהתאם לתרשים המחלקות.
 * השמירה מתבצעת דרך הבקר בלבד; התצוגה מקבלת נתונים פשוטים.
 */
public final class QuestionEditorDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final Color NAVY = new Color(18, 27, 61);
    private static final Color BLUE = new Color(75, 110, 248);
    private static final Color MUTED = new Color(111, 125, 153);
    private static final Color FIELD_BORDER = new Color(215, 224, 240);
    private static final Color FIELD_BG = new Color(248, 250, 255);
    private static final Font BODY = new Font("Segoe UI", Font.PLAIN, 14);

    public QuestionEditorDialog(Window owner, String[] existing,
                                QuestionController controller, IntConsumer onSaved) {
        super(owner, existing != null ? "Edit Question #" + existing[ROW_ID]
                : "Add Question", ModalityType.APPLICATION_MODAL);
        Objects.requireNonNull(controller, "Controller required");
        Objects.requireNonNull(onSaved, "Save callback required");
        Integer id = existing == null ? null : Integer.valueOf(existing[ROW_ID]);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);


        JPanel fields = new JPanel();
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        fields.setBackground(Color.WHITE);
        fields.setBorder(new EmptyBorder(12, 24, 6, 24));
        addSection(fields, "01 / QUESTION DETAILS");

        JTextArea questionText = textArea(2);
        addField(fields, "QUESTION", areaScroll(questionText, 60));
        addSection(fields, "02 / ANSWER OPTIONS");

        JTextArea[] answerTexts = new JTextArea[4];
        JPanel answers = new JPanel(new GridLayout(2, 2, 14, 0));
        answers.setOpaque(false);
        for (int i = 0; i < 4; i++) {
            answerTexts[i] = textArea(2);
            JPanel cell = fieldColumn();
            addField(cell, "ANSWER " + (i + 1), areaScroll(answerTexts[i], 58));
            answers.add(cell);
        }
        addRow(fields, answers);

        String[] difficultyOptions = {"easy", "medium", "hard"};
        Color[] difficultyColors = {
                new Color(34, 150, 96),    // ירוק (easy)
                new Color(224, 130, 24),   // כתום (medium)
                new Color(208, 72, 82)     // אדום בהיר לא זרחני (hard)
        };
        Color[] difficultyBg = {
                new Color(226, 247, 236),  // רקע ירוק בהיר
                new Color(255, 243, 224),  // רקע כתום בהיר
                new Color(255, 232, 235)   // רקע אדום בהיר
        };
        JToggleButton[] difficultyButtons = new JToggleButton[difficultyOptions.length];
        JPanel difficultyGroupPanel = difficultyButtonGroup(
                difficultyOptions, difficultyColors, difficultyBg, difficultyButtons, 0);

        String[] correctOptions = {
                "Answer 1 (A)", "Answer 2 (B)",
                "Answer 3 (C)", "Answer 4 (D)"};
        JToggleButton[] correctButtons = new JToggleButton[correctOptions.length];
        JPanel correctGroupPanel = correctAnswerButtonGroup(correctOptions, correctButtons, 0);

        JPanel selections = new JPanel(new GridLayout(1, 2, 14, 0));
        selections.setOpaque(false);
        JPanel difficultyColumn = fieldColumn();
        JPanel correctColumn = fieldColumn();
        addField(difficultyColumn, "DIFFICULTY", difficultyGroupPanel);
        addField(correctColumn, "CORRECT ANSWER", correctGroupPanel);
        selections.add(difficultyColumn);
        selections.add(correctColumn);
        addRow(fields, selections);
        addSection(fields, "03 / COURSE INFORMATION");

        JTextField pattern = new JTextField();
        pattern.setFont(BODY);
        pattern.setForeground(NAVY);
        pattern.setBackground(FIELD_BG);
        pattern.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FIELD_BORDER), new EmptyBorder(7, 10, 7, 10)));
        addField(fields, "ARCHITECTURAL PATTERN", pattern);
        JTextArea coverage = textArea(2);
        JTextArea source = textArea(2);
        JPanel metadata = new JPanel(new GridLayout(1, 2, 14, 0));
        metadata.setOpaque(false);
        JPanel coverageColumn = fieldColumn();
        JPanel sourceColumn = fieldColumn();
        addField(coverageColumn, "ADVANTAGES / DISADVANTAGES COVERED", areaScroll(coverage, 56));
        addField(sourceColumn, "SOURCE", areaScroll(source, 56));
        metadata.add(coverageColumn);
        metadata.add(sourceColumn);
        addRow(fields, metadata);

        if (existing != null) {
            String targetDifficulty = existing[ROW_DIFFICULTY].toLowerCase();
            for (int i = 0; i < difficultyButtons.length; i++) {
                if (difficultyOptions[i].equals(targetDifficulty)) {
                    difficultyButtons[i].setSelected(true);
                    break;
                }
            }
            questionText.setText(existing[ROW_TEXT]);
            for (int i = 0; i < 4; i++) answerTexts[i].setText(existing[ROW_FIRST_ANSWER + i]);
            int correctIdx = Integer.parseInt(existing[ROW_CORRECT]);
            if (correctIdx >= 0 && correctIdx < correctButtons.length) {
                correctButtons[correctIdx].setSelected(true);
            }
            pattern.setText(existing[ROW_PATTERN]);
            coverage.setText(existing[ROW_COVERAGE]);
            source.setText(existing[ROW_SOURCE]);
        }

        JScrollPane formScroll = new JScrollPane(fields,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        formScroll.getVerticalScrollBar().setUnitIncrement(18);
        formScroll.setBorder(null);
        formScroll.getViewport().setBackground(Color.WHITE);
        ModernScrollBarUI.apply(formScroll);
        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        actionBar.setBackground(Color.WHITE);
        actionBar.setBorder(new EmptyBorder(4, 14, 4, 14));
        JButton cancel = new ModernButton("Cancel", ModernButton.Style.SECONDARY);
        cancel.addActionListener(e -> dispose());
        JButton save = new ModernButton(existing == null ? "Add & Save" : "Save Changes",
                ModernButton.Style.PRIMARY);
        save.addActionListener(e -> {
            try {
                String[] options = new String[4];
                for (int i = 0; i < 4; i++) options[i] = answerTexts[i].getText();
                String selectedDifficulty = difficultyOptions[0];
                for (int i = 0; i < difficultyButtons.length; i++) {
                    if (difficultyButtons[i].isSelected()) {
                        selectedDifficulty = difficultyOptions[i];
                        break;
                    }
                }
                int selectedCorrect = 0;
                for (int i = 0; i < correctButtons.length; i++) {
                    if (correctButtons[i].isSelected()) {
                        selectedCorrect = i;
                        break;
                    }
                }
                int savedId = controller.saveQuestion(id, questionText.getText(), options,
                        selectedCorrect, selectedDifficulty,
                        pattern.getText(), coverage.getText(), source.getText());
                onSaved.accept(savedId);
                dispose();
            } catch (IllegalArgumentException | IllegalStateException | IOException ex) {
                showError(ex);
            }
        });
        
        actionBar.add(cancel);
        actionBar.add(save);
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBackground(Color.WHITE);
        JPanel header = new JPanel(new BorderLayout(0, 5));
        header.setBackground(new Color(239, 243, 253));
        header.setBorder(new EmptyBorder(14, 24, 14, 24));
        header.add(label("ADMIN DASHBOARD / QUESTION BANK", 11, Font.BOLD, BLUE), BorderLayout.NORTH);
        header.add(label(existing == null ? "Create a question" : "Edit question #" + id,
                23, Font.BOLD, NAVY), BorderLayout.CENTER);
        header.add(label("Enter the question, four answers and course information.",
                12, Font.PLAIN, MUTED), BorderLayout.SOUTH);
        outer.add(header, BorderLayout.NORTH);
        outer.add(formScroll, BorderLayout.CENTER);
        outer.add(actionBar, BorderLayout.SOUTH);
        setContentPane(outer);
        getRootPane().setDefaultButton(save);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        if (ComputerFramePanel.putInside(this, owner, new Dimension(920, 780))) return;
        Rectangle screen = getGraphicsConfiguration().getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(getGraphicsConfiguration());
        int availableWidth = screen.width - insets.left - insets.right;
        int availableHeight = screen.height - insets.top - insets.bottom;
        setMinimumSize(new Dimension(Math.min(680, availableWidth), Math.min(500, availableHeight)));
        setSize(Math.min(920, availableWidth), Math.min(780, availableHeight));
        setLocationRelativeTo(owner);
    }

    private static void addField(JPanel panel, String title, Component field) {
        JLabel heading = label(title, 11, Font.BOLD, MUTED);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        ((javax.swing.JComponent) field).setAlignmentX(Component.LEFT_ALIGNMENT);
        heading.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                field.getPreferredSize().height));
        panel.add(heading);
        panel.add(Box.createVerticalStrut(4));
        panel.add(field);
        panel.add(Box.createVerticalStrut(7));
        heading.setLabelFor(field instanceof JScrollPane scroll
                ? scroll.getViewport().getView() : field);
    }

    private static JPanel fieldColumn() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    private static void addRow(JPanel fields, JPanel row) {
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        fields.add(row);
    }

    private static void addSection(JPanel fields, String title) {
        JLabel section = label(title, 12, Font.BOLD, BLUE);
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.setBorder(new EmptyBorder(4, 0, 6, 0));
        fields.add(section);
    }

    private static JPanel difficultyButtonGroup(String[] labels, Color[] accents,
            Color[] softBgs, JToggleButton[] buttons, int defaultIndex) {
        JPanel row = new JPanel(new GridLayout(1, labels.length, 6, 0));
        row.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < labels.length; i++) {
            final Color accent = accents[i];
            final Color softBg = softBgs[i];
            final String baseLabel = labels[i];
            JToggleButton btn = new JToggleButton(baseLabel) {
                @Override
                protected void paintComponent(java.awt.Graphics g) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                    g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                            java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean selected = isSelected();
                    g2.setColor(softBg);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    if (selected) {
                        g2.setColor(accent.darker());
                        g2.setStroke(new java.awt.BasicStroke(3f));
                        g2.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
                    } else {
                        g2.setColor(FIELD_BORDER);
                        g2.setStroke(new java.awt.BasicStroke(1f));
                        g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                    }
                    g2.setFont(getFont());
                    g2.setColor(accent.darker());
                    String text = selected ? " " + baseLabel : baseLabel;
                    java.awt.FontMetrics fm = g2.getFontMetrics();
                    int tx = (getWidth() - fm.stringWidth(text)) / 2;
                    int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(text, tx, ty);
                    g2.dispose();
                }
            };
            btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
            btn.setFocusPainted(false);
            btn.setContentAreaFilled(false);
            btn.setBorderPainted(false);
            btn.setOpaque(false);
            btn.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            group.add(btn);
            buttons[i] = btn;
            row.add(btn);
        }
        if (buttons.length > 0) {
            int idx = (defaultIndex >= 0 && defaultIndex < buttons.length) ? defaultIndex : 0;
            buttons[idx].setSelected(true);
        }
        row.setPreferredSize(new Dimension(240, 36));
        return row;
    }

    private static JPanel correctAnswerButtonGroup(String[] labels,
            JToggleButton[] buttons, int defaultIndex) {
        JPanel row = new JPanel(new GridLayout(1, labels.length, 6, 0));
        row.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        Color greenBorder = new Color(34, 150, 96);
        for (int i = 0; i < labels.length; i++) {
            final String baseLabel = labels[i];
            JToggleButton btn = new JToggleButton(baseLabel) {
                @Override
                protected void paintComponent(java.awt.Graphics g) {
                    java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                    g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                            java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean selected = isSelected();
                    g2.setColor(FIELD_BG);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    if (selected) {
                        g2.setColor(greenBorder);
                        g2.setStroke(new java.awt.BasicStroke(3f));
                        g2.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
                    } else {
                        g2.setColor(FIELD_BORDER);
                        g2.setStroke(new java.awt.BasicStroke(1f));
                        g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                    }
                    g2.setFont(getFont());
                    g2.setColor(selected ? greenBorder.darker() : NAVY);
                    String text = selected ? " " + baseLabel : baseLabel;
                    java.awt.FontMetrics fm = g2.getFontMetrics();
                    int tx = (getWidth() - fm.stringWidth(text)) / 2;
                    int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(text, tx, ty);
                    g2.dispose();
                }
            };
            btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
            btn.setFocusPainted(false);
            btn.setContentAreaFilled(false);
            btn.setBorderPainted(false);
            btn.setOpaque(false);
            btn.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            group.add(btn);
            buttons[i] = btn;
            row.add(btn);
        }
        if (buttons.length > 0) {
            int idx = (defaultIndex >= 0 && defaultIndex < buttons.length) ? defaultIndex : 0;
            buttons[idx].setSelected(true);
        }
        row.setPreferredSize(new Dimension(240, 36));
        return row;
    }

    private static JTextArea textArea(int rows) {
        JTextArea area = new JTextArea(rows, 30);
        area.setFont(BODY);
        area.setForeground(NAVY);
        area.setBackground(FIELD_BG);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(new EmptyBorder(6, 8, 6, 8));
        return area;
    }

    private static JScrollPane areaScroll(JTextArea area, int height) {
        JScrollPane scroll = new JScrollPane(area,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(240, height));
        scroll.setBorder(BorderFactory.createLineBorder(FIELD_BORDER));
        ModernScrollBarUI.apply(scroll);
        return scroll;
    }

    private void showError(Exception ex) {
        ModernMessageDialog.showError(this, ex.getMessage());
    }

    private static JLabel label(String text, int size, int weight, Color color) {
        JLabel result = new JLabel(text);
        result.setFont(new Font("Segoe UI", weight, size));
        result.setForeground(color);
        return result;
    }



}
