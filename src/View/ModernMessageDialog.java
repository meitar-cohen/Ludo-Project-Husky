package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;

/** Modal messages with safe cancellation and the dashboard's visual style. */
final class ModernMessageDialog {
    private ModernMessageDialog() { }

    static boolean confirmDeletion(Window owner, int questionId) {
        return show(owner, "Confirm deletion", "Delete question #" + questionId + "?",
                "This change will be saved to the CSV file.", true);
    }

    static void showError(Window owner, String message) {
        show(owner, "Question Management", "Unable to complete the action",
                message == null ? "An unexpected error occurred." : message, false);
    }

    private static boolean show(Window owner, String title, String heading, String message,
            boolean confirmation) {
        JDialog dialog = new JDialog(owner, title, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel card = new JPanel(new BorderLayout(0, 16));
        card.setBackground(Color.WHITE);
        card.setBorder(new EmptyBorder(22, 24, 20, 24));
        JPanel header = new JPanel(new BorderLayout(0, 7));
        header.setOpaque(false);
        JLabel category = new JLabel(confirmation ? "CONFIRM ACTION" : "ACTION FAILED");
        category.setFont(new Font("Segoe UI", Font.BOLD, 12));
        category.setForeground(new Color(170, 43, 67));
        JLabel headline = new JLabel(heading);
        headline.setFont(new Font("Segoe UI", Font.BOLD, 20));
        headline.setForeground(new Color(18, 27, 61));
        header.add(category, BorderLayout.NORTH);
        header.add(headline, BorderLayout.CENTER);
        card.add(header, BorderLayout.NORTH);

        JTextArea detail = new JTextArea(message, 3, 34);
        detail.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        detail.setForeground(new Color(54, 66, 94));
        detail.setBackground(new Color(243, 246, 254));
        detail.setBorder(new EmptyBorder(10, 12, 10, 12));
        detail.setEditable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.getAccessibleContext().setAccessibleName("Action details");
        JScrollPane scroll = new JScrollPane(detail, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        ModernScrollBarUI.apply(scroll);
        card.add(scroll, BorderLayout.CENTER);

        boolean[] confirmed = {false};
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        ModernButton close = new ModernButton(confirmation ? "Cancel" : "OK",
                confirmation ? ModernButton.Style.SECONDARY : ModernButton.Style.PRIMARY);
        close.addActionListener(e -> dialog.dispose());
        actions.add(close);
        if (confirmation) {
            ModernButton delete = new ModernButton("Delete question", ModernButton.Style.DANGER);
            delete.addActionListener(e -> { confirmed[0] = true; dialog.dispose(); });
            actions.add(delete);
        }
        card.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(card);
        dialog.getRootPane().setDefaultButton(close);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        if (!ComputerFramePanel.putInside(dialog, owner, null)) {
            dialog.pack();
            dialog.setMinimumSize(new Dimension(dialog.getWidth(), dialog.getHeight()));
            dialog.setLocationRelativeTo(owner);
        }
        javax.swing.SwingUtilities.invokeLater(close::requestFocusInWindow);
        dialog.setVisible(true);
        return confirmed[0];
    }
}
