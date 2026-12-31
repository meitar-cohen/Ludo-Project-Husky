package View;

import javax.swing.*;
import java.awt.*;

/** Reusable content of the animated surprise dialog, with no game-state mutations. */
public final class SurpriseRevealPanel extends JPanel {
    private static final Color BACKGROUND = new Color(13, 23, 45);
    private static final Color SECONDARY = new Color(180, 198, 228);
    private final SurpriseAnimationPanel animation;
    private final JButton continueButton;

    public SurpriseRevealPanel(SurpriseVisual visual, Runnable continueGame) {
        super(new BorderLayout(0, 12));
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        setPreferredSize(new Dimension(800, 510));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel category = label("SURPRISE SQUARE", 13, Font.BOLD, visual.accent());
        category.setName("surpriseCategory");
        JLabel title = label(visual.title(), 25, Font.BOLD, new Color(244, 249, 255));
        title.setName("surpriseTitle");
        header.add(category);
        header.add(Box.createVerticalStrut(4));
        header.add(title);
        add(header, BorderLayout.NORTH);
        animation = new SurpriseAnimationPanel(visual);
        add(animation, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(14, 5));
        footer.setOpaque(false);
        JLabel result = label(visual.resultLabel(), 17, Font.BOLD, visual.accent());
        result.setName("surpriseResult");
        footer.add(result, BorderLayout.NORTH);
        JTextArea description = new JTextArea(visual.description());
        description.setName("surpriseDescription");
        description.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        description.setForeground(SECONDARY);
        description.setEditable(false);
        description.setFocusable(false);
        description.setOpaque(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setRows(2);
        footer.add(description, BorderLayout.CENTER);

        continueButton = new JButton("CONTINUE GAME") {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                SurpriseSceneArt.quality(g);
                Color start = getModel().isPressed() ? new Color(71, 87, 172)
                        : getModel().isRollover() ? new Color(104, 139, 244) : new Color(69, 101, 224);
                g.setPaint(new GradientPaint(0, 0, start, getWidth(), getHeight(),
                        new Color(113, 65, 198)));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                if (isFocusOwner()) {
                    g.setColor(new Color(217, 234, 255));
                    g.setStroke(new BasicStroke(2));
                    g.drawRoundRect(2, 2, getWidth()-5, getHeight()-5, 14, 14);
                }
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        continueButton.setName("surpriseContinue");
        continueButton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        continueButton.setForeground(Color.WHITE);
        continueButton.setPreferredSize(new Dimension(176, 44));
        continueButton.setBorderPainted(false);
        continueButton.setContentAreaFilled(false);
        continueButton.setOpaque(false);
        continueButton.setFocusPainted(false);
        continueButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        continueButton.setToolTipText("Continue immediately or wait for the reveal");
        continueButton.addActionListener(e -> {
            stop();
            continueGame.run();
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        actions.add(continueButton);
        footer.add(actions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private static JLabel label(String value, int size, int weight, Color color) {
        JLabel label = new JLabel(value);
        label.setFont(new Font("Segoe UI", weight, size));
        label.setForeground(color);
        return label;
    }

    JButton continueButton() { return continueButton; }
    public void play() { animation.play(); }
    public void stop() { animation.stop(); }
    public boolean isAnimating() { return animation.isAnimating(); }
}
