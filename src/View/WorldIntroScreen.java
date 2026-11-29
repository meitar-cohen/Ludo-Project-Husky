package View;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Transition screen between the choice of a 3D world and the game board: the LUDO logo flies in
 * over the picture of the world, a line of the world appears under it, and the screen fades into
 * the game by itself (a click or a key skips it).
 *
 * <p>The game screen is built while this screen is shown ({@link #whenGameReady}), so the time the
 * 3D board needs to load is hidden behind the animation.
 */
final class WorldIntroScreen extends JPanel {

    /** Seconds the screen is shown (the game opens later only if it is not ready by then). */
    static final double SECONDS = 3.0;

    private final WorldTheme theme;
    private final long startNanos = System.nanoTime();
    private final Timer timer;
    private Runnable showGame;
    private boolean skipped, done;

    WorldIntroScreen(WorldTheme theme) {
        this.theme = theme;
        setPreferredSize(new Dimension(1150, 800));
        setFocusable(true);
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { skip(); }
        });
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { skip(); }
        });
        timer = new Timer(16, e -> {
            repaint();
            openGameIfReady();
        });
        timer.start();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        requestFocusInWindow();
    }

    /** Called when the game screen is built: it replaces this screen when the animation is over. */
    void whenGameReady(Runnable show) {
        this.showGame = show;
        openGameIfReady();
    }

    private void skip() {
        skipped = true;
        openGameIfReady();
    }

    private void openGameIfReady() {
        if (done || showGame == null || !(skipped || seconds() >= SECONDS)) {
            return;
        }
        done = true;
        timer.stop();
        showGame.run();
    }

    private double seconds() {
        return (System.nanoTime() - startNanos) / 1e9;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        paintFrame(g, theme, getWidth(), getHeight(), Math.min(seconds(), SECONDS));
        g.dispose();
    }

    // ------------------------------------------------------------------ one frame

    private static double clamp(double x) {
        return Math.max(0, Math.min(1, x));
    }

    private static double smooth(double x) {
        x = clamp(x);
        return x * x * (3 - 2 * x);
    }

    /** Flies in and settles with a small overshoot. */
    private static double easeOutBack(double x) {
        x = clamp(x);
        double c1 = 1.9, c3 = c1 + 1;
        return 1 + c3 * Math.pow(x - 1, 3) + c1 * Math.pow(x - 1, 2);
    }

    private static Color alpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * clamp(a)));
    }

    /**
     * Draws the screen at time {@code t} (seconds from the start). Only this method knows how it looks,
     * so the test can draw any moment without a window.
     */
    static void paintFrame(Graphics2D g, WorldTheme theme, int w, int h, double t) {
        GameScreen.quality(g);
        Color accent = theme.accent();

        // the picture of the world, slowly coming closer
        Graphics2D bg = (Graphics2D) g.create();
        double zoom = 1.0 + 0.08 * (t / SECONDS);
        bg.translate(w / 2.0, h / 2.0);
        bg.scale(zoom, zoom);
        bg.translate(-w / 2.0, -h / 2.0);
        theme.paintPreview(bg, w, h);
        bg.dispose();

        // dark edges and a soft band behind the logo, so the letters are easy to read
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), (float) (Math.max(w, h) * 0.75),
                new float[]{0.35f, 1f}, new Color[]{new Color(0, 0, 0, 20), new Color(0, 0, 0, 190)}));
        g.fillRect(0, 0, w, h);
        int band = (int) (255 * 0.55 * smooth(t / 0.6));
        g.setPaint(new LinearGradientPaint(0, (float) (h * 0.22), 0, (float) (h * 0.82),
                new float[]{0f, 0.25f, 0.75f, 1f},
                new Color[]{new Color(6, 10, 30, 0), new Color(6, 10, 30, band), new Color(6, 10, 30, band), new Color(6, 10, 30, 0)}));
        g.fillRect(0, (int) (h * 0.22), w, (int) (h * 0.60));

        sparkles(g, w, h, t, accent);
        logo(g, theme, w, h, t, accent);
        tagline(g, theme, w, h, t, accent);

        // hint, and the fade into the game
        if (t > 0.8 && t < SECONDS - 0.4) {
            g.setFont(new Font("Segoe UI", Font.PLAIN, Math.max(11, h / 55)));
            g.setColor(alpha(Color.WHITE, 0.55 * smooth((t - 0.8) / 0.4)));
            String hint = "Click to skip";
            g.drawString(hint, (w - g.getFontMetrics().stringWidth(hint)) / 2, h - h / 22);
        }
        double fade = smooth((t - (SECONDS - 0.4)) / 0.4);
        if (fade > 0) {
            g.setComposite(AlphaComposite.SrcOver);
            g.setColor(alpha(new Color(8, 12, 30), fade));
            g.fillRect(0, 0, w, h);
        }
    }

    private static void sparkles(Graphics2D g, int w, int h, double t, Color accent) {
        for (int i = 0; i < 18; i++) {
            double fx = frac(Math.sin(i * 12.9898) * 43758.5453), fy = frac(Math.sin(i * 78.233) * 12345.6789);
            double twinkle = 0.5 + 0.5 * Math.sin(t * 3.2 + i * 1.7);
            double drift = Math.sin(t * 0.6 + i) * h * 0.01;
            double size = h * (0.008 + 0.012 * frac(i * 0.37)) * (0.6 + 0.6 * twinkle);
            KickPainter.drawSparkle(g, fx * w, fy * h + drift, size, alpha(accent, 0.4 + 0.6 * twinkle));
        }
    }

    private static double frac(double x) {
        return x - Math.floor(x);
    }

    /** The die and the four letters, one after the other, flying in from the left. */
    private static void logo(Graphics2D g, WorldTheme theme, int w, int h, double t, Color accent) {
        int fs = (int) Math.min(w * 0.16, h * 0.24);
        Font font = new Font("Arial Black", Font.BOLD, fs);
        String word = "LUDO";
        GlyphVector[] glyphs = new GlyphVector[word.length()];
        double[] advance = new double[word.length()];
        double textWidth = 0;
        for (int i = 0; i < glyphs.length; i++) {
            glyphs[i] = font.createGlyphVector(g.getFontRenderContext(), String.valueOf(word.charAt(i)));
            advance[i] = glyphs[i].getGlyphMetrics(0).getAdvance() + fs * 0.03;
            textWidth += advance[i];
        }
        double die = fs * 0.86, gap = fs * 0.28;
        double left = (w - (die + gap + textWidth)) / 2;
        double baseline = h * 0.48 + fs * 0.34;
        double float_ = Math.sin(t * 2.3) * h * 0.006 * smooth((t - 1.0) / 0.5);

        // the die
        double ud = clamp((t - 0.05) / 0.8);
        double pd = easeOutBack(ud);
        double dx = left + die / 2 - (1 - pd) * (w * 0.7);
        double dy = baseline - die * 0.5 - Math.sin(Math.PI * ud) * h * 0.07 + float_;
        drawDie(g, dx, dy, die, (1 - pd) * -2.4 + Math.sin(t * 1.4) * 0.05, accent, ud);

        // the letters
        double x = left + die + gap;
        for (int i = 0; i < glyphs.length; i++) {
            double u = clamp((t - 0.2 - 0.11 * i) / 0.8);
            double p = easeOutBack(u);
            double cx = x + advance[i] / 2;
            double startX = -fs * 2.5;
            double px = startX + (cx - startX) * p;
            double py = baseline - Math.sin(Math.PI * u) * h * 0.08 + float_ + Math.sin(t * 2.3 + i * 0.6) * h * 0.003;
            Shape outline = glyphs[i].getOutline();
            Graphics2D lg = (Graphics2D) g.create();
            lg.translate(px, py);
            lg.rotate((1 - p) * (-0.9 - 0.25 * i), 0, -fs * 0.35);
            double scale = 1 + 0.25 * (1 - clamp(u * 1.4));
            lg.scale(scale, scale);
            lg.translate(-glyphs[i].getGlyphMetrics(0).getAdvance() / 2, 0);
            lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp(u * 4)));
            // glow, dark outline, then the letter
            for (int k = 3; k >= 1; k--) {
                lg.setStroke(new BasicStroke((float) (fs * 0.035 * k), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                lg.setColor(alpha(accent, 0.10 * (4 - k)));
                lg.draw(outline);
            }
            lg.setStroke(new BasicStroke((float) (fs * 0.05), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            lg.setColor(new Color(12, 18, 48, 235));
            lg.draw(outline);
            lg.setPaint(new GradientPaint(0, (float) (-fs * 0.75), Color.WHITE, 0, 0, mixWhite(accent, 0.55)));
            lg.fill(outline);
            lg.dispose();
            x += advance[i];
        }
    }

    private static Color mixWhite(Color c, double amount) {
        return new Color((int) (c.getRed() + (255 - c.getRed()) * amount), (int) (c.getGreen() + (255 - c.getGreen()) * amount),
                (int) (c.getBlue() + (255 - c.getBlue()) * amount));
    }

    /** A die showing five, tilted while it flies. */
    private static void drawDie(Graphics2D g, double cx, double cy, double size, double angle, Color accent, double appear) {
        Graphics2D dg = (Graphics2D) g.create();
        dg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp(appear * 4)));
        dg.translate(cx, cy);
        dg.rotate(angle);
        double r = size * 0.22;
        // shadow, body, rim
        dg.setColor(new Color(0, 0, 0, 70));
        dg.fill(new RoundRectangle2D.Double(-size / 2 + size * 0.05, -size / 2 + size * 0.07, size, size, r * 2, r * 2));
        dg.setPaint(new GradientPaint(0, (float) (-size / 2), Color.WHITE, 0, (float) (size / 2), new Color(214, 222, 240)));
        dg.fill(new RoundRectangle2D.Double(-size / 2, -size / 2, size, size, r * 2, r * 2));
        dg.setColor(new Color(12, 18, 48, 235));
        dg.setStroke(new BasicStroke((float) (size * 0.05)));
        dg.draw(new RoundRectangle2D.Double(-size / 2, -size / 2, size, size, r * 2, r * 2));
        // five pips
        dg.setColor(accent.darker());
        double pip = size * 0.095, o = size * 0.24;
        double[][] spots = {{-o, -o}, {o, -o}, {0, 0}, {-o, o}, {o, o}};
        for (double[] s : spots) {
            dg.fill(new Ellipse2D.Double(s[0] - pip, s[1] - pip, pip * 2, pip * 2));
        }
        dg.dispose();
    }

    /** The line of the world, rising and fading in under the logo. */
    private static void tagline(Graphics2D g, WorldTheme theme, int w, int h, double t, Color accent) {
        double a = smooth((t - 1.1) / 0.6);
        if (a <= 0) {
            return;
        }
        int fs = Math.max(16, (int) (h * 0.052));
        g.setFont(new Font("Segoe UI", Font.BOLD | Font.ITALIC, fs));
        FontMetrics fm = g.getFontMetrics();
        String line = theme.introLine();
        double textW = fm.stringWidth(line);
        double x = (w - textW) / 2;
        double y = h * 0.48 + fs * 4.2 + (1 - a) * fs * 0.6;
        g.setColor(new Color(0, 0, 0, (int) (150 * a)));
        g.drawString(line, (float) (x + 2), (float) (y + 2));
        g.setColor(alpha(Color.WHITE, a));
        g.drawString(line, (float) x, (float) y);
        // a line in the colour of the world, growing from the middle
        double barW = textW * a;
        g.setColor(alpha(accent, a));
        g.fill(new RoundRectangle2D.Double((w - barW) / 2, y + fs * 0.6, barW, Math.max(3, fs * 0.09), 6, 6));
    }
}
