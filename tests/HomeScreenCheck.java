import Controller.QuestionController;
import Model.AdminCredentials;
import View.AdminLoginScreen;
import View.GameHistoryScreen;
import View.GameSetupScreen;
import View.MainMenuScreen;
import View.PlayerSetupPanel;
import View.QuestionEditorDialog;
import View.QuestionManagementScreen;
import View.AcademyDialog;
import View.QuickRulesDialog;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * The igloo home screen in real windows and in real time: every place there and back to the sofa,
 * question management inside the monitor, the pages of a new game over the Ludo board, and the way out.
 * Without arguments it checks the ways, with "pages" the pages at their ends, and with "simple"
 * the menu that is shown when the pictures of the igloo are missing.
 */
public final class HomeScreenCheck {
    private static final long LONGEST_WAY_MILLIS = 12000;
    private static final long FIRST_MOVE_MILLIS = 1000;

    private HomeScreenCheck() { }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        System.out.println("PASS - " + message);
    }

    public static void main(String[] args) throws Exception {
        String part = args.length > 0 ? args[0] : "ways";
        boolean simple = part.equals("simple");
        try {
            onScreen(() -> new MainMenuScreen().setVisible(true));
            if (part.equals("academy")) {
                checkAcademyCloseButtons();
                checkAcademyRulebook();
                System.out.println("All academy window checks passed.");
                return;
            } else if (simple) {
                checkSimpleMenu();
            } else if (part.equals("pages")) {
                checkQuestionManagementInsideMonitor();
                checkNewGamePages();
            } else {
                Thread.sleep(300);
                checkSignsUnderMouse();
                checkWayThereAndBack("Game Rules", AcademyDialog.class, "Back to Main Menu");
                checkWayThereAndBack("Question Management", AdminLoginScreen.class, "Back to Main Menu");
                checkWayThereAndBack("Game History", GameHistoryScreen.class, "Back to Main Menu");
                checkWayThereAndBack("New Game", GameSetupScreen.class, "Back to Menu");
                checkSkipping();
            }
            checkExit(simple ? "Exit" : "Power off", simple);
            System.out.println("All home screen checks passed.");
        } finally {
            onScreen(() -> {
                for (Window window : Window.getWindows()) window.dispose();
            });
        }
    }

    // ------------------------------------------------------------------

    /** Window-level checks exercise both visible X buttons and the native window close event. */
    private static void checkAcademyCloseButtons() throws Exception {
        for (int scenario = 0; scenario < 3; scenario++) {
            press("Game Rules");
            await(() -> open(AcademyDialog.class) != null, "the academy does not open");
            onScreen(() -> check(!((AcademyDialog)open(AcademyDialog.class)).isUndecorated(),
                    "the academy has its own window title bar"));
            if (scenario == 2) {
                press("Start Tutorial");
                onScreen(() -> {
                    Window academy = open(AcademyDialog.class);
                    academy.dispatchEvent(new WindowEvent(academy,WindowEvent.WINDOW_CLOSING));
                });
            } else {
                if (scenario == 1) press("Start Tutorial");
                String name=scenario==0?"academyMenuClose":"academyPracticeClose";
                onScreen(() -> {
                    JButton close=visibleNamedButton(content(open(AcademyDialog.class)),name);
                    check(close!=null && close.getIcon()!=null && close.isEnabled(),
                            name+" is visible, enabled and has a close icon");
                    int x=close.getWidth()/2,y=close.getHeight()/2;
                    close.dispatchEvent(new MouseEvent(close,MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(),MouseEvent.BUTTON1_DOWN_MASK,x,y,1,false,MouseEvent.BUTTON1));
                    close.dispatchEvent(new MouseEvent(close,MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
                });
            }
            await(() -> open(AcademyDialog.class)==null, "academy remains open after close");
            await(() -> open(MainMenuScreen.class)!=null && !isPlaying(), "the home screen did not return");
            onScreen(() -> check(open(MainMenuScreen.class).isEnabled(),
                    "closing the academy returns control to the main menu"));
        }
    }

    /** Open and close the full illustrated rulebook without leaving the Academy. */
    private static void checkAcademyRulebook() throws Exception {
        press("Game Rules");
        await(() -> open(AcademyDialog.class)!=null,"academy does not open");
        for(int scenario=0;scenario<3;scenario++){
            press("Read Rules");
            await(() -> open(QuickRulesDialog.class)!=null,"rulebook does not open");
            onScreen(() -> {
                QuickRulesDialog rulebook=(QuickRulesDialog)open(QuickRulesDialog.class);
                check("Ludo - Game Rulebook".equals(rulebook.getTitle()),"illustrated rulebook opens");
                JButton chapter=visibleNamedButton(content(rulebook),"rulebookChapter5");
                check(chapter!=null && chapter.isEnabled(),"all rulebook chapters are accessible");
                chapter.doClick(0);
                check(chapter.isSelected(),"surprise chapter opens directly");
            });
            if(scenario==0){
                onScreen(() -> {
                    JButton close=visibleNamedButton(content(open(QuickRulesDialog.class)),"rulebookClose");
                    check(close!=null && close.getIcon()!=null && close.isEnabled(),"rulebook has a visible close icon");
                    close.doClick(0);
                });
            }else if(scenario==1){
                press("Got it");
            }else{
                onScreen(() -> {
                    Window rulebook=open(QuickRulesDialog.class);
                    rulebook.dispatchEvent(new WindowEvent(rulebook,WindowEvent.WINDOW_CLOSING));
                });
            }
            await(() -> open(QuickRulesDialog.class)==null && open(AcademyDialog.class)!=null,
                    "closing rulebook did not return to the academy");
            onScreen(() -> check(open(AcademyDialog.class).isEnabled(),"rulebook returns control to the academy"));
        }
        press("Back to Main Menu");
        await(() -> open(AcademyDialog.class)==null && open(MainMenuScreen.class)!=null && !isPlaying(),
                "academy does not return to the main menu");
    }

    private static JButton visibleNamedButton(Container parent,String name) {
        for(Component child:parent.getComponents()) {
            if(!child.isShowing()) continue;
            if(child instanceof JButton button && name.equals(button.getName())) return button;
            if(child instanceof Container nested) {
                JButton found=visibleNamedButton(nested,name);
                if(found!=null) return found;
            }
        }
        return null;
    }

    private static void checkSimpleMenu() throws Exception {
        for (String text : new String[]{"New Game", "Game History", "Question Management", "Game Rules", "Exit"}) {
            JButton button = button(text);
            check(button != null && button.isShowing() && button.getForeground().getAlpha() == 255,
                    "without pictures the menu shows a plain button: " + text);
        }
        onScreen(() -> button("Game History").doClick());
        check(open(GameHistoryScreen.class) != null && open(MainMenuScreen.class) == null,
                "without pictures the page opens at once");
        onScreen(() -> button("Back to Main Menu").doClick());
        check(open(MainMenuScreen.class) != null && open(GameHistoryScreen.class) == null,
                "without pictures the menu returns at once");
    }

    /** The sign under the mouse lights up and grows, only that sign, and it returns when the mouse leaves. */
    private static void checkSignsUnderMouse() throws Exception {
        String[] signs = {"New Game", "Game History", "Question Management", "Game Rules", "Exit", "Power off"};
        onScreen(() -> open(MainMenuScreen.class).setEnabled(false));     // the real mouse must not light a sign during the check
        for (String sign : signs) mouseOver(sign, false);
        BufferedImage before = menuPicture();
        for (String sign : signs) {
            long start = System.nanoTime();
            mouseOver(sign, true);
            check((System.nanoTime() - start) / 1_000_000 < FIRST_MOVE_MILLIS, sign + ": the sign answers in less than a second");
            BufferedImage lit = menuPicture();
            Rectangle place = button(sign).getBounds();
            Rectangle around = new Rectangle(place);
            around.grow(45, 45);
            int brighter = 0, darker = 0, far = 0;
            for (int y = 0; y < before.getHeight(); y++) {
                for (int x = 0; x < before.getWidth(); x++) {
                    int change = light(lit.getRGB(x, y)) - light(before.getRGB(x, y));
                    if (change != 0 && !around.contains(x, y)) far++;
                    else if (change > 20) brighter++;
                    else if (change < -20) darker++;
                }
            }
            check(brighter > 700 && brighter > 2 * darker, sign + ": the sign lights up under the mouse");
            check(far == 0, sign + ": the rest of the room does not change");
            mouseOver(sign, false);
            check(same(before, menuPicture()), sign + ": the sign returns when the mouse leaves");
        }
        mouseOver("Exit", true);
        onScreen(() -> open(MainMenuScreen.class).setEnabled(true));
        press("Game Rules");
        await(() -> open(AcademyDialog.class) != null, "the academy does not open");
        press("Read Rules");
        await(() -> open(QuickRulesDialog.class) != null, "the rulebook does not open");
        press("Got it");
        await(() -> open(QuickRulesDialog.class) == null, "the rulebook does not close");
        press("Back to Main Menu");
        await(() -> isPlaying(), "the way back is not shown");
        await(() -> !isPlaying(), "he does not get back to the sofa");
        onScreen(() -> check(button("Exit").getModel().isRollover() == (button("Exit").getMousePosition() != null),
                "after the way back only a sign that is really under the mouse is lit"));
    }

    /** The mouse comes to a sign or leaves it, and the light of the sign gets to its end. */
    private static void mouseOver(String sign, boolean over) throws Exception {
        onScreen(() -> button(sign).dispatchEvent(new MouseEvent(button(sign),
                over ? MouseEvent.MOUSE_ENTERED : MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 5, 5, 0, false)));
        await(() -> button(sign).getClientProperty("room.light").equals(over ? 1.0 : 0.0),
                sign + ": the sign does not answer to the mouse");
    }

    private static BufferedImage menuPicture() throws Exception {
        Container room = content(open(MainMenuScreen.class));
        BufferedImage picture = new BufferedImage(room.getWidth(), room.getHeight(), BufferedImage.TYPE_INT_RGB);
        onScreen(() -> {
            Graphics2D g = picture.createGraphics();
            room.paint(g);
            g.dispose();
        });
        return picture;
    }

    private static int light(int rgb) {
        return (rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255);
    }

    private static boolean same(BufferedImage one, BufferedImage two) {
        for (int y = 0; y < one.getHeight(); y++) {
            for (int x = 0; x < one.getWidth(); x++) if (one.getRGB(x, y) != two.getRGB(x, y)) return false;
        }
        return true;
    }

    private static void checkWayThereAndBack(String sign, Class<? extends Window> page, String back) throws Exception {
        Rectangle place = open(MainMenuScreen.class).getBounds();
        long before = System.nanoTime();
        press(sign);
        await(() -> isPlaying(), sign + ": the way does not start");
        check((System.nanoTime() - before) / 1_000_000 < FIRST_MOVE_MILLIS, sign + ": a click is answered in less than a second");
        check(open(page) == null, sign + ": the page waits for the end of the way");
        await(() -> open(page) != null, sign + ": the page does not open");
        if (JFrame.class.isAssignableFrom(page)) {
            await(() -> open(MainMenuScreen.class) == null, sign + ": the menu does not close");
            check(open(page).getBounds().equals(place), sign + ": the page opens in the same place");
        }
        press(back);
        await(() -> isPlaying(), sign + ": the way back is not shown");
        check(open(page) == null, sign + ": the page is closed on the way back");
        await(() -> open(MainMenuScreen.class) != null && !isPlaying(), sign + ": he does not get back to the sofa");
        check(true, sign + ": there, and back to the sofa");
    }

    /** A click during the way opens the page at once, but the second click of a double click does not. */
    private static void checkSkipping() throws Exception {
        press("New Game");
        await(() -> open(GameSetupScreen.class) != null && open(MainMenuScreen.class) == null, "the settings do not open");
        onScreen(() -> {
            JButton back = button("Back to Menu");
            back.doClick(0);
            back.doClick(0);
        });
        await(() -> open(MainMenuScreen.class) != null && open(GameSetupScreen.class) == null && isPlaying(), "no way back");
        int[] menus = {0};
        onScreen(() -> {
            for (Window window : Window.getWindows()) if (window instanceof MainMenuScreen && window.isDisplayable()) menus[0]++;
        });
        check(menus[0] == 1, "a double click on Back opens only one home screen");
        await(() -> !isPlaying(), "he does not get back to the sofa");
        press("Game History");
        await(() -> isPlaying(), "the way does not start");
        press("Game History");
        Thread.sleep(150);
        check(isPlayingNow() && open(GameHistoryScreen.class) == null, "a double click does not skip the way");
        Thread.sleep(900);
        long before = System.nanoTime();
        press("Game History");
        await(() -> open(GameHistoryScreen.class) != null, "the skipped page does not open");
        check((System.nanoTime() - before) / 1_000_000 < 1500, "a later click skips the way");
        await(() -> open(MainMenuScreen.class) == null, "the menu does not close");
        press("Back to Main Menu");
        await(() -> isPlaying(), "the way back is not shown");
        press("New Game");
        await(() -> open(GameSetupScreen.class) != null, "a sign does not work on the way back");
        check(open(GameHistoryScreen.class) == null, "a sign can be pressed also on the way back");
        await(() -> open(MainMenuScreen.class) == null, "the menu does not close");
        press("Back to Menu");
        await(() -> open(MainMenuScreen.class) != null && open(GameSetupScreen.class) == null && isPlaying(), "no way back");
        await(() -> !isPlaying(), "he does not get back to the sofa");
    }

    private static void checkQuestionManagementInsideMonitor() throws Exception {
        Path folder = Files.createTempDirectory("ludo-home-");
        AdminCredentials credentials = new AdminCredentials(folder.resolve("admin-auth.properties"));
        credentials.create("TestLoginOnly!2026".toCharArray());
        onScreen(() -> {
            open(MainMenuScreen.class).dispose();
            new AdminLoginScreen(new QuestionController(credentials)).setVisible(true);
        });
        Container login = content(open(AdminLoginScreen.class));
        onScreen(() -> {
            find(login, JTextField.class).setText("admin");
            find(login, JPasswordField.class).setText("wrong");
        });
        press("Login to Dashboard");
        Thread.sleep(500);
        check(open(QuestionManagementScreen.class) == null && open(AdminLoginScreen.class) != null,
                "a wrong password does not open question management");
        onScreen(() -> find(login, JPasswordField.class).setText("TestLoginOnly!2026"));
        press("Login to Dashboard");
        await(() -> open(QuestionManagementScreen.class) != null && open(AdminLoginScreen.class) == null,
                "the right password does not open question management");
        Window management = open(QuestionManagementScreen.class);
        press("+ Add Question");
        await(() -> open(QuestionEditorDialog.class) != null, "the editor does not open");
        checkInsideMonitor((JDialog) open(QuestionEditorDialog.class), management, "Add & Save", "the question editor");
        press("Add & Save");
        await(() -> button("OK") != null, "an empty question gives no message");
        checkInsideMonitor((JDialog) top(), management, "OK", "the message about an empty question");
        press("OK");
        await(() -> button("Cancel") != null, "the message does not close");
        press("Cancel");
        await(() -> open(QuestionEditorDialog.class) == null, "the editor does not close");
        press("Delete");
        await(() -> button("Delete question") != null, "the delete question does not open");
        checkInsideMonitor((JDialog) top(), management, "Delete question", "the delete question");
        press("Cancel");
        await(() -> top() == management, "Cancel does not return to the questions");
        press("Back to Main Menu");
        await(() -> isPlaying(), "the way back from question management is not shown");
        check(open(QuestionManagementScreen.class) == null, "question management: the way back is shown");
        await(() -> !isPlaying(), "he does not get back to the sofa");
        check(open(MainMenuScreen.class) != null, "question management: back to the sofa");
        press("Question Management");
        await(() -> open(AdminLoginScreen.class) != null && open(MainMenuScreen.class) == null, "the login does not open");
        check(open(QuestionManagementScreen.class) == null, "the next visit asks for the password again");
        press("Back to Main Menu");
        await(() -> open(MainMenuScreen.class) != null && isPlaying(), "no way back");
        await(() -> !isPlaying(), "he does not get back to the sofa");
    }

    /** The dialog has no window of its own on the desktop: it covers the page exactly, and all of it is in the monitor. */
    private static void checkInsideMonitor(JDialog dialog, Window management, String text, String what) throws Exception {
        onScreen(() -> {
            Container page = content(management);
            Rectangle all = new Rectangle(page.getLocationOnScreen(), page.getSize());
            check(dialog.isUndecorated() && dialog.getBounds().equals(all), what + " covers exactly the page of the computer");
            Component monitor = content(dialog).getComponent(0);
            JButton button = button(dialog, text);
            Rectangle place = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), content(dialog));
            check(monitor.getBounds().contains(place) && monitor.getHeight() < page.getHeight(), what + " stays inside the monitor");
        });
    }

    private static void checkNewGamePages() throws Exception {
        press("New Game");
        await(() -> open(GameSetupScreen.class) != null && open(MainMenuScreen.class) == null, "the settings do not open");
        press("Continue");
        await(() -> open(GameSetupScreen.class) == null && top() != null && content(top()) instanceof PlayerSetupPanel, "the names page does not open");
        Window game = top();
        press("Start Game");
        Thread.sleep(300);
        check(top() == game, "without names the next page does not open");
        onScreen(() -> {
            int number = 1;
            for (Component child : content(game).getComponents()) {
                if (child instanceof JTextField field) field.setText("Player " + number++);
            }
        });
        press("Start Game");
        await(() -> isTitled("Ludo - Choose Version"), "2D or 3D is not asked");
        onScreen(() -> check(top().getBounds().getSize().equals(content(game).getSize()), "2D or 3D is asked over the same board"));
        press("3D LUDO");
        press("Start Game");
        await(() -> isTitled("Ludo - Choose Your World"), "the world is not asked");
        press("Back");
        await(() -> isTitled("Ludo - Choose Version"), "Back does not return to 2D or 3D");
        press("Back");
        await(() -> top() == game && button("Start Game") != null && button("Start Game").isShowing(), "Back does not return to the names");
        onScreen(() -> check(find(content(game), JTextField.class).getText().equals("Player 1"), "Back keeps the names"));
        press("Start Game");
        await(() -> isTitled("Ludo - Choose Version"), "2D or 3D is not asked again");
        press("2D LUDO");
        press("Start Game");
        await(() -> content(game).getClass().getSimpleName().equals("GameScreen"), "the game does not start");
        check(true, "the settings on the board start a real game");
        check(game.getWidth() == 1150 && game.getHeight() == 800, "the game window keeps its own size");
        onScreen(() -> {
            game.dispose();
            new MainMenuScreen().setVisible(true);
        });
        Thread.sleep(200);
    }

    private static void checkExit(String sign, boolean simple) throws Exception {
        press(sign);
        if (!simple) {
            await(() -> isPlaying(), "the way out is not shown");
            check(open(MainMenuScreen.class) != null, "he walks out before the program closes");
        }
        await(() -> top() == null, "the program does not close");
        onScreen(() -> {
            boolean left = false;
            for (Window window : Window.getWindows()) left |= window.isDisplayable();
            check(!left, "no window is left after the exit, so the program ends");
        });
    }

    // ------------------------------------------------------------------

    private static void onScreen(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    /** Presses a button of the front window as a person does, so a page that waits for an answer does not stop the check. */
    private static void press(String text) throws Exception {
        onScreen(() -> {
            JButton found = button(text);
            if (found == null) throw new AssertionError("Button is missing: " + text);
            SwingUtilities.invokeLater(() -> found.doClick(0));
        });
        onScreen(() -> { });
    }

    private static void await(BooleanSupplier condition, String problem) throws Exception {
        long end = System.currentTimeMillis() + LONGEST_WAY_MILLIS;
        boolean[] reached = {false};
        while (!reached[0]) {
            if (System.currentTimeMillis() > end) throw new AssertionError(problem);
            onScreen(() -> reached[0] = condition.getAsBoolean());
            if (!reached[0]) Thread.sleep(10);
        }
    }

    private static boolean isPlayingNow() throws Exception {
        boolean[] playing = new boolean[1];
        onScreen(() -> playing[0] = isPlaying());
        return playing[0];
    }

    private static boolean isPlaying() {
        Window menu = open(MainMenuScreen.class);
        if (menu == null) return false;
        try {
            Container room = content(menu);
            Method playing = room.getClass().getDeclaredMethod("isPlaying");
            playing.setAccessible(true);
            return (boolean) playing.invoke(room);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static boolean isTitled(String title) {
        return top() instanceof JDialog dialog && title.equals(dialog.getTitle());
    }

    private static Window open(Class<? extends Window> type) {
        for (Window window : Window.getWindows()) {
            if (type.isInstance(window) && window.isShowing()) return window;
        }
        return null;
    }

    /** The window that the player works with now: the newest dialog, or the newest frame when there is no dialog. */
    private static Window top() {
        Window found = null;
        for (Window window : Window.getWindows()) {
            if (!window.isShowing()) continue;
            if (window instanceof JDialog || window instanceof JFrame && !(found instanceof JDialog)) found = window;
        }
        return found;
    }

    private static Container content(Window window) {
        return window instanceof JDialog dialog ? dialog.getContentPane() : ((JFrame) window).getContentPane();
    }

    private static JButton button(String text) {
        return top() == null ? null : button(content(top()), text);
    }

    private static JButton button(Container parent, String text) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) return button;
            JButton found = child instanceof Container container ? button(container, text) : null;
            if (found != null) return found;
        }
        return null;
    }

    private static <T extends JComponent> T find(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && (type != JTextField.class || !(child instanceof JPasswordField))) return type.cast(child);
            T found = child instanceof Container container ? find(container, type) : null;
            if (found != null) return found;
        }
        return null;
    }
}
