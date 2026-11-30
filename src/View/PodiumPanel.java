package View;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import View.Mesh3D.Poly;
import View.WorldTheme.Backdrop;

/**
 * End-of-game screen of the 3D version: the winners stand on a podium (1st in the middle, 2nd on
 * the left, 3rd on the right) with a trophy above them. The podium always has three places, even
 * with two players. The 4th player lies sadly on the floor next to the podium, under a rain cloud.
 *
 * <p>It is built with the same small 3D engine as the board ({@link Camera3D}, {@link Mesh3D}) and
 * with the world the game was played in ({@link WorldTheme}): the same sky, light and pieces.
 * The 2D version of the game keeps using {@link EndGameScreen}. The view only gets Strings (the
 * final ranking), it knows nothing about the model.
 */
final class PodiumPanel extends JPanel {

    private static final double[] BLOCK_X = {0, -2.45, 2.45};          // 1st, 2nd, 3rd
    private static final double[] BLOCK_H = {2.6, 1.8, 1.15};
    private static final double HALF_W = 1.1, HALF_D = 0.95;
    private static final double PAWN_H = 1.6;
    private static final double LOSER_X = 4.7, LOSER_Z = -1.7;
    private static final Color[] MEDAL = {
        new Color(244, 196, 48), new Color(196, 202, 214), new Color(205, 127, 50)};
    private static final String[] PLACE = {"1ST", "2ND", "3RD", "4TH"};
    private static final Color[] CONFETTI = {
        new Color(255, 93, 93), new Color(255, 200, 60), new Color(90, 200, 120),
        new Color(90, 160, 255), new Color(190, 120, 255), Color.WHITE};
    private static final double LX = -0.45, LY = 0.80, LZ = -0.40;       // direction to the sun

    private final String[] names;
    private final String[] colors;
    private final String difficulty;
    private final String duration;
    private final WorldTheme theme;
    private final Camera3D cam = new Camera3D();
    private final AssetCache cache = new AssetCache();
    private final Timer timer;
    private final double[] a = new double[3], b = new double[3], tmp = new double[3];
    private double time;
    private long lastNanos;
    private double skyShift;

    /**
     * @param names the players by final place (index 0 = winner)
     * @param colors the colour names of the players, in the same order
     * @param theme the 3D world the game was played in
     */
    PodiumPanel(String[] names, String[] colors, String difficulty, String duration,
                String historyNote, WorldTheme theme) {
        this.names = names == null ? new String[0] : names.clone();
        this.colors = colors == null ? new String[0] : colors.clone();
        this.difficulty = difficulty == null ? "Easy" : difficulty;
        this.duration = duration == null ? "00:00:00" : duration;
        this.theme = theme;
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(1150, 800));
        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        south.setBorder(BorderFactory.createEmptyBorder(0, 0, 22, 0));
        JLabel note = new JLabel(historyNote == null || historyNote.isEmpty() ? " " : historyNote);
        note.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        note.setForeground(Color.WHITE);
        note.setAlignmentX(CENTER_ALIGNMENT);
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        EndGameScreen.RoundedButton history = new EndGameScreen.RoundedButton("View Game History", EndGameScreen.BLUE);
        EndGameScreen.RoundedButton menu = new EndGameScreen.RoundedButton("Back to Main Menu", new Color(104, 115, 144));
        history.setPreferredSize(new Dimension(200, 42));
        menu.setPreferredSize(new Dimension(200, 42));
        buttons.add(history);
        buttons.add(menu);
        south.add(note);
        south.add(javax.swing.Box.createVerticalStrut(8));
        south.add(buttons);
        add(south, BorderLayout.SOUTH);
        history.addActionListener(e -> {
            Window window = SwingUtilities.getWindowAncestor(this);
            new GameHistoryScreen().setVisible(true);
            if (window != null) window.dispose();
        });
        menu.addActionListener(e -> {
            Window window = SwingUtilities.getWindowAncestor(this);
            new MainMenuScreen().setVisible(true);
            if (window != null) window.dispose();
        });
        timer = new Timer(33, e -> {
            long now = System.nanoTime();
            time += (now - lastNanos) / 1e9;
            lastNanos = now;
            repaint();
        });
    }

    @Override
    public void addNotify() {
        super.addNotify();
        lastNanos = System.nanoTime();
        timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        paintScene(g, getWidth(), getHeight(), time);
        g.dispose();
    }

    // ------------------------------------------------------------------ the scene

    /** Paints the whole scene at the given time (seconds); also used for the screenshots and the tests. */
    void paintScene(Graphics2D g, int w, int h, double t) {
        if (w < 10 || h < 10) {
            return;
        }
        GameScreen.quality(g);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        setupCamera(w, h, t);
        theme.paintBackdrop(new Backdrop(g, w, h, skyShift, cam.heading, cam.focal, cam.centerX, t, cache, 0));
        drawIsland(g, h);
        drawShadows(g);
        drawSpotlights(g, t);
        drawBlocks(g);
        drawPlaceLabels(g);
        drawWinners(g, t);
        drawLoser(g, t);
        drawConfetti(g, t);
        drawHud(g, w, h);
    }

    private void setupCamera(int w, int h, double t) {
        double swing = 0.30 * Math.sin(t * 0.35);
        double distance = 13.5;
        cam.focal = Math.min(0.85 * w, 1.15 * h);
        cam.pitch = Math.toRadians(9);
        cam.centerX = w / 2.0;
        cam.centerY = h * 0.52;
        cam.heading = -swing;
        cam.posX = Math.sin(swing) * distance;
        cam.posZ = -Math.cos(swing) * distance;
        cam.posY = 3.6;
        cam.update();
        skyShift = (cam.centerY - cam.focal * Math.tan(cam.pitch)) - h * AssetCache.HORIZON;
    }

    private void drawIsland(Graphics2D g, int h) {
        WorldTheme.IslandStyle style = theme.island();
        double horizon = h * AssetCache.HORIZON + skyShift;
        double[] xs = new double[36], ys = new double[36], zs = new double[36];
        for (int i = 0; i < 36; i++) {
            double angle = 2 * Math.PI * i / 36;
            xs[i] = 16 * Math.cos(angle);
            zs[i] = 16 * Math.sin(angle);
        }
        g.setPaint(new GradientPaint(0, (float) horizon, style.topFar, 0, h, style.topNear));
        fillWorld(g, xs, ys, zs);
        // the stage under the podium
        for (int i = 0; i < 36; i++) {
            double angle = 2 * Math.PI * i / 36;
            xs[i] = 8.5 * Math.cos(angle);
            zs[i] = 8.5 * Math.sin(angle) + 0.4;
            ys[i] = 0.01;
        }
        g.setColor(Mesh3D.mix(style.tileLight, style.tileDark, 0.5));
        fillWorld(g, xs, ys, zs);
        g.setColor(style.trim);
        g.setStroke(new BasicStroke(2.2f));
        drawWorldOutline(g, xs, ys, zs);
    }

    private void fillWorld(Graphics2D g, double[] xs, double[] ys, double[] zs) {
        Path2D path = projected(xs, ys, zs);
        if (path != null) {
            g.fill(path);
        }
    }

    private void drawWorldOutline(Graphics2D g, double[] xs, double[] ys, double[] zs) {
        Path2D path = projected(xs, ys, zs);
        if (path != null) {
            g.draw(path);
        }
    }

    /** The outline of a flat polygon seen by the camera, or null if nothing is in view. */
    private Path2D projected(double[] xs, double[] ys, double[] zs) {
        int count = cam.projectPolygon(xs, ys, zs, xs.length);
        if (count < 3) {
            return null;
        }
        Path2D path = new Path2D.Double();
        path.moveTo(cam.sx[0], cam.sy[0]);
        for (int i = 1; i < count; i++) {
            path.lineTo(cam.sx[i], cam.sy[i]);
        }
        path.closePath();
        return path;
    }

    private void drawShadows(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 60));
        for (int i = 0; i < 3; i++) {
            double x0 = BLOCK_X[i] - HALF_W, x1 = BLOCK_X[i] + HALF_W;
            double dx = BLOCK_H[i] * 0.45, dz = BLOCK_H[i] * 0.40;
            fillWorld(g, new double[]{x0, x1, x1 + dx, x0 + dx}, new double[]{0.02, 0.02, 0.02, 0.02},
                    new double[]{HALF_D, HALF_D, HALF_D + dz, HALF_D + dz});
        }
    }

    private void drawSpotlights(Graphics2D g, double t) {
        for (int i = 0; i < 3; i++) {
            if (!hasPlayer(i)) {
                continue;
            }
            double top = BLOCK_H[i], sway = 0.25 * Math.sin(t * 1.3 + i);
            double[] xs = {BLOCK_X[i] - 0.2 + sway, BLOCK_X[i] + 0.2 + sway, BLOCK_X[i] + HALF_W * 0.9, BLOCK_X[i] - HALF_W * 0.9};
            double[] ys = {10, 10, top, top};
            double[] zs = {0, 0, 0, 0};
            int count = cam.projectPolygon(xs, ys, zs, 4);
            if (count < 3) {
                continue;
            }
            Path2D path = new Path2D.Double();
            path.moveTo(cam.sx[0], cam.sy[0]);
            for (int k = 1; k < count; k++) {
                path.lineTo(cam.sx[k], cam.sy[k]);
            }
            path.closePath();
            g.setPaint(new GradientPaint(0, (float) cam.sy[0], new Color(255, 255, 255, 10),
                    0, (float) cam.sy[count - 1], new Color(255, 250, 220, 70)));
            g.fill(path);
        }
    }

    private void drawBlocks(Graphics2D g) {
        List<Poly> polys = new ArrayList<>();
        Integer[] order = {0, 1, 2};
        java.util.Arrays.sort(order, (p, q) -> Double.compare(Math.abs(BLOCK_X[q] - cam.posX), Math.abs(BLOCK_X[p] - cam.posX)));
        for (int i : order) {
            Mesh3D mesh = new Mesh3D();
            Color color = hasPlayer(i) ? MEDAL[i] : Mesh3D.mix(MEDAL[i], new Color(90, 90, 100), 0.65);
            mesh.addBox(BLOCK_X[i] - HALF_W, BLOCK_X[i] + HALF_W, -HALF_D, HALF_D, 0, BLOCK_H[i], color, false, 0);
            mesh.addBox(BLOCK_X[i] - HALF_W - 0.06, BLOCK_X[i] + HALF_W + 0.06, -HALF_D - 0.06, HALF_D + 0.06,
                    BLOCK_H[i], BLOCK_H[i] + 0.12, Mesh3D.mix(color, Color.WHITE, 0.35), false, 0);
            polys.addAll(mesh.polys());
        }
        for (Poly p : polys) {
            drawPoly(g, p);
        }
    }

    private void drawPoly(Graphics2D g, Poly p) {
        double vx = cam.posX - p.cx, vy = cam.posY - p.cy, vz = cam.posZ - p.cz;
        if (p.nx * vx + p.ny * vy + p.nz * vz <= 0) {
            return;
        }
        int count = cam.projectPolygon(p.x, p.y, p.z, p.x.length);
        if (count < 3) {
            return;
        }
        double light = theme.ambientLight() + theme.directLight() * Math.max(0, p.nx * LX + p.ny * LY + p.nz * LZ);
        Path2D path = new Path2D.Double();
        path.moveTo(cam.sx[0], cam.sy[0]);
        for (int i = 1; i < count; i++) {
            path.lineTo(cam.sx[i], cam.sy[i]);
        }
        path.closePath();
        g.setColor(shade(p.color, light));
        g.fill(path);
        g.setColor(shade(p.color, light * 0.72));
        g.setStroke(new BasicStroke(1f));
        g.draw(path);
    }

    private void drawPlaceLabels(Graphics2D g) {
        for (int i = 0; i < 3; i++) {
            // the number sits in the upper part of the front face, the name in the lower part
            double numberY = BLOCK_H[i] * 0.42, nameY = BLOCK_H[i] * 0.12;
            if (!cam.project(BLOCK_X[i], numberY, -HALF_D, a) || !cam.project(BLOCK_X[i] + 1, numberY, -HALF_D, b)
                    || !cam.project(BLOCK_X[i], nameY, -HALF_D, tmp)) {
                continue;
            }
            double unit = Math.abs(b[0] - a[0]);
            Color ink = shade(MEDAL[i], 0.38);
            g.setFont(new Font("Segoe UI", Font.BOLD, (int) Math.max(14, Math.min(unit * 0.95, unit * BLOCK_H[i] * 0.42))));
            centered(g, String.valueOf(i + 1), a[0], a[1], ink);
            String name = hasPlayer(i) ? names[i] : "-";
            g.setFont(new Font("Segoe UI", Font.BOLD, (int) Math.max(10, Math.min(22, unit * 0.27))));
            centered(g, fit(g, name, unit * 2.0), tmp[0], tmp[1], ink);
        }
    }

    private void drawWinners(Graphics2D g, double t) {
        // farthest first, so that nothing is hidden by a nearer winner
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            if (hasPlayer(i)) {
                order.add(i);
            }
        }
        Collections.sort(order, (p, q) -> Double.compare(Math.abs(BLOCK_X[q] - cam.posX), Math.abs(BLOCK_X[p] - cam.posX)));
        for (int i : order) {
            double hop = i == 0 ? Math.abs(Math.sin(t * 3.2)) * 0.18 : Math.abs(Math.sin(t * 2.4 + i)) * 0.07;
            double top = BLOCK_H[i] + 0.12;
            if (i == 0) {
                glow(g, BLOCK_X[i], top + PAWN_H * 0.55, 1.7, new Color(255, 230, 120, 95));
            }
            double unit = drawPawn(g, BLOCK_X[i], top + hop, 0, i, 0);
            if (unit > 0) {
                drawTrophy(g, BLOCK_X[i], top + PAWN_H + 0.55 + 0.1 * Math.sin(t * 2 + i), unit * (i == 0 ? 0.62 : 0.5), i, t);
            }
        }
    }

    private void drawLoser(Graphics2D g, double t) {
        if (names.length < 4) {
            return;
        }
        // the piece lies on its side, away from the podium
        double unit = drawPawn(g, LOSER_X, 0.34, LOSER_Z, 3, Math.toRadians(84));
        if (unit <= 0 || !cam.project(LOSER_X, 0.0, LOSER_Z, a) || !cam.project(LOSER_X + 1, 0.0, LOSER_Z, b)) {
            return;
        }
        double s = Math.abs(b[0] - a[0]);
        drawRain(g, a[0] + s * 0.8, a[1] - s * 1.75, s, t);
        g.setFont(new Font("Segoe UI", Font.BOLD, (int) Math.max(11, Math.min(20, s * 0.3))));
        centered(g, PLACE[3] + "  " + fit(g, names[3], s * 3), a[0] + s * 0.9, a[1] + s * 0.62, new Color(255, 255, 255, 235));
    }

    private void drawRain(Graphics2D g, double cx, double cy, double s, double t) {
        g.setColor(new Color(70, 80, 100, 235));
        g.fill(new Ellipse2D.Double(cx - s * 0.75, cy - s * 0.22, s * 1.5, s * 0.5));
        g.fill(new Ellipse2D.Double(cx - s * 0.55, cy - s * 0.46, s * 0.8, s * 0.6));
        g.fill(new Ellipse2D.Double(cx - s * 0.05, cy - s * 0.38, s * 0.7, s * 0.55));
        g.setColor(new Color(120, 175, 245, 200));
        g.setStroke(new BasicStroke((float) Math.max(1.4, s * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 7; i++) {
            double fall = (t * 1.6 + i * 0.37) % 1.0;
            double x = cx - s * 0.55 + i * s * 0.18;
            double y = cy + s * 0.18 + fall * s * 1.55;
            g.draw(new java.awt.geom.Line2D.Double(x, y, x - s * 0.03, y + s * 0.2));
        }
    }

    /**
     * Draws the piece of the given place standing at a world point.
     *
     * @return pixels per world unit at the piece, or 0 when it is out of view
     */
    private double drawPawn(Graphics2D g, double x, double y, double z, int place, double tilt) {
        if (!cam.project(x, y, z, a) || !cam.project(x, y + PAWN_H, z, b)) {
            return 0;
        }
        double ground = a[1], px = a[0], ph = ground - b[1];
        if (ph < 4) {
            return 0;
        }
        String color = place < colors.length ? colors[place] : "Blue";
        BufferedImage sprite = cache.pawn(theme, BoardPanel.colorOf(color), cornerOf(color));
        double scale = ph / AssetCache.PAWN_BODY;
        double dw = AssetCache.PAWN_W * scale, dh = AssetCache.PAWN_H * scale;
        AffineTransform keep = g.getTransform();
        if (tilt != 0) {
            g.rotate(tilt, px, ground);
        }
        g.drawImage(sprite, (int) Math.round(px - dw / 2), (int) Math.round(ground - AssetCache.PAWN_GROUND * scale),
                (int) Math.round(dw), (int) Math.round(dh), null);
        g.setTransform(keep);
        return ph / PAWN_H;
    }

    private void glow(Graphics2D g, double x, double y, double radius, Color color) {
        if (!cam.project(x, y, 0, a) || !cam.project(x + radius, y, 0, b)) {
            return;
        }
        double r = Math.abs(b[0] - a[0]);
        g.setPaint(new java.awt.RadialGradientPaint((float) a[0], (float) a[1], (float) r, new float[]{0f, 1f},
                new Color[]{color, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(a[0] - r, a[1] - r, 2 * r, 2 * r));
    }

    /** A cup in the colour of the medal, floating above the winner. */
    private void drawTrophy(Graphics2D g, double x, double y, double size, int place, double t) {
        if (!cam.project(x, y, 0, a)) {
            return;
        }
        double cx = a[0], base = a[1], u = size;
        Color gold = MEDAL[place], dark = shade(gold, 0.62), light = Mesh3D.mix(gold, Color.WHITE, 0.55);
        Path2D cup = new Path2D.Double();
        cup.moveTo(cx - 0.50 * u, base - 1.55 * u);
        cup.lineTo(cx + 0.50 * u, base - 1.55 * u);
        cup.curveTo(cx + 0.50 * u, base - 0.80 * u, cx + 0.22 * u, base - 0.70 * u, cx + 0.12 * u, base - 0.55 * u);
        cup.lineTo(cx - 0.12 * u, base - 0.55 * u);
        cup.curveTo(cx - 0.22 * u, base - 0.70 * u, cx - 0.50 * u, base - 0.80 * u, cx - 0.50 * u, base - 1.55 * u);
        cup.closePath();
        g.setStroke(new BasicStroke((float) Math.max(1.5, u * 0.09), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(dark);
        g.draw(new java.awt.geom.Arc2D.Double(cx - 0.86 * u, base - 1.42 * u, 0.62 * u, 0.6 * u, 90, 180, java.awt.geom.Arc2D.OPEN));
        g.draw(new java.awt.geom.Arc2D.Double(cx + 0.24 * u, base - 1.42 * u, 0.62 * u, 0.6 * u, 90, -180, java.awt.geom.Arc2D.OPEN));
        g.fill(new RoundRectangle2D.Double(cx - 0.09 * u, base - 0.56 * u, 0.18 * u, 0.36 * u, u * 0.05, u * 0.05));
        g.setPaint(new GradientPaint((float) (cx - 0.5 * u), 0, light, (float) (cx + 0.5 * u), 0, gold));
        g.fill(cup);
        g.setColor(dark);
        g.fill(new RoundRectangle2D.Double(cx - 0.34 * u, base - 0.22 * u, 0.68 * u, 0.2 * u, u * 0.08, u * 0.08));
        g.setColor(new Color(255, 255, 255, 150));
        g.fill(new RoundRectangle2D.Double(cx - 0.34 * u, base - 1.45 * u, 0.12 * u, 0.62 * u, u * 0.06, u * 0.06));
        if (place == 0) {
            for (int i = 0; i < 4; i++) {
                double angle = t * 1.5 + i * Math.PI / 2;
                double r = u * (1.0 + 0.1 * Math.sin(t * 3 + i));
                sparkle(g, cx + Math.cos(angle) * r, base - 0.9 * u + Math.sin(angle) * r * 0.8, u * 0.16);
            }
        }
    }

    private void sparkle(Graphics2D g, double x, double y, double r) {
        g.setColor(new Color(255, 250, 210, 235));
        Path2D star = new Path2D.Double();
        star.moveTo(x, y - r);
        star.quadTo(x, y, x + r, y);
        star.quadTo(x, y, x, y + r);
        star.quadTo(x, y, x - r, y);
        star.quadTo(x, y, x, y - r);
        g.fill(star);
    }

    private void drawConfetti(Graphics2D g, double t) {
        AffineTransform keep = g.getTransform();
        for (int i = 0; i < 110; i++) {
            double x = -9 + 18 * random(i, 1), z = -6 + 12 * random(i, 2);
            double speed = 1.1 + 1.6 * random(i, 3);
            double y = 10.5 - ((t * speed + 11 * random(i, 4)) % 11);
            if (!cam.project(x + Math.sin(t * 1.4 + i) * 0.3, y, z, a)) {
                continue;
            }
            double size = Math.max(2.5, cam.focal * (0.10 + 0.07 * random(i, 5)) / Math.max(1, a[2]));
            g.setColor(CONFETTI[i % CONFETTI.length]);
            g.translate(a[0], a[1]);
            g.rotate(t * 3 + i);
            g.scale(1, Math.cos(t * 4 + i));
            g.fill(new java.awt.geom.Rectangle2D.Double(-size / 2, -size / 4, size, size / 2));
            g.setTransform(keep);
        }
    }

    private void drawHud(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, new Color(8, 12, 40, 150), 0, h * 0.2f, new Color(8, 12, 40, 0)));
        g.fillRect(0, 0, w, (int) (h * 0.2));
        g.setFont(new Font("Segoe UI", Font.BOLD, Math.max(24, h / 16)));
        left(g, "GAME OVER", 28, Math.max(24, h / 16) + 14, Color.WHITE);
        if (names.length > 0) {
            g.setFont(new Font("Segoe UI", Font.BOLD, Math.max(15, h / 34)));
            left(g, names[0] + " wins the game!", 30, Math.max(24, h / 16) + 14 + Math.max(15, h / 34) + 8, MEDAL[0]);
        }
        String stats = "DIFFICULTY  " + difficulty.toUpperCase() + "     GAME TIME  " + duration;
        g.setFont(new Font("Segoe UI", Font.BOLD, 13));
        FontMetrics fm = g.getFontMetrics();
        int pw = fm.stringWidth(stats) + 34, px = w - pw - 24;
        g.setColor(new Color(20, 25, 68, 190));
        g.fill(new RoundRectangle2D.Double(px, 22, pw, 34, 18, 18));
        g.setColor(Color.WHITE);
        g.drawString(stats, px + 17, 44);
    }

    // ------------------------------------------------------------------ small helpers

    private boolean hasPlayer(int place) {
        return place < names.length && names[place] != null;
    }

    private static int cornerOf(String colorName) {
        for (int i = 0; i < BoardPanel.CORNER_COLOR_NAMES.length; i++) {
            if (BoardPanel.CORNER_COLOR_NAMES[i].equalsIgnoreCase(colorName)) {
                return i;
            }
        }
        return 0;
    }

    private static double random(int i, int salt) {
        double v = Math.sin(i * 91.3458 + salt * 47.77) * 43758.5453;
        return v - Math.floor(v);
    }

    private static Color shade(Color c, double f) {
        return new Color(clamp(c.getRed() * f), clamp(c.getGreen() * f), clamp(c.getBlue() * f));
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    private static String fit(Graphics2D g, String text, double width) {
        FontMetrics fm = g.getFontMetrics();
        if (text == null || fm.stringWidth(text) <= width) {
            return text == null ? "" : text;
        }
        String cut = text;
        while (cut.length() > 1 && fm.stringWidth(cut + "...") > width) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private static void centered(Graphics2D g, String text, double cx, double baseline, Color color) {
        FontMetrics fm = g.getFontMetrics();
        left(g, text, cx - fm.stringWidth(text) / 2.0, baseline, color);
    }

    private static void left(Graphics2D g, String text, double x, double baseline, Color color) {
        g.setColor(new Color(0, 0, 0, 90));
        g.drawString(text, (float) x + 1.5f, (float) baseline + 1.5f);
        g.setColor(color);
        g.drawString(text, (float) x, (float) baseline);
    }
}
