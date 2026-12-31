package View;

import java.awt.Rectangle;
import java.awt.Window;
import javax.swing.JDialog;
import javax.swing.RootPaneContainer;

/**
 * Page shown after the player details, over the same Ludo board.
 * The player chooses between the classic 2D board and the 3D prototype (2.5D action view).
 */
public class ViewVersionDialog extends JDialog {

    private boolean threeD;
    private boolean confirmed;
    private final GlassButton card2D;
    private final GlassButton card3D;

    private ViewVersionDialog(Window owner) {
        super(owner, "Ludo - Choose Version", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        MainMenuScreen.applyAppIcon(this);
        LudoBoardPanel page = new LudoBoardPanel("STEP 03  /  GAME VERSION", "Which Ludo do you want?",
                "The rules are identical. Only the look of the board changes.");
        card2D = new GlassButton("2D LUDO", "CLASSIC TOP-DOWN BOARD", 26, RoomClip.picture("version_2d.png"));
        card3D = new GlassButton("3D LUDO", "WHOLE GAME ON A 2.5D BOARD", 26, RoomClip.picture("version_3d.png"));
        card2D.addActionListener(e -> select(false));
        card3D.addActionListener(e -> select(true));
        card2D.getAccessibleContext().setAccessibleName("2D Ludo");
        card3D.getAccessibleContext().setAccessibleName("3D Ludo prototype");
        page.addControl(card2D, new Rectangle(300, 190, 330, 350));
        page.addControl(card3D, new Rectangle(650, 190, 330, 350));

        GlassButton cancel = new GlassButton("Back", 17);
        cancel.addActionListener(e -> dispose());
        page.addControl(cancel, new Rectangle(390, 636, 240, 54));
        GlassButton ok = new GlassButton("Start Game", 17);
        ok.setChosen(true);
        ok.addActionListener(e -> {
            confirmed = true;
            dispose();
        });
        page.addControl(ok, new Rectangle(650, 636, 240, 54));
        setContentPane(page);
        getRootPane().setDefaultButton(ok);
        RoomMoviePanel.cover(this, ((RootPaneContainer) owner).getContentPane());
        select(false);
    }

    private void select(boolean threeD) {
        this.threeD = threeD;
        card2D.setChosen(!threeD);
        card3D.setChosen(threeD);
    }

    /**
     * Shows the page.
     *
     * @return {@code Boolean.TRUE} for 3D, {@code Boolean.FALSE} for 2D, {@code null} if the
     *         player went back
     */
    public static Boolean choose(Window owner) {
        ViewVersionDialog dialog = new ViewVersionDialog(owner);
        dialog.setVisible(true);
        return dialog.confirmed ? Boolean.valueOf(dialog.threeD) : null;
    }
}
