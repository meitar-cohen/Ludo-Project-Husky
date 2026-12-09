package View;

import java.awt.GraphicsEnvironment;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import java.awt.GridLayout;
import javax.sound.sampled.SourceDataLine;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public final class GameSound {

    private static final float SAMPLE_RATE = 44100f;
    private static volatile boolean muted = false;
    private static final AtomicInteger GENERATION = new AtomicInteger(0);

    private static final ExecutorService PLAYER = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(4),
            r -> {
                Thread t = new Thread(r, "ludo-sound");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.DiscardOldestPolicy());

    private GameSound() {
    }

    public static boolean isMuted() {
        return muted;
    }

    public static void setMuted(boolean value) {
        muted = value;
        if (value) {
            GENERATION.incrementAndGet();
        }
    }

    // שקשוק קוביות עדין ביד
    public static void playDiceRoll() {
        int myGen = GENERATION.incrementAndGet();
        runAudio(myGen, line -> {
            if (cancelled(myGen)) return;
            byte[] rattle = buildDiceShake(480, 0.28);
            line.write(rattle, 0, rattle.length);
        });
    }

    // צעד עמום עדין אחד (יציאה מהטירה / כניסה למסלול הבית)
    public static void playStep() {
        playSteps(1, 0);
    }

    public static void playMove() {
        playStep();
    }

    // צעדים רכים לאורך המסלול (קדימה או אחורה)
    public static void playSteps(int count, int stepDelayMs) {
        int steps = Math.min(Math.max(count, 1), 25);
        int myGen = GENERATION.incrementAndGet();
        runAudio(myGen, line -> {
            byte[] leftFoot = buildFootstep(72, 138.0, 0.34);
            byte[] rightFoot = buildFootstep(72, 122.0, 0.31);
            int gapMs = Math.max(0, stepDelayMs - 72);
            for (int i = 0; i < steps; i++) {
                if (cancelled(myGen)) return;
                byte[] foot = (i % 2 == 0) ? leftFoot : rightFoot;
                line.write(foot, 0, foot.length);
                if (i < steps - 1 && gapMs > 0) {
                    int remaining = gapMs;
                    while (remaining > 0) {
                        if (cancelled(myGen)) return;
                        int slice = Math.min(30, remaining);
                        writeSilence(line, slice);
                        remaining -= slice;
                    }
                }
            }
        });
    }

    // שריון למשבצת הגנה
    public static void playShield() {
        int myGen = GENERATION.incrementAndGet();
        runAudio(myGen, line -> {
            if (cancelled(myGen)) return;
            byte[] clink = buildMetallicClink(50, 0.22);
            line.write(clink, 0, clink.length);
            writeSilence(line, 18);
            if (cancelled(myGen)) return;
            byte[] armorLock = buildShieldChord(210, 0.20);
            line.write(armorLock, 0, armorLock.length);
        });
    }

    // פתיחת שאלה
    public static void playQuestion() {
        playSequence(new double[][]{
            {587.33, 587.33, 80, 20},
            {783.99, 783.99, 145, 0}
        }, 0.16, true);
    }

    // תשובה נכונה
    public static void playCorrect() {
        playSequence(new double[][]{
            {523.25, 523.25, 80, 15},
            {659.25, 659.25, 80, 15},
            {783.99, 783.99, 155, 0}
        }, 0.20, true);
    }

    // תשובה שגויה
    public static void playWrong() {
        playSequence(new double[][]{
            {293.66, 293.66, 110, 20},
            {220.00, 200.00, 175, 0}
        }, 0.18, true);
    }

    // משבצת הפתעה
    public static void playSurprise() {
        playSequence(new double[][]{
            {440.00, 440.00, 65, 14},
            {554.37, 554.37, 65, 14},
            {659.25, 659.25, 65, 14},
            {880.00, 880.00, 155, 0}
        }, 0.14, true);
    }

    // אכילת כלי
    public static void playCapture() {
        playSequence(new double[][]{
            {520, 260, 110, 15},
            {200, 150, 140, 0}
        }, 0.25, false);
    }

    // כלי הגיע ליעד
    public static void playGoal() {
        playSequence(new double[][]{
            {523.25, 523.25, 75, 12},
            {659.25, 659.25, 75, 12},
            {783.99, 783.99, 75, 12},
            {1046.50, 1046.50, 185, 0}
        }, 0.22, true);
    }

    // ניצחון וסיום משחק
    public static void playWin() {
        playSequence(new double[][]{
            {523.25, 523.25, 95, 15},
            {659.25, 659.25, 95, 15},
            {783.99, 783.99, 95, 15},
            {1046.50, 1046.50, 140, 25},
            {783.99, 783.99, 85, 15},
            {1046.50, 1046.50, 260, 0}
        }, 0.24, true);
    }

    private interface AudioTask {
        void play(SourceDataLine line);
    }

    private static boolean cancelled(int myGen) {
        return muted || GENERATION.get() != myGen;
    }

    private static void runAudio(int myGen, AudioTask task) {
        if (muted || GraphicsEnvironment.isHeadless()) {
            return;
        }
        PLAYER.execute(() -> {
            if (cancelled(myGen)) {
                return;
            }
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                line.open(format);
                line.start();
                task.play(line);
                if (cancelled(myGen)) {
                    line.flush();
                } else {
                    line.drain();
                }
                line.stop();
            } catch (Throwable ignored) {
                // Ignore audio errors when no audio output device is available.
            }
        });
    }

    private static void playSequence(double[][] notes, double volume, boolean soft) {
        int myGen = GENERATION.incrementAndGet();
        runAudio(myGen, line -> {
            for (double[] note : notes) {
                if (cancelled(myGen)) return;
                byte[] pcm = buildTone(note[0], note[1], (int) note[2], volume, soft);
                line.write(pcm, 0, pcm.length);
                int gapMs = (int) note[3];
                if (gapMs > 0) {
                    writeSilence(line, gapMs);
                }
            }
        });
    }

    private static void writeSilence(SourceDataLine line, int ms) {
        int bytes = Math.max(2, (int) (SAMPLE_RATE * ms / 1000.0) * 2);
        line.write(new byte[bytes], 0, bytes);
    }

    // שקשוק קוביות עדין ביד: 4 פעימות קצובות של נקישות רכות וצפופות
    private static byte[] buildDiceShake(int totalMs, double volume) {
        int totalSamples = (int) (SAMPLE_RATE * totalMs / 1000.0);
        double[] mix = new double[totalSamples];

        int[] tapTimesMs = {
            0, 17, 33,
            115, 131, 148,
            232, 249, 265,
            350, 368
        };
        double[] tapHz = {
            720, 860, 670,
            790, 910, 710,
            750, 880, 690,
            760, 650
        };
        double[] tapGains = {
            0.48, 0.62, 0.42,
            0.64, 0.78, 0.52,
            0.60, 0.74, 0.48,
            0.52, 0.36
        };

        int tapSamples = (int) (SAMPLE_RATE * 0.020);
        for (int k = 0; k < tapTimesMs.length; k++) {
            int offset = (int) (SAMPLE_RATE * tapTimesMs[k] / 1000.0);
            double baseFreq = tapHz[k];
            double gain = tapGains[k];
            double phase = 0.0;
            for (int i = 0; i < tapSamples && offset + i < totalSamples; i++) {
                double t = i / SAMPLE_RATE;
                double freq = baseFreq * (1.0 - 0.14 * Math.min(1.0, t / 0.004));
                phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
                double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.001));
                double body = 0.60 * Math.sin(phase) * Math.exp(-t * 250.0);
                double overtone = 0.28 * Math.sin(phase * 2.42) * Math.exp(-t * 560.0);
                double warmth = 0.26 * Math.sin(phase * 0.54) * Math.exp(-t * 175.0);
                mix[offset + i] += (body + overtone + warmth) * attack * gain;
            }
        }

        byte[] data = new byte[totalSamples * 2];
        for (int i = 0; i < totalSamples; i++) {
            short sample = clampSample(mix[i] * volume * 32767.0);
            data[i * 2] = (byte) (sample & 0xFF);
            data[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return data;
    }

    // צעד רך ועמום
    private static byte[] buildFootstep(int durationMs, double startHz, double volume) {
        int samples = Math.max(1, (int) (SAMPLE_RATE * durationMs / 1000.0));
        byte[] data = new byte[samples * 2];
        Random rng = new Random((long) startHz);
        double phase = 0.0;
        double lpNoise = 0.0;
        for (int i = 0; i < samples; i++) {
            double progress = (double) i / samples;
            double freq = startHz * Math.exp(-progress * 1.15);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.004));
            double thudEnv = attack * Math.exp(-progress * 5.2);
            double thud = 0.88 * Math.sin(phase) + 0.12 * Math.sin(2.0 * phase);

            double rawNoise = rng.nextDouble() * 2.0 - 1.0;
            lpNoise += 0.08 * (rawNoise - lpNoise);
            double scuffEnv = attack * Math.exp(-progress * 12.0);

            double wave = 0.82 * thud * thudEnv + 0.25 * lpNoise * scuffEnv;
            short sample = clampSample(wave * volume * 32767.0);
            data[i * 2] = (byte) (sample & 0xFF);
            data[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return data;
    }

    private static byte[] buildMetallicClink(int durationMs, double volume) {
        int samples = Math.max(1, (int) (SAMPLE_RATE * durationMs / 1000.0));
        byte[] data = new byte[samples * 2];
        Random rng = new Random(7);
        for (int i = 0; i < samples; i++) {
            double t = i / SAMPLE_RATE;
            double progress = (double) i / samples;
            double env = Math.exp(-progress * 6.5);
            double metal = 0.45 * Math.sin(2.0 * Math.PI * 1180.0 * t)
                    + 0.35 * Math.sin(2.0 * Math.PI * 1830.0 * t)
                    + 0.25 * Math.sin(2.0 * Math.PI * 2710.0 * t);
            double hit = (i < samples / 6) ? (rng.nextDouble() * 2.0 - 1.0) * 0.35 : 0.0;
            short sample = clampSample((metal + hit) * env * volume * 32767.0);
            data[i * 2] = (byte) (sample & 0xFF);
            data[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return data;
    }

    private static byte[] buildShieldChord(int durationMs, double volume) {
        int samples = Math.max(1, (int) (SAMPLE_RATE * durationMs / 1000.0));
        byte[] data = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            double t = i / SAMPLE_RATE;
            double progress = (double) i / samples;
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.008));
            double decay = Math.exp(-progress * 3.8);
            double wave = 0.50 * Math.sin(2.0 * Math.PI * 523.25 * t)
                    + 0.35 * Math.sin(2.0 * Math.PI * 783.99 * t)
                    + 0.20 * Math.sin(2.0 * Math.PI * 1567.98 * t)
                    + 0.12 * Math.sin(2.0 * Math.PI * 2093.00 * t);
            short sample = clampSample(wave * attack * decay * volume * 32767.0);
            data[i * 2] = (byte) (sample & 0xFF);
            data[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return data;
    }

    private static byte[] buildTone(double startHz, double endHz, int durationMs, double volume, boolean soft) {
        int samples = Math.max(1, (int) (SAMPLE_RATE * durationMs / 1000.0));
        byte[] data = new byte[samples * 2];
        double phase = 0.0;
        int fadeSamples = Math.min(samples / 3, (int) (SAMPLE_RATE * 0.010));
        for (int i = 0; i < samples; i++) {
            double progress = (double) i / samples;
            double freq = startHz + (endHz - startHz) * progress;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double env = 1.0;
            if (fadeSamples > 0 && i < fadeSamples) {
                env = (double) i / fadeSamples;
            } else if (fadeSamples > 0 && i > samples - fadeSamples) {
                env = (double) (samples - i) / fadeSamples;
            }
            env *= (1.0 - 0.40 * progress);
            double wave = soft
                    ? (0.90 * Math.sin(phase) + 0.10 * Math.sin(2.0 * phase))
                    : (0.75 * Math.sin(phase) + 0.20 * Math.sin(2.0 * phase) + 0.05 * Math.sin(3.0 * phase));
            short sample = clampSample(wave * env * volume * 32767.0);
            data[i * 2] = (byte) (sample & 0xFF);
            data[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return data;
    }

    private static short clampSample(double value) {
        if (value > 32767.0) return 32767;
        if (value < -32768.0) return -32768;
        return (short) value;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Ludo Sound Preview");
            f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            JPanel p = new JPanel(new GridLayout(0, 1, 8, 8));
            p.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
            addPreview(p, "Dice Roll (Shake)", GameSound::playDiceRoll);
            addPreview(p, "Single Step (Castle Exit)", GameSound::playStep);
            addPreview(p, "Footsteps (5 Steps)", () -> playSteps(5, 180));
            addPreview(p, "Shield (Safe Square)", GameSound::playShield);
            addPreview(p, "Question Open", GameSound::playQuestion);
            addPreview(p, "Correct Answer", GameSound::playCorrect);
            addPreview(p, "Wrong Answer", GameSound::playWrong);
            addPreview(p, "Surprise Square", GameSound::playSurprise);
            addPreview(p, "Capture Opponent", GameSound::playCapture);
            addPreview(p, "Piece Reached Goal", GameSound::playGoal);
            addPreview(p, "Victory / Game Over", GameSound::playWin);
            f.setContentPane(p);
            f.setSize(320, 460);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }

    private static void addPreview(JPanel panel, String label, Runnable action) {
        JButton b = new JButton(label);
        b.addActionListener(e -> action.run());
        panel.add(b);
    }
}