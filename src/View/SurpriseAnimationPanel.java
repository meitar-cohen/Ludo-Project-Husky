package View;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Objects;

/**
 * View-only surprise reveal. The animation is finite and runs on the EDT;
 * cancelling/removing the panel stops its timer. The last frame remains visible.
 */
public final class SurpriseAnimationPanel extends JPanel {
    private final SurpriseVisual visual;
    private final SurpriseAnimationTimeline timeline = new SurpriseAnimationTimeline();
    private final Timer timer;

    public SurpriseAnimationPanel(SurpriseVisual visual) {
        this.visual = Objects.requireNonNull(visual);
        setName("surpriseAnimation");
        setOpaque(false);
        setPreferredSize(new Dimension(SurpriseSceneArt.W, SurpriseSceneArt.H));
        setMinimumSize(new Dimension(220,110));
        getAccessibleContext().setAccessibleName(visual.type().getHeading());
        getAccessibleContext().setAccessibleDescription(visual.description());
        timer = new Timer(16, event -> {
            timeline.advance(System.nanoTime());
            repaint();
            if (!timeline.isRunning()) ((Timer) event.getSource()).stop();
        });
        timer.setCoalesce(true);
    }

    public void play() {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Animations must start on the EDT");
        timer.stop();
        timeline.start(System.nanoTime());
        repaint();
        timer.start();
    }

    public void stop() { timer.stop();timeline.cancel(); }
    public boolean isAnimating() { return timeline.isRunning() && timer.isRunning(); }
    public double getProgress() { return timeline.progress(); }
    @Override public void removeNotify() { stop();super.removeNotify(); }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        paintFrame((Graphics2D)graphics, visual, timeline.progress(), getWidth(), getHeight());
    }

    /** Deterministic renderer: usable by both Swing and off-screen regression tests. */
    public static void paintFrame(Graphics2D graphics, SurpriseVisual visual,
            double progress, int width, int height) {
        if(width<=0 || height<=0)return;
        Graphics2D g=(Graphics2D)graphics.create();
        SurpriseSceneArt.quality(g);
        double t=SurpriseSceneArt.clamp(progress);
        double scale=Math.min(width/(double)SurpriseSceneArt.W,height/(double)SurpriseSceneArt.H);
        g.translate((width-SurpriseSceneArt.W*scale)/2,(height-SurpriseSceneArt.H*scale)/2);
        g.scale(scale,scale);
        g.clip(new RoundRectangle2D.Double(0,0,SurpriseSceneArt.W,SurpriseSceneArt.H,28,28));
        SurpriseSceneArt.backdrop(g,visual.accent(),t);
        switch(visual.type()){
            case GO_TO_FINISH -> SurpriseRewardScenes.finish(g,visual,t);
            case EXTRA_ULTRABOOST_TURN -> SurpriseRewardScenes.ultraBoost(g,visual,t);
            case BACK_TO_CASTLE -> SurprisePenaltyScenes.castle(g,visual,t);
            case BACK_3_SQUARES -> SurprisePenaltyScenes.backThree(g,visual,t);
            case MOVE_OPPONENT_BACK -> SurprisePenaltyScenes.opponent(g,visual,t);
            case LOSE_NEXT_TURN -> SurprisePenaltyScenes.skip(g,visual,t);
        }
        g.dispose();
    }
}
