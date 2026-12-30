import Enums.SurpriseEventType;
import View.AcademyRulebookPanel;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

/** Read-only rulebook navigation, content and responsive layout on the Swing event thread. */
public class AcademyRulebookTest {
    private Component find(Container parent,String name){
        for(Component child:parent.getComponents()){
            if(name.equals(child.getName()))return child;
            if(child instanceof Container nested){
                Component found=find(nested,name);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private Component named(Container parent,String name){
        Component result=find(parent,name);assertNotNull(name,result);return result;
    }
    private JButton button(Container panel,String name){
        return (JButton)named(panel,name);
    }
    private void layout(Container panel){
        panel.doLayout();
        for(Component child:panel.getComponents())if(child instanceof Container nested)layout(nested);
    }
    private void fit(AcademyRulebookPanel panel,int w,int h){
        panel.setSize(w,h);
        for(int i=0;i<3;i++)layout(panel);
    }
    private String title(AcademyRulebookPanel panel){
        return ((JLabel)named(panel,"rulebookTitle")).getText();
    }
    private JScrollPane scroll(AcademyRulebookPanel panel){
        return (JScrollPane)named(panel,"rulebookScroll");
    }
    private String content(Container panel){
        StringBuilder text=new StringBuilder();
        for(Component child:panel.getComponents()){
            if(child instanceof JTextArea area)text.append(area.getText()).append('\n');
            else if(child instanceof Container nested)text.append(content(nested));
        }
        return text.toString();
    }

    @Test public void everyChapterCanBeOpenedDirectly() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyRulebookPanel panel=new AcademyRulebookPanel(()->{});
            String[] names={"Getting started","Dice & difficulty","Routes & goal","Capture & protection","Question squares","Surprise squares"};
            for(int page=0;page<names.length;page++){
                button(panel,"rulebookChapter"+page).doClick(0);
                assertEquals(names[page],title(panel));
                for(int tab=0;tab<names.length;tab++)
                    assertEquals(page==tab,button(panel,"rulebookChapter"+tab).isSelected());
            }
        });
    }

    @Test public void previousAndNextRespectChapterBoundaries() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyRulebookPanel panel=new AcademyRulebookPanel(()->{});
            JButton previous=button(panel,"rulebookPrevious"),next=button(panel,"rulebookNext");
            assertFalse(previous.isEnabled());
            for(int i=0;i<5;i++){assertTrue(next.isEnabled());next.doClick(0);}
            assertEquals("Surprise squares",title(panel));
            assertFalse(next.isEnabled());
            for(int i=0;i<5;i++){assertTrue(previous.isEnabled());previous.doClick(0);}
            assertEquals("Getting started",title(panel));
            assertFalse(previous.isEnabled());
        });
    }

    @Test public void chapterNavigationResetsScrollPosition() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyRulebookPanel panel=new AcademyRulebookPanel(()->{});
            button(panel,"rulebookChapter5").doClick(0);
            fit(panel,720,540);
            JViewport viewport=scroll(panel).getViewport();
            viewport.setViewPosition(new Point(0,100));
            assertTrue(viewport.getViewPosition().y>0);
            button(panel,"rulebookPrevious").doClick(0);
            assertEquals(new Point(0,0),viewport.getViewPosition());
        });
    }

    @Test public void eachExitReturnsToAcademyExactlyOnce() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            for(String name:new String[]{"rulebookClose","rulebookBack","quickRulesGotItButton"}){
                AtomicInteger closes=new AtomicInteger();
                AcademyRulebookPanel panel=new AcademyRulebookPanel(closes::incrementAndGet);
                JButton exit=button(panel,name);
                assertTrue(exit.isEnabled());
                if(name.equals("rulebookClose"))assertNotNull(exit.getIcon());
                exit.doClick(0);
                assertEquals(1,closes.get());
            }
        });
    }

    @Test public void surpriseChancesAreSourcedFromGameEnum() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyRulebookPanel panel=new AcademyRulebookPanel(()->{});
            button(panel,"rulebookChapter5").doClick(0);
            int sum=0;
            for(SurpriseEventType effect:SurpriseEventType.values()){
                JComponent diagram=(JComponent)named(panel,"rulebookSurprise_"+effect.name());
                assertEquals(effect.getProbabilityPercent()+"% chance",diagram.getToolTipText());
                sum+=effect.getProbabilityPercent();
            }
            assertEquals(100,sum);
        });
    }

    @Test public void diceAndQuestionsContainDifficultyAndBoundaryRules() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyRulebookPanel panel=new AcademyRulebookPanel(()->{});
            button(panel,"rulebookChapter1").doClick(0);
            String dice=content(panel);
            assertTrue(dice.contains("Boost (1–3)"));
            assertTrue(dice.contains("Boost (1–6)"));
            assertTrue(dice.contains("Boost = 1"));
            assertTrue(dice.contains("UltraBoost bonus"));
            button(panel,"rulebookChapter4").doClick(0);
            String questions=content(panel);
            for(int i=1;i<=3;i++){
                assertTrue(questions.contains("move "+i+" square"));
            }
            assertTrue(questions.contains("step 0"));
            assertTrue(questions.contains("does not trigger another"));
        });
    }

    private void checkText(Container parent){
        for(Component child:parent.getComponents()){
            if(child instanceof JTextArea area){
                assertTrue("Clipped text: "+area.getText(),
                    area.getHeight()>=area.getPreferredSize().height);
            }
            if(child instanceof Container nested)checkText(nested);
        }
    }

    @Test public void allChaptersFitReadableCardsAtSmallAndLargeSizes() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            AcademyRulebookPanel panel=new AcademyRulebookPanel(()->{});
            for(int[] size:new int[][]{{720,540},{1280,720}}){
                for(int page=0;page<6;page++){
                    button(panel,"rulebookChapter"+page).doClick(0);
                    fit(panel,size[0],size[1]);
                    checkText(panel);
                    JViewport viewport=scroll(panel).getViewport();
                    Container cards=(Container)viewport.getView();
                    Component last=cards.getComponent(cards.getComponentCount()-1);
                    assertTrue(last.getY()+last.getHeight()<=cards.getHeight());
                    assertTrue(last.getX()+last.getWidth()<=viewport.getWidth());
                    int maxY=Math.max(0,cards.getHeight()-viewport.getHeight());
                    viewport.setViewPosition(new Point(0,maxY));
                    assertTrue(last.getY()+last.getHeight()<=viewport.getViewPosition().y+viewport.getHeight());
                }
            }
        });
    }
}
