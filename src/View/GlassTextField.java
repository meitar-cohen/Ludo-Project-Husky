package View;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import javax.swing.BorderFactory;
import javax.swing.JTextField;

/** A place for a name, on clear glass over the Ludo board. */
final class GlassTextField extends JTextField implements FocusListener {
    private static final long serialVersionUID = 1L;
    private static final int MARGIN = 16;

    private final String hint;

    GlassTextField(String hint) {
        this.hint = hint;
        setOpaque(false);
        setFont(new Font("Segoe UI", Font.BOLD, 18));
        setForeground(Color.WHITE);
        setCaretColor(Color.WHITE);
        setSelectionColor(new Color(255, 255, 255, 90));
        setSelectedTextColor(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(0, MARGIN, 0, MARGIN));
        addFocusListener(this);
    }

    @Override public void focusGained(FocusEvent event) {
        repaint();
    }

    @Override public void focusLost(FocusEvent event) {
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        GameScreen.quality(g);
        boolean active = isFocusOwner();
        LudoBoardPanel.paintGlass(g, this, active ? .12f : .03f, active ? 1f : .5f, active ? 1.8f : 1.1f);
        if (getText().isEmpty()) {
            g.setFont(getFont().deriveFont(Font.PLAIN));
            g.setColor(new Color(255, 255, 255, 165));
            FontMetrics metrics = g.getFontMetrics();
            g.drawString(hint, MARGIN + 1, (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
        }
        g.dispose();
        super.paintComponent(graphics);
    }
}
