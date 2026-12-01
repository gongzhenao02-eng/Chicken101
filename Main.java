import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class Main {
    static final String TITLE = "走进昆杜的一天 · DKU Campus Explorer";
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            CampusTheme.install();
            new Desktop().open();
        });
    }

    private static final class Desktop {
        private final JFrame frame = new JFrame(TITLE);
        private GamePanel game;

        void open() {
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame.setMinimumSize(new Dimension(940, 660));
            sizeForDisplay();
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent event) {
                    if (finishGame()) frame.dispose();
                }
            });
            frame.addWindowFocusListener(new WindowAdapter() {
                @Override public void windowLostFocus(WindowEvent event) {
                    if (game != null) game.clearInput();
                }
            });
            login();
            frame.setVisible(true);
        }

        private void login() {
            if (!finishGame()) return;
            var page = new LoginPanel(role -> play(role, true, null));
            frame.setContentPane(page);
            frame.revalidate();
            frame.repaint();
            SwingUtilities.invokeLater(page::focusForm);
        }

        private void play(DeveloperAccess.Role role, boolean announce, GamePanel.IndoorVisit visit) {
            game = new GamePanel(role, announce);
            game.setFullscreenAction(this::toggleFullscreen);
            game.setSessionActions(() -> {
                var location = game.indoorVisit();
                if (finishGame()) play(role, false, location);
            }, this::login);
            frame.setContentPane(game);
            game.restoreIndoorVisit(visit);
            frame.revalidate();
            frame.repaint();
            game.requestFocusInWindow();
            game.start();
        }

        private boolean finishGame() {
            if (game == null) return true;
            if (!game.saveGame() && !CampusDialogs.confirm(game, "DKU Online",
                    "最新进度保存失败。仍要退出当前档案吗？", "仍然退出", BotanicalArt.Plant.GARDEN)) return false;
            game.stop();
            game = null;
            return true;
        }

        private void sizeForDisplay() {
            Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setSize(Math.min(1500, bounds.width), Math.min(950, bounds.height));
            frame.setLocationRelativeTo(null);
        }

        private void toggleFullscreen() {
            if (game != null) game.clearInput();
            boolean entering = !frame.isUndecorated();
            frame.dispose();
            frame.setUndecorated(entering);
            if (entering) frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
            else {
                frame.setExtendedState(JFrame.NORMAL);
                sizeForDisplay();
            }
            frame.setVisible(true);
            if (game != null) game.requestFocusInWindow();
        }
    }
}
