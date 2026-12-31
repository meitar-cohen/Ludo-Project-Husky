import View.AcademyPanel;
import org.junit.Test;

import Controller.BoardGeometry;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

/** Exercises the actual Swing buttons without requiring a window or the live game singleton. */
public class AcademyPanelTest {
    private JButton find(Container parent,String name) {
        for(Component child:parent.getComponents()) {
            if(child instanceof JButton button && name.equals(button.getName())) return button;
            if(child instanceof Container nested) {
                JButton found=find(nested,name);
                if(found!=null) return found;
            }
        }
        return null;
    }
    private JLabel findLabel(Container parent,String name){
        for(Component child:parent.getComponents()){
            if(child instanceof JLabel label && name.equals(label.getName()))return label;
            if(child instanceof Container nested){
                JLabel found=findLabel(nested,name);
                if(found!=null)return found;
            }
        }
        return null;
    }

    private JButton button(Container parent,String name) {
        JButton found=find(parent,name);
        assertNotNull(name,found);return found;
    }
    private void click(Container panel,String name) {
        JButton b=button(panel,name);assertTrue(name,b.isEnabled());b.doClick(0);
    }
    private void layout(Container c) {
        c.doLayout();
        for(Component child:c.getComponents())if(child instanceof Container nested)layout(nested);
    }

    private void mouseClose(AcademyPanel panel,String name) {
        panel.setSize(1280,720);
        layout(panel);
        JButton close=button(panel,name);
        assertNotNull("Close must have an icon",close.getIcon());
        assertEquals("",close.getText());
        assertTrue(close.getWidth()>=close.getIcon().getIconWidth());
        assertTrue(close.getHeight()>=close.getIcon().getIconHeight());
        Point center=SwingUtilities.convertPoint(close,close.getWidth()/2,close.getHeight()/2,panel);
        assertSame("The visible close button receives mouse input",close,
                SwingUtilities.getDeepestComponentAt(panel,center.x,center.y));
        int x=close.getWidth()/2,y=close.getHeight()/2;
        close.dispatchEvent(new MouseEvent(close,MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(),MouseEvent.BUTTON1_DOWN_MASK,x,y,1,false,MouseEvent.BUTTON1));
        close.dispatchEvent(new MouseEvent(close,MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
    }

    @Test public void rulebookCanBeOpenedWithoutStartingTutorial() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AtomicInteger opens=new AtomicInteger();
            AcademyPanel panel=new AcademyPanel(opens::incrementAndGet,()->{});
            click(panel,"readRules");
            assertEquals(1,opens.get());
        });
    }

    @Test public void closeButtonIsAvailableFromAcademyMenu() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AtomicInteger closes=new AtomicInteger();
            AcademyPanel panel=new AcademyPanel(()->{},closes::incrementAndGet);
            mouseClose(panel,"academyMenuClose");
            assertEquals(1,closes.get());
        });
    }

    @Test public void closeButtonExitsAnUnfinishedExercise() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AtomicInteger closes=new AtomicInteger();
            AcademyPanel panel=new AcademyPanel(()->{},closes::incrementAndGet);
            click(panel,"startTutorial");
            click(panel,"academyRoll");
            click(panel,"academyNext");
            click(panel,"academyRoll");
            assertFalse(button(panel,"academyNext").isEnabled());
            assertTrue(button(panel,"academyPawn0_0").isEnabled());
            mouseClose(panel,"academyPracticeClose");
            assertEquals(1,closes.get());
        });
    }

    @Test public void nextIsDisabledUntilCorrectActionIsCompleted() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyPanel panel=new AcademyPanel(()->{},()->{});
            click(panel,"startTutorial");
            assertFalse(button(panel,"academyNext").isEnabled());
            click(panel,"academyRoll");click(panel,"academyNext");
            click(panel,"academyRoll");
            assertFalse(button(panel,"academyNext").isEnabled());
            assertFalse(button(panel,"academyPawn1_0").isEnabled());
            assertFalse(button(panel,"academyPawn0_1").isEnabled());
            assertTrue(button(panel,"academyPawn0_0").isEnabled());
            click(panel,"academyPawn0_0");
            assertTrue(button(panel,"academyNext").isEnabled());
            assertFalse(button(panel,"academyRoll").isEnabled());
        });
    }

    @Test public void retryRestoresTheRollAndRemovesPawnSelection() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyPanel panel=new AcademyPanel(()->{},()->{});
            click(panel,"startTutorial");
            click(panel,"academyRoll");click(panel,"academyNext");
            click(panel,"academyRoll");
            click(panel,"academyRetry");
            assertTrue(button(panel,"academyRoll").isEnabled());
            assertFalse(button(panel,"academyNext").isEnabled());
            assertFalse(button(panel,"academyPawn0_0").isEnabled());
        });
    }

    @Test public void allCurrentExercisesArePlayableAndFinish() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyPanel panel=new AcademyPanel(()->{},()->{});
            click(panel,"startTutorial");
            click(panel,"academyRoll");click(panel,"academyNext");
            for(int i=0;i<2;i++){click(panel,"academyRoll");click(panel,"academyPawn0_0");click(panel,"academyNext");}
            for(int i=0;i<2;i++){click(panel,"academyRoll");click(panel,"academyPawn0_0");}
            click(panel,"academyRoll");
            assertTrue(button(panel,"academyNext").isEnabled());
            click(panel,"academyNext");
            for(int i=0;i<5;i++){
                click(panel,"academyRoll");click(panel,"academyPawn0_0");click(panel,"academyNext");
            }
            click(panel,"academyRoll");
            assertFalse(button(panel,"academyPawn0_0").isEnabled());
            assertTrue(button(panel,"academyPawn0_1").isEnabled());
            click(panel,"academyPawn0_1");
            click(panel,"academyNext");
            for(int i=0;i<2;i++) {
                click(panel,"academyRoll");click(panel,"academyPawn0_0");click(panel,"academyNext");
            }
            click(panel,"academyRoll");click(panel,"academyNext");
            for(int i=0;i<3;i++) {
                click(panel,"academyRoll");click(panel,"academyPawn0_0");
                assertFalse(button(panel,"academyNext").isEnabled());
                assertFalse(button(panel,"academyRoll").isEnabled());
                panel.setSize(900,560);layout(panel);
                for(int j=0;j<4;j++){
                    JButton b=button(panel,"academyAnswer"+j);
                    assertTrue(b.isEnabled() && b.getWidth()>0 && b.getHeight()>=20);
                }
                click(panel,"academyAnswer2");
                assertFalse(button(panel,"academyAnswer2").isEnabled());
                click(panel,"academyNext");
            }
            for(int i=0;i<6;i++) {
                click(panel,"academyRoll");
                click(panel,"academyPawn0_0");
                assertFalse(button(panel,"academyNext").isEnabled());
                assertEquals("Reveal Surprise",button(panel,"academyRoll").getText());
                click(panel,"academyRoll");
                if(i==0) {
                    // A finished pawn remains visible in the goal.
                    layout(panel);
                    assertTrue(button(panel,"academyPawn0_0").isVisible());
                }
                if(i==1) {
                    assertTrue(button(panel,"academyPawn1_0").isEnabled());
                    assertTrue(button(panel,"academyPawn1_1").isEnabled());
                    assertFalse(button(panel,"academyPawn1_2").isEnabled());
                    click(panel,"academyPawn1_1");
                    assertEquals("Roll Die",button(panel,"academyRoll").getText());
                    click(panel,"academyRoll");
                }
                if(i==4) {
                    assertFalse(button(panel,"academyNext").isEnabled());
                    click(panel,"academyRoll");
                    assertFalse(button(panel,"academyNext").isEnabled());
                    click(panel,"academyRoll");
                }
                if(i==5) {
                    assertEquals("Roll UltraBoost",button(panel,"academyRoll").getText());
                    assertFalse(button(panel,"academyNext").isEnabled());
                    click(panel,"academyRoll");
                    click(panel,"academyPawn0_0");
                }
                assertTrue(button(panel,"academyNext").isEnabled());
                click(panel,"academyNext");
            }
            // Three ring transitions and entry to the private home path.
            for(int i=0;i<4;i++){
                click(panel,"academyRoll");
                assertTrue(button(panel,"academyPawn0_0").isEnabled());
                click(panel,"academyPawn0_0");
                click(panel,"academyNext");
            }
            // Overshooting cannot move any pawn.
            click(panel,"academyRoll");
            assertFalse(button(panel,"academyPawn0_0").isEnabled());
            click(panel,"academyNext");
            // Exact step die can finish even if Boost is 1.
            click(panel,"academyRoll");
            assertTrue(button(panel,"academyPawn0_0").isEnabled());
            click(panel,"academyPawn0_0");
            assertEquals("Finish",button(panel,"academyNext").getText());
            click(panel,"academyNext");
            assertFalse(button(panel,"academyRoll").isEnabled());
            assertFalse(button(panel,"academyNext").isEnabled());
            assertTrue(button(panel,"academyCompletionRestart").getParent().getParent().isVisible());
            layout(panel);
            JLabel count=findLabel(panel,"academyCompletionCount");
            assertNotNull(count);
            int total=Enums.TutorialLesson.values().length;
            assertEquals(total+" / "+total+" exercises completed",count.getText());
            assertTrue(count.getHeight()>=count.getPreferredSize().height);
            assertTrue(count.getWidth()>=count.getFontMetrics(count.getFont()).stringWidth(count.getText()));
            BufferedImage image=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();panel.printAll(g);g.dispose();
            click(panel,"academyCompletionRestart");
            assertTrue(button(panel,"academyRoll").isEnabled());
            assertFalse(button(panel,"academyNext").isEnabled());
        });
    }

    @Test public void twoPawnsOnSafeSquareRemainSeparatelyVisible() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyPanel panel=new AcademyPanel(()->{},()->{});
            panel.setSize(1280,720);
            click(panel,"startTutorial");click(panel,"academyRoll");click(panel,"academyNext");
            for(int i=0;i<2;i++){click(panel,"academyRoll");click(panel,"academyPawn0_0");click(panel,"academyNext");}
            for(int i=0;i<2;i++){click(panel,"academyRoll");click(panel,"academyPawn0_0");}
            click(panel,"academyRoll");click(panel,"academyNext");
            click(panel,"academyRoll");click(panel,"academyPawn0_0");click(panel,"academyNext");
            click(panel,"academyRoll");click(panel,"academyPawn0_0");layout(panel);
            Rectangle red=button(panel,"academyPawn0_0").getBounds();
            Rectangle blue=button(panel,"academyPawn1_0").getBounds();
            assertTrue(red.width>0 && blue.width>0);
            assertNotEquals(red,blue);
            assertTrue(Math.abs(red.getCenterY()-blue.getCenterY())<2);
            assertTrue(Math.abs(red.getCenterX()-blue.getCenterX())>8);
        });
    }

    @Test public void academyAndPracticeCanPaintAtDesktopSize() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyPanel panel=new AcademyPanel(()->{},()->{});
            for(int width:new int[]{1280,900}) {
                panel.setSize(width,width==1280?720:560);
                layout(panel);
                BufferedImage preview=new BufferedImage(width,panel.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D g=preview.createGraphics();panel.printAll(g);g.dispose();
            }
            click(panel,"startTutorial");layout(panel);
            click(panel,"academyRoll");click(panel,"academyNext");click(panel,"academyRoll");
            layout(panel);
            JButton pawn=button(panel,"academyPawn0_0");
            assertTrue(pawn.getWidth()>0 && pawn.getHeight()>0);
            BufferedImage preview=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics2D g=preview.createGraphics();panel.printAll(g);g.dispose();
        });
    }

    @Test public void sharedGeometryPreservesFiftyTwoSquaresAndRingOffset() {
        var inner=BoardGeometry.innerPath(0);
        var shifted=BoardGeometry.innerPath(2);
        assertEquals(52,inner.size());
        assertEquals(52,new HashSet<>(inner).size());
        assertEquals(new Point(1,6),inner.get(0));
        assertEquals(new Point(8,1),inner.get(13));
        assertEquals(new Point(13,8),inner.get(26));
        assertEquals(new Point(6,13),inner.get(39));
        for(int i=0;i<52;i++)assertEquals(new Point(inner.get(i).x+2,inner.get(i).y+2),shifted.get(i));
    }
}
