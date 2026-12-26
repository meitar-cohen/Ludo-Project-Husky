package View;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.RootPaneContainer;

/**
 * Page shown after the player chose "3D LUDO": the worlds (see {@link WorldTheme}), over the same Ludo board.
 * Clicking a world closes the page and the game starts in that world.
 */
public class ThemeChoiceDialog extends JDialog {

    private static final int IN_ROW = 3, WIDTH_OF_ONE = 340, HEIGHT_OF_ONE = 226;
    private static final int PREVIEW_W = 300, PREVIEW_H = 132, PREVIEW_SHARP = 2;

    private WorldTheme chosen;

    private ThemeChoiceDialog(Window owner) {
        super(owner, "Ludo - Choose Your World", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        MainMenuScreen.applyAppIcon(this);
        LudoBoardPanel page = new LudoBoardPanel("STEP 04  /  CHOOSE YOUR WORLD", "Which 3D Ludo do you want to play?",
                "Pick a world and the game starts. The rules are the same in every world.");
        List<WorldTheme> themes = Themes.all();
        for (int i = 0; i < themes.size(); i++) {
            WorldTheme theme = themes.get(i);
            GlassButton world = new GlassButton(theme.title(), null, 17, preview(theme));
            world.setToolTipText(theme.tagline());
            world.getAccessibleContext().setAccessibleName(theme.title());
            world.addActionListener(e -> {
                chosen = theme;
                dispose();
            });
            int row = i / IN_ROW, inThisRow = Math.min(IN_ROW, themes.size() - row * IN_ROW);
            int left = (RoomMoviePanel.ROOM_WIDTH - inThisRow * WIDTH_OF_ONE + 20) / 2;
            page.addControl(world, new Rectangle(left + i % IN_ROW * WIDTH_OF_ONE, 160 + row * HEIGHT_OF_ONE,
                    WIDTH_OF_ONE - 20, HEIGHT_OF_ONE - 20));
        }
        GlassButton back = new GlassButton("Back", 17);
        back.addActionListener(e -> dispose());
        page.addControl(back, new Rectangle(520, 636, 240, 54));
        setContentPane(page);
        RoomMoviePanel.cover(this, ((RootPaneContainer) owner).getContentPane());
    }

    private static BufferedImage preview(WorldTheme theme) {
        BufferedImage picture = new BufferedImage(PREVIEW_W * PREVIEW_SHARP, PREVIEW_H * PREVIEW_SHARP,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        GameScreen.quality(g);
        g.scale(PREVIEW_SHARP, PREVIEW_SHARP);
        theme.paintPreview(g, PREVIEW_W, PREVIEW_H);
        g.dispose();
        return picture;
    }

    /**
     * Shows the page.
     *
     * @return the chosen world, or {@code null} if the player pressed "Back"
     */
    static WorldTheme choose(Window owner) {
        ThemeChoiceDialog dialog = new ThemeChoiceDialog(owner);
        dialog.setVisible(true);
        return dialog.chosen;
    }
}
