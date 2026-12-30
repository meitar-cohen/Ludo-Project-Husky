import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.lang.reflect.Constructor;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import Controller.SurpriseResolution;
import Enums.SurpriseEventType;
import View.SurpriseRevealPanel;
import View.SurpriseVisual;

/** פותח את ששת חלונות ההפתעות באופן אוטומטי, ללא משחק ידני. */
public final class SurprisePresentationSmokeCheck {
    public static void main(String[] args) throws Exception {
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            System.out.println("SKIP - Swing display is not available");
            return;
        }
        SwingUtilities.invokeAndWait(() -> {
            try {
                Class<?> cls = Class.forName("View.SurpriseDialog");
                Constructor<?> c = cls.getDeclaredConstructor(Window.class, SurpriseVisual.class);
                c.setAccessible(true);
                for (SurpriseEventType type : SurpriseEventType.values()) {
                    boolean opponent=type==SurpriseEventType.MOVE_OPPONENT_BACK;
                    boolean backward=opponent || type==SurpriseEventType.BACK_3_SQUARES;
                    SurpriseVisual visual=SurpriseVisual.fromResolution(
                            new SurpriseResolution(type,0,0,backward?4:-1,backward?2:-1,
                                    type.getHeading(),"Resolved surprise"), Color.BLUE,"Blue",opponent?5:0);
                    JDialog dialog=(JDialog)c.newInstance(null,visual);
                    SurpriseRevealPanel panel=(SurpriseRevealPanel)dialog.getContentPane();
                    JButton button=(JButton)find(panel,"surpriseContinue");
                    require(dialog.isModal() && button!=null && button.isEnabled(),"Playable modal reveal");
                    // A failed assertion must never strand an open modal window.
                    final boolean[] animated={false};
                    final boolean[] closedByAction={false};
                    Timer closeTimer=new Timer(240,e->{
                        animated[0]=panel.isAnimating();
                        if(type==SurpriseEventType.LOSE_NEXT_TURN) {
                            dialog.dispatchEvent(new WindowEvent(dialog,WindowEvent.WINDOW_CLOSING));
                        } else if(type==SurpriseEventType.BACK_TO_CASTLE) {
                            dialog.getRootPane().getActionMap().get("closeReveal").actionPerformed(null);
                        } else button.doClick(0);
                        closedByAction[0]=!dialog.isShowing() && !dialog.isDisplayable();
                        if(dialog.isShowing()) dialog.dispose();
                    });
                    closeTimer.setRepeats(false);
                    closeTimer.start();
                    dialog.setVisible(true);
                    require(animated[0],"Animation was not running: "+type);
                    require(closedByAction[0],"The selected close action failed: "+type);
                    require(!dialog.isDisplayable() && !panel.isAnimating(),"Dialog or timer not closed: "+type);
                    System.out.println("PASS - "+type+" animated and closed cleanly");
                }
                // Preserve the legacy entry point used by ResponseTimeCheck.
                Constructor<?> legacy=cls.getDeclaredConstructor(Window.class,String.class,String.class,String.class);
                legacy.setAccessible(true);
                JDialog dialog=(JDialog)legacy.newInstance(null,"OPPONENT DETOUR!","OPPONENT MOVEMENT",
                        "Rolled 5; opponent moves back 3 squares.");
                dialog.dispose();
                System.out.println("PASS - legacy dialog constructor remains available");
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        System.out.println("All surprise presentation checks passed.");
    }
    private static Component find(Container parent,String name) {
        for(Component c:parent.getComponents()){
            if(name.equals(c.getName()))return c;
            if(c instanceof Container child){
                Component found=find(child,name);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static void require(boolean value,String message) {
        if(!value) throw new AssertionError(message);
    }
}
