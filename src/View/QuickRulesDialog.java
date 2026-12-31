package View;

import Enums.SquareType;
import Enums.SurpriseEventType;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Locale;

/**
 * Unified Quick Rules & Board Legend dialog opened from {@link GameScreen} (SRS 3.2.2.3.4).
 * Presents Boost and UltraBoost separately alongside board symbols and special squares.
 */
public class QuickRulesDialog extends JDialog {

    private static final Color CANVAS = new Color(245, 247, 254);
    private static final Color BORDER_LIGHT = new Color(220, 228, 248);
    private static final Color BOOST_BG = new Color(238, 244, 255);
    private static final Color BOOST_BORDER = new Color(185, 204, 252);
    private static final Color ULTRA_BG = new Color(255, 246, 232);
    private static final Color ULTRA_BORDER = new Color(245, 205, 134);
    private static final Color ULTRA_INK = new Color(179, 98, 10);
    private static final Color GOOD_BADGE = new Color(33, 158, 112);
    private static final Color NEUTRAL_BADGE = new Color(214, 136, 26);
    private static final Color RISK_BADGE = new Color(138, 78, 204);

    private final String difficulty;
    private final boolean onTv;

    public QuickRulesDialog(Window owner, String difficulty) {
        this(owner, difficulty, false);
    }

    /** The rules on the TV of the home screen, where no game is played, so no difficulty is marked. */
    QuickRulesDialog(MainMenuScreen home) {
        this(home, "", true);
    }

    static QuickRulesDialog forRulebook(Window owner) {
        return new QuickRulesDialog(owner, "", true, true);
    }

    private QuickRulesDialog(Window owner, String difficulty, boolean onTv) {
        this(owner,difficulty,onTv,false);
    }

    private QuickRulesDialog(Window owner, String difficulty, boolean onTv, boolean fullRulebook) {
        super(owner, fullRulebook?"Ludo - Game Rulebook":"Ludo - Quick Rules", ModalityType.APPLICATION_MODAL);
        this.onTv = onTv;
        this.difficulty = onTv ? "" : difficulty == null || difficulty.isBlank() ? "Easy" : difficulty;
        setName("quickRulesDialog");
        MainMenuScreen.applyAppIcon(this);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(820, 660);
        setMinimumSize(new Dimension(720, 540));
        setResizable(true);
        getRootPane().registerKeyboardAction(
                e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);

        if(fullRulebook) {
            AcademyRulebookPanel rulebook=new AcademyRulebookPanel(this::dispose);
            setContentPane(rulebook);
            getRootPane().setDefaultButton(rulebook.doneButton());
            setSize(Math.min(1320,Math.max(720,owner==null?1120:owner.getWidth()-48)),
                    Math.min(820,Math.max(540,owner==null?720:owner.getHeight()-48)));
            setLocationRelativeTo(owner);
            return;
        }

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CANVAS);
        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildBody(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        TvFramePanel tv = onTv && owner instanceof MainMenuScreen ? new TvFramePanel(root) : null;
        if (tv != null && tv.hasPicture()) {
            setContentPane(tv);
            RoomMoviePanel.cover(this, ((MainMenuScreen) owner).getContentPane());
        } else {
            setContentPane(root);
            setLocationRelativeTo(owner);
        }
    }

    public String getDifficulty() {
        return difficulty;
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                GameScreen.quality(g2);
                g2.setPaint(new GradientPaint(0, 0, GameScreen.BACKGROUND,
                        getWidth(), getHeight(), new Color(46, 42, 112)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        header.setBorder(new EmptyBorder(15, 22, 15, 18));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel eyebrow = new JLabel("QUICK RULES & BOARD LEGEND");
        eyebrow.setFont(new Font("Segoe UI", Font.BOLD, 11));
        eyebrow.setForeground(new Color(184, 199, 250));
        JLabel mainTitle = new JLabel("Boost, UltraBoost & Special Squares");
        mainTitle.setFont(new Font("Segoe UI", Font.BOLD, 22));
        mainTitle.setForeground(Color.WHITE);
        titles.add(eyebrow);
        titles.add(Box.createVerticalStrut(2));
        titles.add(mainTitle);
        header.add(titles, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        right.setOpaque(false);
        if (!onTv) right.add(pillBadge(difficulty.toUpperCase(Locale.ROOT) + " MODE", new Color(93, 94, 186)));

        JButton close = new JButton("\u00d7");
        close.setFont(new Font("Segoe UI", Font.PLAIN, 26));
        close.setForeground(new Color(205, 214, 245));
        close.setContentAreaFilled(false);
        close.setBorderPainted(false);
        close.setFocusPainted(false);
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.addActionListener(e -> dispose());
        right.add(close);

        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JScrollPane buildBody() {
        JPanel body = new ViewportWidthPanel();
        body.setBackground(CANVAS);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(14, 20, 16, 20));

        body.add(GameScreen.leftAligned(GameScreen.sectionLabel("DICE & MOVEMENT FORMULAS")));
        body.add(Box.createVerticalStrut(7));
        body.add(buildFormulaRow());
        body.add(Box.createVerticalStrut(9));
        body.add(buildRulesStrip());

        body.add(Box.createVerticalStrut(15));
        body.add(GameScreen.leftAligned(GameScreen.sectionLabel("BOARD SYMBOLS & SPECIAL SQUARES")));
        body.add(Box.createVerticalStrut(7));
        body.add(buildSymbolsSection());

        body.add(Box.createVerticalStrut(15));
        body.add(GameScreen.leftAligned(GameScreen.sectionLabel("SURPRISE SQUARE EVENTS (!)")));
        body.add(Box.createVerticalStrut(7));
        body.add(buildSurprisesGrid());

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(CANVAS);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        ModernScrollBarUI.apply(scroll);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    private JPanel buildFormulaRow() {
        String mode = difficulty.toLowerCase(Locale.ROOT);
        JPanel row = new JPanel(new GridLayout(1, 2, 12, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        row.add(formulaCard(
                "BOOST", "Medium Mode", GameScreen.PRIMARY, BOOST_BG, BOOST_BORDER,
                "Steps = Step Die \u00d7 (Boost \u2212 1)",
                new String[]{
                        "<b>Boost Die:</b> 1-3",
                        "<b>Range:</b> 0-12 steps  \u00b7  <b>Ex:</b> 4 \u00d7 (3-1) = 8",
                        "<b>Board:</b> Outer ring (64) \u2192 Inner ring (52)"
                },
                "medium".equals(mode)));

        row.add(formulaCard(
                "ULTRABOOST", "Hard Mode & Surprise Bonus", ULTRA_INK, ULTRA_BG, ULTRA_BORDER,
                "Steps = Step Die \u00d7 (UltraBoost \u2212 1)",
                new String[]{
                        "<b>UltraBoost Die:</b> 1-6",
                        "<b>Range:</b> 0-30 steps  \u00b7  <b>Ex:</b> 5 \u00d7 (6-1) = 25",
                        "<b>Surprise bonus:</b> Ignores the 3-sixes cancellation rule"
                },
                "hard".equals(mode)));

        return row;
    }

    private JPanel formulaCard(String title, String subtitle, Color accent, Color bg, Color border,
                               String formula, String[] bullets, boolean active) {
        RoundedCard card = new RoundedCard(bg, border, 16);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel heading = new JLabel(title);
        heading.setFont(new Font("Segoe UI", Font.BOLD, 15));
        heading.setForeground(accent);
        top.add(heading, BorderLayout.WEST);
        if (active) {
            top.add(pillBadge("[ACTIVE]", accent), BorderLayout.EAST);
        }
        card.add(top);

        JLabel sub = new JLabel(subtitle);
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        sub.setForeground(GameScreen.MUTED);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(sub);
        card.add(Box.createVerticalStrut(8));

        RoundedCard formulaPill = new RoundedCard(Color.WHITE, border, 10);
        formulaPill.setLayout(new BorderLayout());
        formulaPill.setBorder(new EmptyBorder(6, 10, 6, 10));
        formulaPill.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel fLabel = new JLabel(formula);
        fLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        fLabel.setForeground(GameScreen.INK);
        formulaPill.add(fLabel, BorderLayout.CENTER);
        card.add(formulaPill);
        card.add(Box.createVerticalStrut(8));

        for (String line : bullets) {
            JLabel item = htmlLabel(line, 11, new Color(56, 68, 104));
            item.setBorder(new EmptyBorder(1, 0, 1, 0));
            card.add(item);
        }
        return card;
    }

    private JPanel buildRulesStrip() {
        String easyTag = "easy".equalsIgnoreCase(difficulty) ? " <b style='color:#4b6ef8'>[ACTIVE]</b>" : "";
        RoundedCard strip = new RoundedCard(Color.WHITE, BORDER_LIGHT, 14);
        strip.setLayout(new BoxLayout(strip, BoxLayout.Y_AXIS));
        strip.setBorder(new EmptyBorder(9, 13, 9, 13));
        strip.setAlignmentX(Component.LEFT_ALIGNMENT);
        Color bodyInk = new Color(56, 68, 104);
        strip.add(htmlLabel("<b>Easy Mode" + easyTag + ":</b> Step Die only (1-6), single inner path (52), no Boost / Question / Surprise squares.", 11, bodyInk));
        strip.add(Box.createVerticalStrut(3));
        strip.add(htmlLabel("<b>Boost = 1 \u2192 0 steps</b> on shared paths &nbsp;\u00b7&nbsp; <b>Home Path:</b> Step Die only (1-6), exact roll required to finish.", 11, bodyInk));
        strip.add(Box.createVerticalStrut(3));
        strip.add(htmlLabel("<b>Rolling 6:</b> Take a piece out (or move on board) + extra roll &nbsp;\u00b7&nbsp; Three 6s in a row cancel the 3rd roll.", 11, bodyInk));
        return strip;
    }

    private JPanel buildSymbolsSection() {
        JPanel grid = new JPanel(new GridLayout(0, 2, 10, 8));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);

        grid.add(symbolCard(SquareType.STAR, null, "Protection Square (Star)",
                "Protected: players can share it safely."));
        grid.add(symbolCard(SquareType.START, BoardPanel.BLUE, "Start Square (#)",
                "Protected: entry cell in your color on a 6."));
        grid.add(symbolCard(SquareType.ARROW, BoardPanel.GREEN, "Arrow Square",
                "Own color: protected & moves to next ring; other color: regular square."));
        grid.add(symbolCard(null, BoardPanel.GREEN, "Home Path & GOAL",
                "Protected: private path (Step Die only, exact finish)."));
        grid.add(symbolCard(SquareType.QUESTION, BoardPanel.Q_EASY, "Easy Question (?)",
                "Capture first. Right: +1 forward | Wrong: -1 back."));
        grid.add(symbolCard(SquareType.QUESTION, BoardPanel.Q_MEDIUM, "Medium Question (?)",
                "Capture first. Right: +2 forward | Wrong: -2 back."));
        grid.add(symbolCard(SquareType.QUESTION, BoardPanel.Q_HARD, "Hard Question (?)",
                "Capture first. Right: +3 forward | Wrong: -3 back."));
        grid.add(symbolCard(SquareType.SURPRISE, BoardPanel.SURPRISE, "Surprise Square (!)",
                "Protected: triggers 1 of 6 random events."));

        JPanel wrapper = new JPanel();
        wrapper.setOpaque(false);
        wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrapper.add(grid);
        wrapper.add(Box.createVerticalStrut(7));
        wrapper.add(htmlLabel("<b>Double Block:</b> Two own pieces on one shared square block opponents from passing, landing, or taking out onto it.<br>"
                + "<b>Wrong Question Answer:</b> Moves back by 1/2/3 squares and stops at square 0 (never back to castle).", 11, GameScreen.MUTED));
        return wrapper;
    }

    private JPanel symbolCard(SquareType type, Color color, String title, String desc) {
        RoundedCard card = new RoundedCard(Color.WHITE, BORDER_LIGHT, 13);
        card.setLayout(new BorderLayout(10, 0));
        card.setBorder(new EmptyBorder(8, 10, 8, 10));
        card.add(new JLabel(new ImageIcon(GameScreen.legendSwatch(type, color))), BorderLayout.WEST);
        card.add(htmlLabel("<b>" + title + "</b><br><span style='color:#5e6a87'>" + desc + "</span>",
                11, GameScreen.INK), BorderLayout.CENTER);
        return card;
    }

    private JPanel buildSurprisesGrid() {
        JPanel grid = new JPanel(new GridLayout(0, 2, 10, 7));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);

        grid.add(surpriseCard(SurpriseEventType.GO_TO_FINISH, GOOD_BADGE, "Piece goes straight to GOAL."));
        grid.add(surpriseCard(SurpriseEventType.EXTRA_ULTRABOOST_TURN, GOOD_BADGE, "Extra roll with UltraBoost (1-6)."));
        grid.add(surpriseCard(SurpriseEventType.MOVE_OPPONENT_BACK, NEUTRAL_BADGE, "Roll die; opponent moves back \u2308die/2\u2309."));
        grid.add(surpriseCard(SurpriseEventType.BACK_3_SQUARES, RISK_BADGE, "Your piece moves 3 squares back."));
        grid.add(surpriseCard(SurpriseEventType.LOSE_NEXT_TURN, RISK_BADGE, "Your next turn is skipped."));
        grid.add(surpriseCard(SurpriseEventType.BACK_TO_CASTLE, RISK_BADGE, "Your piece returns to its castle."));
        return grid;
    }

    private JPanel surpriseCard(SurpriseEventType type, Color badgeColor, String detail) {
        RoundedCard card = new RoundedCard(Color.WHITE, BORDER_LIGHT, 12);
        card.setLayout(new BorderLayout(9, 0));
        card.setBorder(new EmptyBorder(7, 10, 7, 10));
        JLabel badge = pillBadge(type.getProbabilityPercent() + "%", badgeColor);
        badge.setPreferredSize(new Dimension(42, 24));
        JPanel left = new JPanel(new GridBagLayout());
        left.setOpaque(false);
        left.add(badge);
        card.add(left, BorderLayout.WEST);
        card.add(htmlLabel("<b>" + type.getHeading() + "</b><br><span style='color:#5e6a87'>" + detail + "</span>",
                11, GameScreen.INK), BorderLayout.CENTER);
        return card;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Color.WHITE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_LIGHT),
                new EmptyBorder(10, 20, 10, 20)));

        JLabel hint = new JLabel(onTv ? "Esc closes" : "Shortcut: F1 opens Quick Rules  \u00b7  Esc closes");
        hint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        hint.setForeground(GameScreen.MUTED);
        footer.add(hint, BorderLayout.WEST);

        JButton gotIt = new GameScreen.ActionButton("Got it", GameScreen.PRIMARY);
        gotIt.setName("quickRulesGotItButton");
        gotIt.setPreferredSize(new Dimension(122, 34));
        gotIt.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(gotIt);
        footer.add(gotIt, BorderLayout.EAST);
        return footer;
    }

    private static JLabel pillBadge(String text, Color bg) {
        JLabel label = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                GameScreen.quality(g2);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        label.setForeground(Color.WHITE);
        label.setFont(new Font("Segoe UI", Font.BOLD, 10));
        label.setBorder(new EmptyBorder(3, 8, 3, 8));
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    private static JLabel htmlLabel(String body, int fontSize, Color color) {
        JLabel label = new JLabel("<html>" + body + "</html>");
        label.setFont(new Font("Segoe UI", Font.PLAIN, fontSize));
        label.setForeground(color);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private static final class RoundedCard extends JPanel {
        private final Color fill;
        private final Color stroke;
        private final int radius;

        RoundedCard(Color fill, Color stroke, int radius) {
            this.fill = fill;
            this.stroke = stroke;
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            GameScreen.quality(g2);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.setColor(stroke);
            g2.setStroke(new BasicStroke(1.2f));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class ViewportWidthPanel extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(48, r.height - 24); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
