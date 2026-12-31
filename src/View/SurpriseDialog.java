package View;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;

/** Modal animation shown after the controller has resolved a surprise exactly once. */
class SurpriseDialog extends JDialog {
    private final SurpriseRevealPanel reveal;

    SurpriseDialog(Window owner) {
        this(owner, new SurpriseVisual(Enums.SurpriseEventType.BACK_3_SQUARES,
                "A LITTLE DETOUR!", "Move your piece three squares back",
                new Color(220, 55, 55), "", 0, 3, true));
    }

    /** Remains available to the existing presentation and performance preview checks. */
    SurpriseDialog(Window owner, String titleText, String effect, String explanation) {
        this(owner, SurpriseVisual.legacy(titleText, effect, explanation));
    }

    SurpriseDialog(Window owner, SurpriseVisual visual) {
        super(owner, "Ludo - Surprise", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        reveal = new SurpriseRevealPanel(visual, this::dispose);
        setContentPane(reveal);
        getRootPane().setDefaultButton(reveal.continueButton());
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "closeReveal");
        getRootPane().getActionMap().put("closeReveal", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { dispose(); }
        });
        pack();
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(getWidth(), Math.max(1, usable.width - 24)),
                Math.min(getHeight(), Math.max(1, usable.height - 24)));
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    @Override public void setVisible(boolean visible) {
        if (!visible) {
            if (reveal != null) reveal.stop();
            super.setVisible(false);
            return;
        }
        // Modal Swing dialogs run a nested EDT event loop, allowing the timer to tick.
        reveal.play();
        try {
            super.setVisible(true);
        } finally {
            reveal.stop();
        }
    }

    @Override public void dispose() {
        if (reveal != null) reveal.stop();
        super.dispose();
    }
}
