package View;

import javax.swing.*;
import java.awt.*;

/** The academy is opened by the TV sign; normal in-game Quick Rules remains separate. */
public final class AcademyDialog extends JDialog {
    AcademyDialog(MainMenuScreen owner) {
        super(owner,"Ludo - Husky Academy",ModalityType.APPLICATION_MODAL);
        MainMenuScreen.applyAppIcon(this);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent event) {
                closeAcademy();
            }
        });
        setContentPane(new AcademyPanel(this::openRulebook,this::closeAcademy));
        // Keep our own title bar. An undecorated modal overlay leaves the
        // disabled owner's X visible, as if it belonged to this dialog.
        setResizable(false);
        setBounds(owner.getBounds());
        getRootPane().registerKeyboardAction(e->closeAcademy(),KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void closeAcademy() {
        // Hide first so the modal secondary loop returns to the home screen.
        setVisible(false);
        dispose();
    }

    private void openRulebook() {
        QuickRulesDialog.forRulebook(this).setVisible(true);
    }
}
