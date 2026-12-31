import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.JPasswordField;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import Controller.QuestionController;
import Model.AdminCredentials;
import View.QuestionManagementScreen;
import javax.swing.SwingUtilities;

import View.AdminLoginScreen;
import View.MainMenuScreen;

/**
 * בדיקת ניווט לממשק הכניסה ללא שימוש בסיסמת מנהל אמיתית.
 * אינה שומרת נתונים ואינה משנה את קובץ השאלות.
 */
public final class AdminNavigationCheck {
    private static final long LONGEST_WAY_MILLIS = 15000;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static JButton findButton(Container container, String label) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton button
                    && label.equals(button.getText())) {
                return button;
            }
            if (component instanceof Container child) {
                JButton found = findButton(child, label);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static <T extends Window> T visibleWindow(Class<T> type) {
        for (Window window : Window.getWindows()) {
            if (type.isInstance(window) && window.isVisible()) {
                return type.cast(window);
            }
        }
        return null;
    }

    private static <T extends Component> T field(Container container, Class<T> type) {
        for (Component child : container.getComponents()) {
            if (child.getClass() == type) return type.cast(child);
            if (child instanceof Container nested) {
                T found = field(nested, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void onScreen(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    /** Waits for the bear to get to the page (or for the page itself, when there are no pictures of the igloo). */
    private static void await(BooleanSupplier condition, String message) throws Exception {
        long end = System.currentTimeMillis() + LONGEST_WAY_MILLIS;
        boolean[] reached = {false};
        while (!reached[0]) {
            check(System.currentTimeMillis() < end, message);
            onScreen(() -> reached[0] = condition.getAsBoolean());
            if (!reached[0]) Thread.sleep(10);
        }
    }

    /** Opens one page in a program of its own and closes its window with X. Only the end of the program gives exit code 0. */
    private static void closeWithX(String page) throws Exception {
        JFrame window = page.equals("login") ? new AdminLoginScreen() : new QuestionManagementScreen();
        onScreen(() -> window.setVisible(true));
        SwingUtilities.invokeLater(() -> window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING)));
        Thread.sleep(5000);
        Runtime.getRuntime().halt(3);
    }

    private static void checkXClosesProgram(String page) throws Exception {
        Process program = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), "AdminNavigationCheck", page).inheritIO().start();
        boolean ended = program.waitFor(30, TimeUnit.SECONDS);
        if (!ended) program.destroyForcibly();
        check(ended && program.exitValue() == 0, "Window X did not close the program: " + page);
        System.out.println("PASS - window X closes the program: " + page);
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            closeWithX(args[0]);
            return;
        }
        checkXClosesProgram("login");
        checkXClosesProgram("management");
        Path dir = Files.createTempDirectory("ludo-admin-nav-");
        Path file = dir.resolve("admin-auth.properties");
        AdminCredentials store = new AdminCredentials(file);
        store.create("TestLoginOnly!2026".toCharArray());
        try {
            onScreen(() -> new MainMenuScreen().setVisible(true));
            MainMenuScreen menu = visibleWindow(MainMenuScreen.class);
            onScreen(() -> {
                JButton manage = findButton(menu.getContentPane(),
                        "Question Management");
                check(manage != null && manage.isVisible(),
                        "Question Management is not visible in menu");
                manage.doClick();
            });
            await(() -> visibleWindow(AdminLoginScreen.class) != null,
                    "Admin login did not open");
            await(() -> !menu.isDisplayable(),
                    "Original menu did not close");
            System.out.println("PASS - menu opens administrator login");

            AdminLoginScreen login = visibleWindow(AdminLoginScreen.class);
            onScreen(() -> {
                JButton back = findButton(login.getContentPane(),
                        "Back to Main Menu");
                check(back != null, "Back button missing");
                back.doClick();
            });
            await(() -> visibleWindow(MainMenuScreen.class) != null,
                    "Back button did not open main menu");
            await(() -> !login.isDisplayable(), "Login window remains open");
            System.out.println("PASS - back button returns to main menu");

            MainMenuScreen returned = visibleWindow(MainMenuScreen.class);
            onScreen(() -> findButton(returned.getContentPane(),
                    "Question Management").doClick());
            await(() -> visibleWindow(AdminLoginScreen.class) != null && !returned.isDisplayable(),
                    "Second login did not open");
            AdminLoginScreen second = visibleWindow(AdminLoginScreen.class);
            onScreen(() -> {
                second.dispose();
                AdminLoginScreen testLogin = new AdminLoginScreen(new QuestionController(store));
                testLogin.setVisible(true);
                JTextField username = field(testLogin.getContentPane(), JTextField.class);
                JPasswordField password = field(testLogin.getContentPane(), JPasswordField.class);
                JButton signIn = findButton(testLogin.getContentPane(), "Login to Dashboard");
                check(username != null && password != null && signIn != null,
                        "Login fields missing");
                check(findButton(testLogin.getContentPane(), "Create password & Continue") == null,
                        "Setup button is still available");
                check(password.getEchoChar() != 0, "Password is not masked initially");
                JButton show = findButton(testLogin.getContentPane(), "Show password");
                check(show != null, "Password visibility control missing");
                show.doClick();
                check(password.getEchoChar() == 0, "Show password did not reveal input");
                show.doClick();
                check(password.getEchoChar() != 0, "Hide password did not restore masking");
                System.out.println("PASS - password visibility toggle works");
                signIn.doClick();
                check(testLogin.isVisible() && visibleWindow(QuestionManagementScreen.class) == null,
                        "Empty credentials opened management");
                username.setText("admin");
                signIn.doClick();
                check(testLogin.isVisible() && visibleWindow(QuestionManagementScreen.class) == null,
                        "Empty password opened management");
                username.setText("");
                password.setText("TestLoginOnly!2026");
                signIn.doClick();
                check(testLogin.isVisible() && visibleWindow(QuestionManagementScreen.class) == null,
                        "Empty username opened management");
                check(password.getPassword().length == 0, "Password was not cleared after rejection");
                System.out.println("PASS - empty credentials blocked and password cleared");
                username.setText("player");
                password.setText("TestLoginOnly!2026");
                signIn.doClick();
                check(testLogin.isVisible() && visibleWindow(QuestionManagementScreen.class) == null,
                        "Wrong username opened management");
                username.setText("admin");
                password.setText("wrong");
                signIn.doClick();
                check(testLogin.isVisible() && visibleWindow(QuestionManagementScreen.class) == null,
                        "Wrong password opened management");
                password.setText("TestLoginOnly!2026");
                signIn.doClick();
            });
            await(() -> visibleWindow(AdminLoginScreen.class) == null && visibleWindow(QuestionManagementScreen.class) != null,
                    "Valid login did not open management");
            System.out.println("PASS - invalid credentials blocked and valid login opens management");
            QuestionManagementScreen management = visibleWindow(QuestionManagementScreen.class);
            onScreen(() -> {
                JButton returnButton = findButton(management.getContentPane(), "Back to Main Menu");
                check(returnButton != null, "Management back button missing");
                returnButton.doClick();
            });
            await(() -> !management.isDisplayable(), "Management remained open after exit");
            await(() -> visibleWindow(MainMenuScreen.class) != null, "Menu did not reopen after management exit");
            onScreen(() -> findButton(visibleWindow(MainMenuScreen.class).getContentPane(), "Question Management").doClick());
            await(() -> visibleWindow(AdminLoginScreen.class) != null, "Login did not reopen after management exit");
            onScreen(() -> {
                AdminLoginScreen fresh = visibleWindow(AdminLoginScreen.class);
                check(fresh != null && visibleWindow(QuestionManagementScreen.class) == null,
                        "Returning to management bypassed authentication");
                check(field(fresh.getContentPane(), JTextField.class).getText().isEmpty(),
                        "Username was retained from previous login");
                check(field(fresh.getContentPane(), JPasswordField.class).getPassword().length == 0,
                        "Password was retained from previous login");
            });
            System.out.println("PASS - management re-entry requires fresh authentication");
            System.out.println("All admin navigation checks passed.");
        } finally {
            onScreen(() -> {
                for (Window window : Window.getWindows()) {
                    window.dispose();
                }
            });
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }
}
