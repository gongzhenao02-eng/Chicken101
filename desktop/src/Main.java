import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class Main {
    static final String TITLE = "走进昆杜的一天 · DKU Online V3.0";
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            CampusTheme.install();
            new Desktop().open();
        });
    }

    private static final class Desktop {
        private final JFrame frame = new JFrame(TITLE);
        private GamePanel game;
        private boolean savingSession;

        void open() {
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame.setMinimumSize(new Dimension(940, 660));
            sizeForDisplay();
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent event) {
                    if (frame.getContentPane() instanceof LoginPanel page && !page.closePage()) return;
                    finishGame(frame::dispose);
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
            var page = new LoginPanel(session -> play(session, true, null));
            frame.setContentPane(page);
            frame.revalidate();
            frame.repaint();
            SwingUtilities.invokeLater(page::focusForm);
        }

        private void play(PlayerSession session, boolean announce, GamePanel.IndoorVisit visit) {
            game = new GamePanel(session, announce);
            frame.getRootPane().setDefaultButton(null);
            game.setFullscreenAction(this::toggleFullscreen);
            game.setSessionActions(() -> {
                var location = game.indoorVisit();
                finishGame(() -> play(session, false, location));
            }, () -> finishGame(this::login));
            frame.setContentPane(game);
            game.restoreIndoorVisit(visit);
            frame.revalidate();
            frame.repaint();
            game.requestFocusInWindow();
            game.start();
        }

        private void finishGame(Runnable next) {
            if (savingSession) return;
            if (game == null) { next.run(); return; }
            savingSession = true;
            GamePanel ending = game;
            ending.finishSession(saved -> {
                boolean leave = saved || CampusDialogs.confirm(ending, "DKU Online",
                        "最新进度保存失败。仍要退出当前档案吗？", "仍然退出", BotanicalArt.Plant.GARDEN);
                savingSession = false;
                if (!leave) { ending.resumeSession(); return; }
                ending.stop();
                game = null;
                next.run();
            });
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
