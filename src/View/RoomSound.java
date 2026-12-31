package View;

import Enums.HomeDestination;

import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * The sound of the igloo: the tune, and the steps of the bear over it. One thread mixes both into one line,
 * so a step is heard at once and the tune goes on without a break from page to page.
 * Without speakers or without the sound files the igloo is silent, and all the rest works as usual.
 * The sound is muted together with the sounds of the game ({@link GameSound#isMuted()}).
 */
final class RoomSound {
    static final double HOME = 1.0, PAGE = 0.6;

    private static final AudioFormat FORMAT = new AudioFormat(22050f, 16, 2, true, false);
    private static final int FRAME = 4, PART = 441, WAITING = 4 * PART;        // sound frames: 20 and 80 milliseconds
    private static final int STEP_LENGTH = 5512, WOOD_STEPS = 8, PAWS = 4;
    private static final double FADE_SECONDS = 0.8, SILENT_SECONDS = 2, OUT_IN_THE_SNOW = 3.4;
    /** A step is asked for a little before it is seen, because this much sound is always waiting in the line. */
    static final double DELAY = WAITING / (double) FORMAT.getSampleRate();
    static final double TUNE_BEAT = 60.0 / 126;

    /** The seconds at which the paws come down: two front paws, two hind paws, and so on. The ways are in the order of the enum. */
    private static final double[][] DOWN = {
        {.86, .92, 1.20, 1.26, 1.52, 1.60, 1.80, 1.87, 2.06, 2.13, 2.31, 2.39, 2.52, 2.60, 2.78, 2.84},
        {.86, .92, 1.20, 1.26, 1.52, 1.60, 1.80, 1.87, 2.06, 2.10, 2.22, 2.27, 2.51, 2.58, 2.80, 2.88},
        {.86, .92, 1.20, 1.26, 1.52, 1.60, 1.80, 1.87, 2.06, 2.13, 2.30, 2.37, 2.56, 2.63, 2.77, 2.84, 3.02, 3.08,
            3.21, 3.28},
        {},
        {.86, .92, 1.20, 1.26, 1.52, 1.60, 1.80, 1.87, 2.06, 2.13, 2.30, 2.37, 2.56, 2.63, 2.80, 2.87, 3.06, 3.13,
            3.30, 3.37, 3.56, 3.63, 3.80, 3.87, 4.06, 4.13, 4.30, 4.37, 4.56, 4.63}};
    /** The same when the paws leave the floor. The way back is shown backwards, so there these are the steps. */
    private static final double[][] UP = {
        {1.22, 1.30, 1.42, 1.47, 1.72, 1.80, 1.99, 2.06, 2.25, 2.33, 2.55, 2.63, 2.74, 2.84, 3.02, 3.05},
        {1.22, 1.30, 1.42, 1.47, 1.72, 1.80, 1.99, 2.06, 2.25, 2.30, 2.42, 2.50, 2.84, 2.91},
        {1.22, 1.30, 1.42, 1.47, 1.72, 1.80, 1.99, 2.06, 2.25, 2.32, 2.49, 2.56, 2.75, 2.82, 2.95, 3.02, 3.22, 3.28},
        {},
        {}};

    private static final Queue<int[]> NEW_STEPS = new ConcurrentLinkedQueue<>();
    private static volatile double wanted;          // how loud the tune should be; it gets there little by little
    private static volatile long played;            // sound frames of the tune until now
    private static double loudness;
    private static short[] tune, steps;
    private static volatile Thread player;

    private RoomSound() {
    }

    /** Plays the tune, or only changes how loud it is when it is already heard. */
    static void play(double loud) {
        wanted = loud;
        start();
    }

    static void fadeOut() {
        wanted = 0;
    }

    /** The time of the tune that is heard now, so that the bear can move with it. */
    static double seconds() {
        return Math.max(0, played - WAITING) / (double) FORMAT.getSampleRate();
    }

    static boolean isPlaying() {
        return player != null;
    }

    static double[] stepTimes(HomeDestination destination, boolean back) {
        return (back ? UP : DOWN)[destination.ordinal()];
    }

    /** One step of the bear: outside it is a step in the snow, and it is heard less and less. */
    static void step(HomeDestination destination, int number) {
        double time = DOWN[destination.ordinal()].length > number ? DOWN[destination.ordinal()][number] : 0;
        boolean snow = destination == HomeDestination.DOOR && time > OUT_IN_THE_SNOW;
        int kind = snow ? WOOD_STEPS + number % PAWS : number % WOOD_STEPS;
        if (snow) fadeOut();            // the tune stays in the igloo
        double loud = snow ? 1 - (time - OUT_IN_THE_SNOW) / 2 : 1;
        NEW_STEPS.add(new int[]{kind * STEP_LENGTH, 0, (int) (loud * 100)});
        start();
    }

    private static synchronized void start() {
        if (player != null || GraphicsEnvironment.isHeadless()) return;
        player = new Thread(RoomSound::run, "igloo-sound");
        player.setDaemon(true);
        player.setPriority(Thread.MAX_PRIORITY);
        player.start();
    }

    private static void run() {
        boolean failed = false;
        try {
            load();
            SourceDataLine line = AudioSystem.getSourceDataLine(FORMAT);
            try (line) {
                line.open(FORMAT, WAITING * FRAME);
                line.start();
                Queue<int[]> walking = new ConcurrentLinkedQueue<>();
                double silent = 0;
                while (silent < SILENT_SECONDS) {
                    byte[] part = mix(walking);
                    line.write(part, 0, part.length);
                    silent = wanted == 0 && loudness == 0 && walking.isEmpty() ? silent + PART / FORMAT.getSampleRate() : 0;
                }
            }
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | IllegalArgumentException e) {
            failed = true;
            NEW_STEPS.clear();          // this computer has no sound now; the next page tries again
        } finally {
            player = null;
        }
        if (!failed && (wanted > 0 || !NEW_STEPS.isEmpty())) start();        // somebody asked for sound just before the end
    }

    private static void load() throws IOException, UnsupportedAudioFileException {
        if (tune == null) tune = read("music.wav");
        if (steps == null) steps = read("steps.wav");
    }

    private static short[] read(String name) throws IOException, UnsupportedAudioFileException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(RoomClip.open(name)))) {
            if (!in.getFormat().matches(FORMAT)) throw new UnsupportedAudioFileException(name);
            byte[] bytes = in.readAllBytes();
            short[] sound = new short[bytes.length / 2];
            for (int i = 0; i < sound.length; i++) {
                sound[i] = (short) (bytes[2 * i] & 0xFF | bytes[2 * i + 1] << 8);
            }
            return sound;
        }
    }

    /** The next 20 milliseconds: the tune, which starts again after its end, and the steps that are heard now. */
    private static byte[] mix(Queue<int[]> walking) {
        for (int[] step = NEW_STEPS.poll(); step != null; step = NEW_STEPS.poll()) walking.add(step);
        boolean muted = GameSound.isMuted();
        double goal = muted ? 0 : wanted, change = 1 / (FADE_SECONDS * FORMAT.getSampleRate());
        byte[] part = new byte[PART * FRAME];
        int from = (int) (played % (tune.length / 2)) * 2;
        for (int i = 0; i < PART; i++) {
            loudness = loudness < goal ? Math.min(goal, loudness + change) : Math.max(goal, loudness - change);
            for (int side = 0; side < 2; side++) {
                double sum = tune[(from + 2 * i + side) % tune.length] * loudness;
                for (int[] step : walking) {
                    int place = 2 * (step[0] + step[1] + i) + side;
                    if (!muted && step[1] + i < STEP_LENGTH) sum += steps[place] * step[2] / 100.0;
                }
                int value = (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sum));
                part[(2 * i + side) * 2] = (byte) value;
                part[(2 * i + side) * 2 + 1] = (byte) (value >> 8);
            }
        }
        for (int[] step : walking) step[1] += PART;
        walking.removeIf(step -> step[1] >= STEP_LENGTH);
        played += PART;
        return part;
    }
}
