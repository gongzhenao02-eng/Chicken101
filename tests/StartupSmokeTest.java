import javax.imageio.ImageIO;
import javax.sound.sampled.AudioInputStream;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Exercises the shipped JAR from an unrelated directory, without touching a player's save. */
public class StartupSmokeTest {
    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("dku-startup-home-");
        System.setProperty("user.home", home.toString());
        boolean window = List.of(args).contains("--window");
        if (!window) System.setProperty("java.awt.headless", "true");

        var world = new CampusWorld();
        int photos = 0;
        for (var place : world.places) {
            if (place.imagePath == null) continue;
            try (var stream = GameAssets.open(place.imagePath)) {
                BufferedImage image = ImageIO.read(stream);
                if (image == null || image.getWidth() == 0) throw new AssertionError(place.imagePath);
            }
            // Ensure photo failures cannot be swallowed by the information panel.
            photos++;
        }
        if (photos != 17) throw new AssertionError("Expected 17 photos, found " + photos);
        var openTrack = BackgroundMusic.class.getDeclaredMethod("openTrack", boolean.class);
        openTrack.setAccessible(true);
        for (boolean night : new boolean[]{false, true}) {
            try (AudioInputStream audio = (AudioInputStream) openTrack.invoke(null, night)) {
                if (!audio.getFormat().matches(BackgroundMusic.FORMAT) || audio.read(new byte[4096]) <= 0) {
                    throw new AssertionError("Unreadable soundtrack: night=" + night);
                }
            }
        }

        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel();
            game.setSize(1500, 950);
            game.doLayout();
            BufferedImage image = new BufferedImage(1500, 950, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            game.printAll(graphics);
            graphics.dispose();
            if (!game.saveGame() || !Files.isRegularFile(home.resolve(".dku-explorer/save.properties"))) {
                throw new AssertionError("Save did not complete");
            }
            var panel = new PlaceInfoPanel(() -> { });
            panel.setSize(1500, 950);
            for (var place : world.places) {
                if (place.imagePath == null) continue;
                panel.showPlace(place);
                panel.doLayout();
                Graphics2D photoGraphics = image.createGraphics();
                panel.printAll(photoGraphics);
                photoGraphics.dispose();
            }
            game.stop();
        });

        if (window) {
            SwingUtilities.invokeAndWait(() -> Main.main(new String[0]));
            // Main queues its work on the event thread; wait behind that work.
            SwingUtilities.invokeAndWait(() -> { });
            Thread.sleep(2500);
            SwingUtilities.invokeAndWait(() -> {
                JFrame frame = null;
                for (var candidate : JFrame.getFrames()) {
                    if (candidate instanceof JFrame found && candidate.isShowing()
                            && found.getTitle().equals(Main.TITLE)) frame = found;
                }
                if (frame == null) throw new AssertionError("Main did not open a game window");
                if (!(frame.getContentPane() instanceof LoginPanel login)) throw new AssertionError("Show sign-in first");
                var visitor = findButton(login, "visit-as-visitor");
                if (visitor == null || !visitor.isShowing()) throw new AssertionError("Login offers a visitor entry");
                visitor.doClick(0);
                if (!(frame.getContentPane() instanceof GamePanel)) throw new AssertionError("Visitor can enter without credentials");
                frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
            });
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(12);
            boolean[] showing = {true};
            while (showing[0]) {
                if (System.nanoTime() >= deadline) throw new AssertionError("Window did not close after saving");
                SwingUtilities.invokeAndWait(() -> showing[0] = java.util.Arrays.stream(JFrame.getFrames())
                        .anyMatch(frame -> frame.isDisplayable() && frame.getTitle().equals(Main.TITLE)));
                Thread.sleep(25);
            }
        }
        System.out.println("PASS: 17 photos, both soundtracks, map and place rendering, save"
                + (window ? ", actual Main window startup and close" : ""));
    }

    private static javax.swing.JButton findButton(java.awt.Container parent, String name) {
        for (var component : parent.getComponents()) {
            if (component instanceof javax.swing.JButton button && name.equals(button.getName())) return button;
            if (component instanceof java.awt.Container child) {
                var nested = findButton(child, name);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}
