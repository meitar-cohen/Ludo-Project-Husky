import Controller.SurpriseResolution;
import Enums.SurpriseEventType;
import View.SurpriseAnimationPanel;
import View.SurpriseAnimationTimeline;
import View.SurpriseVisual;
import org.junit.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/** Deterministic presentation tests; run without opening a window. */
public class SurpriseAnimationTest {
    private SurpriseVisual visual(SurpriseEventType type, int from, int to, int die) {
        return SurpriseVisual.fromResolution(new SurpriseResolution(type, 0, 0, from, to,
                "TEST", "Resolved by the game"), Color.RED, "Red", die);
    }

    @Test public void timelineIsFiniteAndMonotonic() {
        SurpriseAnimationTimeline timeline = new SurpriseAnimationTimeline();
        timeline.start(1000);
        long duration = SurpriseAnimationTimeline.DURATION_MILLIS * 1_000_000L;
        assertEquals(0, timeline.advance(1000), 0);
        assertEquals(.5, timeline.advance(1000+duration/2), .000001);
        assertEquals(.5, timeline.advance(1000+duration/4), .000001);
        assertEquals(1, timeline.advance(1000+duration*4), 0);
        assertFalse(timeline.isRunning());
        assertEquals(1, timeline.advance(Long.MAX_VALUE), 0);
    }

    @Test public void cancelStopsTimelineAndNewPlayResetsIt() {
        SurpriseAnimationTimeline timeline = new SurpriseAnimationTimeline();
        timeline.start(0);
        timeline.advance(100_000_000L);
        double p=timeline.progress();
        timeline.cancel();
        assertFalse(timeline.isRunning());
        assertEquals(p,timeline.advance(Long.MAX_VALUE),0);
        timeline.start(5000);
        assertTrue(timeline.isRunning());
        assertEquals(0,timeline.progress(),0);
    }

    @Test public void actualMovementIsUsedEvenWhenBlockedOrNearStart() {
        for(int moved=0;moved<=3;moved++){
            SurpriseVisual v=visual(SurpriseEventType.BACK_3_SQUARES,3,3-moved,0);
            assertEquals(moved,v.stepsBack());
            assertEquals(moved==0?"NO MOVEMENT":"−"+moved+(moved==1?" STEP":" STEPS"),v.resultLabel());
        }
    }

    @Test public void noOpponentIsNotPresentedAsAMove() {
        SurpriseVisual v=visual(SurpriseEventType.MOVE_OPPONENT_BACK,-1,-1,0);
        assertFalse(v.hasTarget());
        assertEquals(0,v.stepsBack());
        assertEquals("NO TARGET",v.resultLabel());
    }

    @Test public void resolvedOpponentDieAndPawnColourArePreserved() {
        SurpriseVisual v=SurpriseVisual.fromResolution(new SurpriseResolution(
                SurpriseEventType.MOVE_OPPONENT_BACK,1,2,10,8,"OPPONENT","Blocked after 2"),
                Color.BLUE,"Blue player",5);
        assertTrue(v.hasTarget());
        assertEquals(2,v.stepsBack());
        assertEquals(5,v.normalDie());
        assertEquals(Color.BLUE,v.pawnColor());
        assertEquals("Blue player",v.affectedName());
    }

    private static BufferedImage paint(SurpriseVisual visual, double p,int w,int h) {
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        SurpriseAnimationPanel.paintFrame(g,visual,p,w,h);
        g.dispose();
        return image;
    }

    @Test public void frameScalesAndClipsToItsOwnCanvas() {
        for(int[] size:new int[][]{{760,300},{380,150},{300,240}}){
            BufferedImage frame=paint(visual(SurpriseEventType.GO_TO_FINISH,-1,-1,0),.6,size[0],size[1]);
            assertTrue((frame.getRGB(size[0]/2,size[1]/2)>>>24)>0);
            assertEquals(0,frame.getRGB(0,0)>>>24);
        }
    }
    private static int differentPixels(BufferedImage a,BufferedImage b) {
        int different=0;
        for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)
            if(a.getRGB(x,y)!=b.getRGB(x,y))different++;
        return different;
    }

    @Test public void bothRewardScenesChangeThroughoutTheReveal() {
        for(SurpriseEventType effect:new SurpriseEventType[]{
                SurpriseEventType.GO_TO_FINISH,SurpriseEventType.EXTRA_ULTRABOOST_TURN}){
            SurpriseVisual v=visual(effect,-1,-1,0);
            assertTrue(differentPixels(paint(v,0,380,150),paint(v,.65,380,150))>2500);
            assertTrue(differentPixels(paint(v,.65,380,150),paint(v,1,380,150))>1000);
        }
    }

    @Test public void rewardIllustrationsAreDistinct() {
        BufferedImage finish=paint(visual(SurpriseEventType.GO_TO_FINISH,-1,-1,0),.85,380,150);
        BufferedImage boost=paint(visual(SurpriseEventType.EXTRA_ULTRABOOST_TURN,-1,-1,0),.85,380,150);
        assertTrue(differentPixels(finish,boost)>10000);
        assertEquals("EXTRA ROLL",visual(SurpriseEventType.EXTRA_ULTRABOOST_TURN,-1,-1,0).resultLabel());
    }

    @Test public void everySetbackSceneIsAnimatedAndDistinct() {
        SurpriseVisual[] scenes={
                visual(SurpriseEventType.BACK_TO_CASTLE,-1,-1,0),
                visual(SurpriseEventType.BACK_3_SQUARES,5,2,0),
                visual(SurpriseEventType.MOVE_OPPONENT_BACK,8,6,5),
                visual(SurpriseEventType.LOSE_NEXT_TURN,-1,-1,0)};
        for(int i=0;i<scenes.length;i++){
            BufferedImage finalFrame=paint(scenes[i],1,380,150);
            assertTrue(differentPixels(paint(scenes[i],0,380,150),finalFrame)>800);
            for(int j=0;j<i;j++)assertTrue(differentPixels(finalFrame,paint(scenes[j],1,380,150))>10000);
        }
    }

    @Test public void blockedMoveAndNoOpponentHaveTheirOwnFrames() {
        SurpriseVisual blocked=visual(SurpriseEventType.BACK_3_SQUARES,3,3,0);
        SurpriseVisual regular=visual(SurpriseEventType.BACK_3_SQUARES,3,0,0);
        assertTrue(differentPixels(paint(blocked,1,380,150),paint(regular,1,380,150))>1000);
        SurpriseVisual none=visual(SurpriseEventType.MOVE_OPPONENT_BACK,-1,-1,0);
        SurpriseVisual target=visual(SurpriseEventType.MOVE_OPPONENT_BACK,6,3,5);
        assertTrue(differentPixels(paint(none,.8,380,150),paint(target,.8,380,150))>1500);
    }

    @Test public void allSixScenesPaintAtSmallAndDesktopSizes() {
        for(SurpriseEventType type:SurpriseEventType.values()){
            SurpriseVisual v=visual(type,type==SurpriseEventType.MOVE_OPPONENT_BACK?5:-1,
                    type==SurpriseEventType.MOVE_OPPONENT_BACK?3:-1, type==SurpriseEventType.MOVE_OPPONENT_BACK?4:0);
            for(double progress:new double[]{0,.4,1}){
                for(int[] size:new int[][]{{760,300},{320,135}}){
                    BufferedImage image=paint(v,progress,size[0],size[1]);
                    assertTrue((image.getRGB(size[0]/2,size[1]/2)>>>24)>0);
                }
            }
        }
    }

}
