package View;

/** Finite, monotonic timeline independent of Swing and the game model. */
public final class SurpriseAnimationTimeline {
    public static final long DURATION_MILLIS = 1850;
    private long startedAt;
    private boolean running;
    private double progress;

    public void start(long nowNanos) {
        startedAt = nowNanos;
        progress = 0;
        running = true;
    }

    public double advance(long nowNanos) {
        if (running) {
            double elapsed = (nowNanos - startedAt) / (DURATION_MILLIS * 1_000_000.0);
            progress = Math.max(progress, Math.min(1, Math.max(0, elapsed)));
            if (progress == 1) running = false;
        }
        return progress;
    }

    /** Freeze this timeline; no scheduled completion can advance it afterward. */
    public void cancel() { running = false; }
    public boolean isRunning() { return running; }
    public double progress() { return progress; }
}
