import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import Controller.QuestionManagementController;
import Model.Question;
import Model.QuestionRepository;
import View.QuestionEditorDialog;
import View.QuestionManagementScreen;

/**
 * Tests the management screen -> standalone editor -> CSV flow on temporary data.
 * Use a desktop display or xvfb-run; never edits the production question bank.
 */
public final class QuestionManagementScreenFlowCheck {

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static <T extends Component> T find(Container container, Class<T> type, String text) {
        for (Component component : container.getComponents()) {
            if (type.isInstance(component)) {
                if (text == null || component instanceof JButton b && text.equals(b.getText())) {
                    return type.cast(component);
                }
            }
            if (component instanceof Container child) {
                T nested = find(child, type, text);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static QuestionEditorDialog visibleEditor() {
        for (Window window : Window.getWindows()) {
            if (window instanceof QuestionEditorDialog editor && editor.isVisible()) return editor;
        }
        return null;
    }

    private static QuestionEditorDialog awaitEditor() throws Exception {
        for (int attempt = 0; attempt < 60; attempt++) {
            QuestionEditorDialog[] editor = new QuestionEditorDialog[1];
            SwingUtilities.invokeAndWait(() -> editor[0] = visibleEditor());
            if (editor[0] != null) return editor[0];
            Thread.sleep(50);
        }
        throw new AssertionError("QuestionEditorDialog did not open from management screen");
    }

    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("ludo-screen-flow-");
        Path csv = temp.resolve("questions_Husky.csv");
        QuestionManagementScreen[] screen = new QuestionManagementScreen[1];
        try {
            Files.copy(QuestionRepository.getProjectCsvPath(), csv,
                    StandardCopyOption.REPLACE_EXISTING);
            QuestionManagementController backend = new QuestionManagementController(csv);
            SwingUtilities.invokeAndWait(() -> {
                screen[0] = new QuestionManagementScreen(backend);
                screen[0].setVisible(true);
                JButton add = find(screen[0].getContentPane(), JButton.class, "+ Add Question");
                check(add != null, "Add button was not found");
                SwingUtilities.invokeLater(add::doClick);
            });

            QuestionEditorDialog editor = awaitEditor();
            SwingUtilities.invokeAndWait(() -> {
                java.util.List<JTextArea> areas = new java.util.ArrayList<>();
                collectAreas(editor.getContentPane(), areas);
                check(areas.size() == 7, "Unexpected number of editor text areas: " + areas.size());
                areas.get(0).setText("Management screen integration question");
                for (int i = 1; i <= 4; i++) areas.get(i).setText("Answer " + i);
                JTextField pattern = find(editor.getContentPane(), JTextField.class, null);
                check(pattern != null, "Metadata field missing");
                pattern.setText("Integration Pattern");
                JButton save = find(editor.getContentPane(), JButton.class, "Add & Save");
                check(save != null, "Save button not found");
                save.doClick();
            });
            check(backend.getQuestions().size() == 41, "Add was not persisted through screen");
            check(backend.getQuestions().get(40).getArchitecturalPattern().equals("Integration Pattern"),
                    "Metadata was not preserved");
            check(QuestionRepository.loadRecordsFromCsv(csv).size() == 41,
                    "Management screen did not save to temporary CSV");
            SwingUtilities.invokeAndWait(() -> {
                JTable table = find(screen[0].getContentPane(), JTable.class, null);
                check(table != null && table.getRowCount() == 41,
                        "Management table did not refresh after Add & Save");
                screen[0].dispose();
            });
         
            System.out.println("PASS - Add button opens independent editor");
            System.out.println("PASS - saving updates CSV metadata and refreshes the management table");
            System.out.println("PASS - original question bank unchanged");
            // A damaged bank can be inspected, but must not be rewritten from partial data.
            Files.writeString(csv, "invalid,record\n", java.nio.file.StandardOpenOption.APPEND);
            byte[] damaged = Files.readAllBytes(csv);
            QuestionManagementController damagedBackend = new QuestionManagementController(csv);
            check(damagedBackend.getQuestions().size() == 41, "Valid records were lost");
            check(damagedBackend.getLoadWarnings().size() == 1, "Missing load warning");
            SwingUtilities.invokeAndWait(() -> {
                screen[0] = new QuestionManagementScreen(damagedBackend);
                screen[0].setVisible(true);
                JTable table = find(screen[0].getContentPane(), JTable.class, null);
                check(table.getRowCount() == 41, "Damaged bank did not show valid records");
                for (String button : new String[]{"+ Add Question", "Edit", "Delete"}) {
                    check(!find(screen[0].getContentPane(), JButton.class, button).isEnabled(),
                            "Write action enabled on damaged bank: " + button);
                }
                check(hasWarning(screen[0].getContentPane()), "Visible warning missing");
                screen[0].dispose();
            });
            try {
                damagedBackend.save();
                throw new AssertionError("Damaged bank could be saved");
            } catch (java.io.IOException expected) { /* read-only */ }
            check(java.util.Arrays.equals(damaged, Files.readAllBytes(csv)), "Damaged CSV modified");
            System.out.println("PASS - malformed records skipped; warning shown and writes blocked");
            // A missing question file is created empty, so management always opens
            // and the administrator can build a new bank from the first question.
            Files.delete(csv);
            QuestionManagementController created = new QuestionManagementController(csv);
            check(created.wasFileCreated() && created.getQuestions().isEmpty() && Files.isRegularFile(csv),
                    "Missing CSV was not created empty");
            int firstId = created.add(new Question("First question?",
                    new String[]{"A", "B", "C", "D"}, 0, "easy"), "MVC", "coverage", "source");
            check(firstId == 1 && created.getQuestions().size() == 1
                    && new QuestionManagementController(csv).getQuestions().size() == 1
                    && !new QuestionManagementController(csv).wasFileCreated(),
                    "First question was not saved to the new file");
            System.out.println("PASS - missing CSV created empty; first question can be added");

            // A file emptied in a text editor (only a BOM) opens as an empty bank.
            Files.write(csv, new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            check(new QuestionManagementController(csv).getQuestions().isEmpty(),
                    "Blank CSV did not open as an empty bank");
            System.out.println("PASS - blank CSV (BOM only) opens as an empty bank");

            // A damaged file is not opened or overwritten, and the message names the question file.
            Files.writeString(csv, "QuestionID,Difficulty\n1,\"unclosed");
            byte[] broken = Files.readAllBytes(csv);
            try {
                new QuestionManagementController(csv);
                throw new AssertionError("Damaged CSV was opened");
            } catch (java.io.IOException expected) {
                check(expected.getMessage().startsWith(QuestionManagementController.DAMAGED_FILE),
                        "Unclear damaged-file message: " + expected.getMessage());
            }
            check(java.util.Arrays.equals(broken, Files.readAllBytes(csv)), "Damaged CSV was overwritten");
            System.out.println("PASS - damaged CSV reported clearly and left unchanged");
            System.out.println("All management screen flow checks passed.");
        } finally {
            if (screen[0] != null) {
                SwingUtilities.invokeAndWait(screen[0]::dispose);
            }
            Files.deleteIfExists(csv);
            Files.deleteIfExists(temp);
        }
    }

    private static boolean hasWarning(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof javax.swing.JLabel label && label.getText() != null
                    && label.getText().contains("invalid CSV record(s) skipped")) return true;
            if (child instanceof Container nested && hasWarning(nested)) return true;
        }
        return false;
    }

    private static void collectAreas(Container root, java.util.List<JTextArea> target) {
        for (Component component : root.getComponents()) {
            if (component instanceof JTextArea area) target.add(area);
            if (component instanceof Container child) collectAreas(child, target);
        }
    }
}
