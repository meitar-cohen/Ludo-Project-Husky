package View;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.border.EmptyBorder;

/** Shared rounded action button with keyboard focus and rollover feedback. */
final class ModernButton extends JButton {
    private static final long serialVersionUID = 1L;
    enum Style { PRIMARY, SECONDARY, DANGER }
    private final Style style;

    ModernButton(String text, Style style) {
        super(text);
        this.style = style;
        setFont(new Font("Segoe UI", Font.BOLD, 13));
        setForeground(style == Style.PRIMARY ? Color.WHITE : style == Style.DANGER
                ? new Color(170, 43, 67) : new Color(18, 27, 61));
        setBorder(new EmptyBorder(11, 18, 11, 18));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        boolean active = isEnabled();
        boolean pressed = active && getModel().isArmed() && getModel().isPressed();
        boolean hover = active && getModel().isRollover();
        Color fill;
        if (!active) fill = new Color(232, 235, 243);
        else if (style == Style.PRIMARY) fill = new Color(63, 92, 228);
        else if (style == Style.DANGER) fill = new Color(255, 235, 239);
        else fill = new Color(239, 243, 253);
        if (pressed) fill = fill.darker();
        else if (hover && style != Style.PRIMARY) fill = style == Style.DANGER
                ? new Color(252, 215, 223) : new Color(222, 230, 251);
        g.setColor(fill);
        if (active && style == Style.PRIMARY && !pressed) {
            g.setPaint(new GradientPaint(0, 0, hover ? new Color(50, 74, 207) : fill,
                    Math.max(1, getWidth()), 0, hover ? new Color(94, 52, 189) : new Color(107, 72, 210)));
        }
        g.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 16, 16);
        if (isFocusOwner()) {
            g.setColor(new Color(54, 80, 193));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
        }
        g.dispose();
        super.paintComponent(graphics);
    }
}
