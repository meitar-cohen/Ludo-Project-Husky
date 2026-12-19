package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.io.IOException;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JToggleButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import Controller.QuestionController;
import Controller.QuestionManagementController;
import static Controller.QuestionController.*;

/** ממשק ניהול שאלות - עובד מול ה-Controller ושומר שינויים לקובץ CSV. */
public final class QuestionManagementScreen extends JFrame {

    private static final Color NAVY = new Color(18, 27, 61);
    private static final Color BLUE = new Color(75, 110, 248);
    private static final Color MUTED = new Color(111, 125, 153);
    private static final Color LIGHT = new Color(243, 246, 254);
    private static final Color GREEN = new Color(25, 140, 99);
    private static final Color RED = new Color(198, 63, 82);
    private static final Font BODY = new Font("Segoe UI", Font.PLAIN, 14);

    private final QuestionController controller;
    private final DefaultTableModel model;
    private final JTable table;
    private final JLabel counter = new JLabel();
    private final JTextPane preview = new JTextPane();
    private final JButton addButton = button("+ Add Question", true, false);
    private final JLabel bankStatus = label("Changes are saved immediately. Keep at least 30 questions.",
            12, Font.PLAIN, MUTED);
    private final JButton editButton = button("Edit", false, false);
    private final JButton deleteButton = button("Delete", false, true);
    private final String[] filterLevels = {"ALL", "EASY", "MEDIUM", "HARD"};
    private final JToggleButton[] filterButtons = new JToggleButton[filterLevels.length];
    private String activeFilter = "ALL";

    /** בכניסה רגילה משתמשים בנתיב המאגר של הפרויקט. */
    public QuestionManagementScreen() throws IOException {
        this(new QuestionController(new QuestionManagementController()));
    }

    /** תאימות לבדיקות הממשק הקיימות על עותק CSV זמני. */
    public QuestionManagementScreen(QuestionManagementController controller) {
        this(new QuestionController(controller));
    }

    public QuestionManagementScreen(QuestionController controller) {
        if (controller == null) throw new IllegalArgumentException("Controller required");
        this.controller = controller;
        setTitle("Ludo - Question Management");
        MainMenuScreen.applyAppIcon(this);
        // גם לחיצה על X מחזירה לתפריט הראשי ולא משאירה חלון ריק.
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                returnToMainMenu();
            }
        });
        setMinimumSize(new Dimension(950, 660));
        setSize(1130, 790);
        setLocationRelativeTo(null);

        model = new DefaultTableModel(
                new Object[]{"ID", "QUESTION", "DIFFICULTY", "CORRECT", "PATTERN"}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int row, int column) { return false; }
            @Override public Class<?> getColumnClass(int column) {
                return column == 0 ? Integer.class : String.class;
            }
        };
        table = new JTable(model);
        configureTable();

        JPanel background = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                quality(g);
                g.setPaint(new GradientPaint(0, 0, new Color(13, 22, 55),
                        getWidth(), getHeight(), new Color(47, 40, 110)));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(new Color(117, 123, 240, 43));
                g.fillOval(-130, -140, 480, 480);
                g.fillOval(getWidth() - 380, getHeight() - 330, 520, 520);
                g.dispose();
            }
        };
        background.setBorder(new EmptyBorder(18, 18, 18, 18));

        RoundedSurface card = new RoundedSurface(Color.WHITE, 28);
        card.setLayout(new BorderLayout(0, 17));
        card.setBorder(new EmptyBorder(24, 30, 23, 30));
        card.add(createHeader(), BorderLayout.NORTH);
        card.add(createMiddle(), BorderLayout.CENTER);
        card.add(createFooter(), BorderLayout.SOUTH);
        background.add(card, BorderLayout.CENTER);
        setContentPane(background);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updatePreview();
        });
        refresh(-1);
    }

    private JPanel createHeader() {
        JPanel wrap = clearPanel(new BorderLayout(0, 14));
        JPanel heading = clearPanel(new BorderLayout());
        JPanel headingText = clearPanel();
        headingText.setLayout(new BoxLayout(headingText, BoxLayout.Y_AXIS));
        headingText.add(label("ADMIN DASHBOARD  /  QUESTION BANK", 12, Font.BOLD, BLUE));
        headingText.add(Box.createVerticalStrut(3));
        headingText.add(label("Question Management", 31, Font.BOLD, NAVY));
        headingText.add(Box.createVerticalStrut(3));
        headingText.add(label("Manage questions and save changes to the CSV bank.",
                13, Font.PLAIN, MUTED));
        heading.add(headingText, BorderLayout.CENTER);
        counter.setFont(new Font("Segoe UI", Font.BOLD, 13));
        counter.setForeground(BLUE);
        counter.setBorder(new EmptyBorder(8, 13, 8, 13));
        RoundedSurface countCard = new RoundedSurface(new Color(232, 237, 255), 16);
        countCard.setLayout(new BorderLayout());
        countCard.add(counter, BorderLayout.CENTER);
        JPanel countArea = clearPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        countArea.add(countCard);
        heading.add(countArea, BorderLayout.EAST);
        wrap.add(heading, BorderLayout.NORTH);

        JPanel toolbar = clearPanel(new BorderLayout());
        toolbar.add(label("QUESTION LIBRARY", 12, Font.BOLD, MUTED), BorderLayout.WEST);
        JPanel actions = clearPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        addButton.addActionListener(e -> showForm(null));
        editButton.addActionListener(e -> {
            String[] selected = selectedRecord();
            if (selected != null) showForm(selected);
        });
        deleteButton.addActionListener(e -> deleteSelected());
        actions.add(addButton);
        actions.add(editButton);
        actions.add(deleteButton);
        toolbar.add(actions, BorderLayout.EAST);
        wrap.add(toolbar, BorderLayout.SOUTH);
        return wrap;
    }

    private JPanel createMiddle() {
        JPanel middle = clearPanel(new BorderLayout(0, 14));

        JPanel filterBar = clearPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterBar.add(label("DIFFICULTY FILTER:", 12, Font.BOLD, MUTED));
        ButtonGroup filterGroup = new ButtonGroup();
        String[] displayLabels = {"All", "Easy", "Medium", "Hard"};
        for (int i = 0; i < filterLevels.length; i++) {
            final String levelKey = filterLevels[i];
            JToggleButton filterBtn = new JToggleButton(displayLabels[i]);
            filterBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
            filterBtn.setFocusPainted(false);
            filterBtn.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            filterBtn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(215, 224, 240)),
                    new EmptyBorder(6, 14, 6, 14)));
            Runnable syncFilterStyle = () -> {
                boolean selected = filterBtn.isSelected();
                filterBtn.setBackground(selected ? BLUE : LIGHT);
                filterBtn.setForeground(selected ? Color.WHITE : NAVY);
                filterBtn.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(selected ? BLUE : new Color(215, 224, 240)),
                        new EmptyBorder(6, 14, 6, 14)));
            };
            filterBtn.addChangeListener(e -> syncFilterStyle.run());
            filterBtn.addActionListener(e -> {
                activeFilter = levelKey;
                String[] current = selectedRecord();
                int keepId = current != null ? Integer.parseInt(current[ROW_ID]) : -1;
                refresh(keepId);
            });
            filterGroup.add(filterBtn);
            filterButtons[i] = filterBtn;
            filterBar.add(filterBtn);
            if (i == 0) {
                filterBtn.setSelected(true);
            }
            syncFilterStyle.run();
        }
        middle.add(filterBar, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(table,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(225, 231, 245)));
        scroll.getViewport().setBackground(Color.WHITE);
        ModernScrollBarUI.apply(scroll);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        middle.add(scroll, BorderLayout.CENTER);

        RoundedSurface previewCard = new RoundedSurface(LIGHT, 18);
        previewCard.setLayout(new BorderLayout(0, 9));
        previewCard.setBorder(new EmptyBorder(15, 19, 16, 19));
        previewCard.setPreferredSize(new Dimension(980, 192));
        previewCard.add(label("QUESTION & ANSWER PREVIEW", 12, Font.BOLD, BLUE),
                BorderLayout.NORTH);
        preview.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        preview.setForeground(NAVY);
        preview.setOpaque(false);
        preview.setEditable(false);
        preview.setFocusable(true);
        preview.getAccessibleContext().setAccessibleName("Question and answer preview");
        preview.setMargin(new java.awt.Insets(0, 0, 0, 8));
        preview.setBorder(null);
        JScrollPane previewScroll = new JScrollPane(preview,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        ModernScrollBarUI.apply(previewScroll);
        previewScroll.setBorder(null);
        previewScroll.setOpaque(false);
        previewScroll.getViewport().setOpaque(false);
        previewCard.add(previewScroll, BorderLayout.CENTER);
        middle.add(previewCard, BorderLayout.SOUTH);
        return middle;
    }

    private JPanel createFooter() {
        JPanel footer = clearPanel(new BorderLayout());
        footer.add(bankStatus, BorderLayout.WEST);
        JButton back = button("Back to Main Menu", true, false);
        back.addActionListener(e -> returnToMainMenu());
        footer.add(back, BorderLayout.EAST);
        return footer;
    }

    private void returnToMainMenu() {
        new MainMenuScreen().setVisible(true);
        dispose();
    }

    private void configureTable() {
        table.setFont(BODY);
        table.setRowHeight(39);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setBackground(Color.WHITE);
        table.setForeground(NAVY);
        table.setSelectionBackground(new Color(228, 234, 255));
        table.setSelectionForeground(NAVY);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        table.getTableHeader().setPreferredSize(new Dimension(0, 38));
        table.getTableHeader().setBackground(new Color(241, 245, 253));
        table.getTableHeader().setForeground(MUTED);
        table.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer();
        headerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        headerRenderer.setFont(table.getTableHeader().getFont());
        headerRenderer.setBackground(new Color(241, 245, 253));
        headerRenderer.setForeground(MUTED);
        headerRenderer.setBorder(new EmptyBorder(0, 10, 0, 10));
        table.getTableHeader().setDefaultRenderer(headerRenderer);

        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean selected, boolean focus, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, focus, row, column);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setHorizontalAlignment(column == 0 || column == 2 || column == 3
                        ? SwingConstants.CENTER : SwingConstants.LEFT);
                setFont(BODY.deriveFont(column == 0 || column == 2 || column == 3
                        ? Font.BOLD : Font.PLAIN));
                setBackground(selected ? table.getSelectionBackground()
                        : row % 2 == 0 ? Color.WHITE : new Color(249, 250, 254));
                Color color = NAVY;
                if (column == 0) color = BLUE;
                if (column == 2) {
                    if ("EASY".equals(value)) color = new Color(25, 118, 79);
                    else if ("MEDIUM".equals(value)) color = new Color(143, 91, 8);
                    else if ("HARD".equals(value)) color = new Color(170, 47, 67);
                }
                setForeground(color);
                setToolTipText(column == 1 || column == 4 ? String.valueOf(value) : null);
                if (focus) {
                    setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(BLUE), new EmptyBorder(0, 11, 0, 11)));
                }
                return this;
            }
        };
        int[] widths = {55, 460, 110, 85, 235};
        int[] minimums = {48, 180, 100, 80, 140};
        for (int c = 0; c < table.getColumnCount(); c++) {
            javax.swing.table.TableColumn column = table.getColumnModel().getColumn(c);
            column.setCellRenderer(renderer);
            column.setMinWidth(minimums[c]);
            column.setPreferredWidth(widths[c]);
        }
        table.getColumnModel().getColumn(0).setMaxWidth(68);
        table.getColumnModel().getColumn(2).setMaxWidth(130);
        table.getColumnModel().getColumn(3).setMaxWidth(100);
    }

    private void refresh(int selectedId) {
        List<String[]> allRecords = controller.getQuestionRows();
        List<String[]> records = new java.util.ArrayList<>();
        for (String[] record : allRecords) {
            String difficulty = record[ROW_DIFFICULTY] == null
                    ? "" : record[ROW_DIFFICULTY].trim().toUpperCase();
            if ("ALL".equals(activeFilter) || activeFilter.equals(difficulty)) {
                records.add(record);
            }
        }
        model.setRowCount(0);
        for (String[] record : records) {
            String text = record[ROW_TEXT].replace('\n', ' ').replace('\r', ' ');
            model.addRow(new Object[]{Integer.parseInt(record[ROW_ID]), text,
                    record[ROW_DIFFICULTY].toUpperCase(),
                    Character.toString((char) ('A' + Integer.parseInt(record[ROW_CORRECT]))),
                    record[ROW_PATTERN]});
        }
        counter.setText(records.size() + ("ALL".equals(activeFilter)
                ? " QUESTIONS"
                : " " + activeFilter + " QUESTIONS"));
        List<String> warnings = controller.getManagementLoadWarnings();
        if (!warnings.isEmpty()) {
            bankStatus.setText("Warning: " + warnings.size() + " invalid CSV record(s) skipped. Read-only; repair and reopen.");
            bankStatus.setForeground(RED);
            bankStatus.setToolTipText(warnings.get(0));
        } else {
            showBankSize(allRecords.size());
        }
        addButton.setEnabled(warnings.isEmpty());
        int targetRow = records.isEmpty() ? -1 : 0;
        for (int row = 0; row < model.getRowCount(); row++) {
            if (((Integer) model.getValueAt(row, 0)) == selectedId) {
                targetRow = row;
                break;
            }
        }
        if (targetRow >= 0) {
            table.setRowSelectionInterval(targetRow, targetRow);
            table.scrollRectToVisible(table.getCellRect(targetRow, 0, true));
        }
        updatePreview();
    }

    /**
     * SRS 3.2.9.3.5: מודיע שקובץ השאלות היה חסר ונוצר מחדש, ומזכיר כמה שאלות חסרות
     * כדי לשחק ברמה בינונית או קשה (ברמה הקלה אין משבצות שאלה).
     */
    private void showBankSize(int total) {
        int minimum = Controller.GameController.MIN_QUESTIONS_FOR_QUESTION_SQUARES;
        if (total >= minimum) {
            bankStatus.setText("Changes are saved immediately. Keep at least " + minimum + " questions.");
            bankStatus.setForeground(MUTED);
            return;
        }
        String start = controller.wasQuestionFileCreated() && total == 0
                ? "The question file was missing or empty, so a new empty file was created."
                : total + " question(s) in the bank.";
        bankStatus.setText("<html>" + start + "<br>Medium and Hard games need at least " + minimum
                + " questions (one at each level). Easy can be played now.</html>");
        bankStatus.setForeground(RED);
    }

    private String[] selectedRecord() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int id = (Integer) model.getValueAt(table.convertRowIndexToModel(row), 0);
        for (String[] record : controller.getQuestionRows()) {
            if (Integer.parseInt(record[ROW_ID]) == id) return record;
        }
        return null;
    }

    private void updatePreview() {
        String[] record = selectedRecord();
        boolean editable = controller.getManagementLoadWarnings().isEmpty();
        editButton.setEnabled(record != null && editable);
        deleteButton.setEnabled(record != null && editable);
        StyledDocument document = preview.getStyledDocument();
        try {
            document.remove(0, document.getLength());
            if (record == null) {
                appendPreview(document, "Select a question to view its answers.", MUTED, false, null);
            } else {
                appendPreview(document, record[ROW_TEXT] + "\n", NAVY, true, null);
                int correct = Integer.parseInt(record[ROW_CORRECT]);
                for (int i = 0; i < 4; i++) {
                    boolean isCorrect = i == correct;
                    String answer = (char) ('A' + i) + ". " + record[ROW_FIRST_ANSWER + i]
                            + (isCorrect ? "  [CORRECT]" : "") + (i < 3 ? "\n" : "");
                    appendPreview(document, answer, isCorrect ? new Color(20, 105, 70) : NAVY,
                            isCorrect, isCorrect ? new Color(220, 244, 232) : null);
                }
            }
            SimpleAttributeSet spacing = new SimpleAttributeSet();
            StyleConstants.setSpaceBelow(spacing, 4);
            document.setParagraphAttributes(0, document.getLength(), spacing, false);
        } catch (BadLocationException ex) {
            throw new IllegalStateException("Unable to render question preview", ex);
        }
        preview.setCaretPosition(0);
    }

    private static void appendPreview(StyledDocument document, String text, Color color,
            boolean bold, Color background) throws BadLocationException {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, BODY.getFamily());
        StyleConstants.setFontSize(style, 13);
        StyleConstants.setForeground(style, color);
        StyleConstants.setBold(style, bold);
        if (background != null) StyleConstants.setBackground(style, background);
        document.insertString(document.getLength(), text, style);
    }

    private void deleteSelected() {
        String[] record = selectedRecord();
        if (record == null) return;
        if (!ModernMessageDialog.confirmDeletion(this, Integer.parseInt(record[ROW_ID]))) return;
        try {
            controller.delete(Integer.parseInt(record[ROW_ID]));
            refresh(-1);
        } catch (IllegalArgumentException | IllegalStateException | IOException ex) {
            showError(ex);
        }
    }

    private void showForm(String[] existing) {
        QuestionEditorDialog editor = new QuestionEditorDialog(this, existing,
                controller, this::refresh);
        editor.setVisible(true);
    }

    private void showError(Exception ex) {
        ModernMessageDialog.showError(this, ex.getMessage());
    }

    private static JPanel clearPanel() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        return panel;
    }

    private static JPanel clearPanel(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private static JLabel label(String text, int size, int weight, Color color) {
        JLabel result = new JLabel(text);
        result.setFont(new Font("Segoe UI", weight, size));
        result.setForeground(color);
        return result;
    }

    private static JButton button(String text, boolean primary, boolean danger) {
        return new ModernButton(text, primary ? ModernButton.Style.PRIMARY
                : danger ? ModernButton.Style.DANGER : ModernButton.Style.SECONDARY);
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    private static final class RoundedSurface extends JPanel {
        private static final long serialVersionUID = 1L;
        private final Color fill;
        private final int radius;
        RoundedSurface(Color fill, int radius) {
            this.fill = fill;
            this.radius = radius;
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            quality(g);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
