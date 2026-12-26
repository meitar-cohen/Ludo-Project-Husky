package View;

import Enums.HomeDestination;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * The pictures of one way in the igloo, read from a single file in {@code resources/igloo}.
 * Every picture keeps only the part that differs from the empty room, so the files stay small.
 * File format: pictures per second, number of pictures, and for each picture its x, y, size and JPEG.
 */
final class RoomClip {
    private static final String FOLDER = "igloo";
    private static final Map<String, SoftReference<BufferedImage>> PICTURES = new HashMap<>();

    private final int picturesPerSecond;
    private final int[] left;
    private final int[] top;
    private final byte[][] parts;

    private RoomClip(DataInputStream in) throws IOException {
        picturesPerSecond = in.readInt();
        int count = in.readInt();
        left = new int[count];
        top = new int[count];
        parts = new byte[count][];
        for (int i = 0; i < count; i++) {
            left[i] = in.readShort();
            top[i] = in.readShort();
            parts[i] = new byte[in.readInt()];
            in.readFully(parts[i]);
        }
    }

    /** Reads all the pictures of the way, still compressed. */
    static RoomClip load(HomeDestination destination) throws IOException {
        return load(destination.name().toLowerCase(Locale.ROOT) + ".clip");
    }

    static RoomClip load(String name) throws IOException {
        byte[] bytes;
        try (InputStream in = open(name)) {
            bytes = in.readAllBytes();
        }
        return new RoomClip(new DataInputStream(new ByteArrayInputStream(bytes)));
    }

    int length() {
        return parts.length;
    }

    int picturesPerSecond() {
        return picturesPerSecond;
    }

    /** The changed part of a picture. It is drawn over the empty room at {@link #left} and {@link #top}. */
    BufferedImage part(int index) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(parts[index]));
    }

    int left(int index) {
        return left[index];
    }

    int top(int index) {
        return top[index];
    }

    /** A single picture of the igloo, or {@code null} when the file is missing or damaged. */
    static synchronized BufferedImage picture(String name) {
        SoftReference<BufferedImage> kept = PICTURES.get(name);
        BufferedImage picture = kept == null ? null : kept.get();
        if (picture == null) {
            try (InputStream in = open(name)) {
                picture = ImageIO.read(in);
            } catch (IOException e) {
                return null;
            }
            PICTURES.put(name, new SoftReference<>(picture));
        }
        return picture;
    }

    static InputStream open(String name) throws IOException {
        InputStream in = RoomClip.class.getResourceAsStream("/resources/" + FOLDER + "/" + name);
        Path file = Paths.get("resources", FOLDER, name);
        return in != null ? in : Files.newInputStream(file);
    }
}
