import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import javax.swing.SwingUtilities;

/** Verify the default composition and the in-game F8 switch from the packaged game. */
public final class StreetPerspectiveTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("dku-camera-test").toString());
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
            try {
                game.setSize(1200, 760);
                var renderer = GamePanel.class.getDeclaredField("streetScene");
                renderer.setAccessible(true);
                var actions = GamePanel.class.getDeclaredMethod("handleActions");
                actions.setAccessible(true);
                var first = paint(game);
                check(renderer.get(game) == null, "New game should render the oblique campus");
                for (int i = 0; i < CampusDepthMode.values().length; i++) {
                    game.getActionMap().get(KeyEvent.VK_F8 + "_pressed").actionPerformed(null);
                    actions.invoke(game);
                    game.getActionMap().get(KeyEvent.VK_F8 + "_released").actionPerformed(null);
                    var frame = paint(game);
                    if (i == 0) {
                        check(renderer.get(game) != null, "F8 should open the street camera");
                        check(differentSamples(first, frame) > 150, "Street and campus views should differ");
                        checkQuarterTurns(game);
                        checkMovementHeading(game);
                    } else if (i == CampusDepthMode.values().length - 1) {
                        check(differentSamples(first, frame) == 0, "F8 cycle should restore the campus framing");
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            } finally {
                game.stop();
            }
        });
        int faces = StreetMesh.CELLS.stream().mapToInt(cell -> cell.colors.length).sum();
        check(StreetMesh.CELLS.size() > 250 && faces > 650_000, "Offline building mesh is incomplete");
        check(Math.abs(StreetCamera.EYE / ModelCoordinateMapper.SCALE - 1.65) < .001, "Pedestrian eye height");
        System.out.println("PASS: fresh campus view, F8 round trip, distinct street view and bundled mesh");
    }

    private static void checkQuarterTurns(GamePanel game) throws ReflectiveOperationException {
        var yaw = GamePanel.class.getDeclaredMethod("streetYaw");
        yaw.setAccessible(true);
        var keys = game.getActionMap();
        var right = keys.get(KeyEvent.VK_X + "_pressed");
        var releaseRight = keys.get(KeyEvent.VK_X + "_released");
        for (int turn = 1; turn <= 4; turn++) {
            right.actionPerformed(null);
            game.advancePlayer(.016);
            double expected = (turn % 4) * Math.PI / 2;
            check(Math.abs((double) yaw.invoke(game) - expected) < .001, "Right turn should snap 90 degrees");
            right.actionPerformed(null);
            game.advancePlayer(.016);
            check(Math.abs((double) yaw.invoke(game) - expected) < .001, "Holding should not turn again");
            releaseRight.actionPerformed(null);
        }
        keys.get(KeyEvent.VK_Z + "_pressed").actionPerformed(null);
        game.advancePlayer(.016);
        keys.get(KeyEvent.VK_Z + "_released").actionPerformed(null);
        check(Math.abs((double) yaw.invoke(game) - 3 * Math.PI / 2) < .001, "Left turn should wrap past north");
    }

    private static void checkMovementHeading(GamePanel game) throws ReflectiveOperationException {
        var yaw = GamePanel.class.getDeclaredMethod("streetYaw");
        yaw.setAccessible(true);
        var field = GamePanel.class.getDeclaredField("player");
        field.setAccessible(true);
        var player = (Player) field.get(game);
        double x = player.x, y = player.y;

        var keys = game.getActionMap();
        keys.get(KeyEvent.VK_D + "_pressed").actionPerformed(null);
        for (int i = 0; i < 3; i++) game.advancePlayer(.016);
        keys.get(KeyEvent.VK_D + "_released").actionPerformed(null);
        check(Math.abs((double) yaw.invoke(game) - Math.PI / 2) < .001, "Camera should follow eastward movement");
        check(player.x > x + 4 && Math.abs(player.y - y) < .001, "Camera turns must not remap a held key");

        keys.get(KeyEvent.VK_W + "_pressed").actionPerformed(null);
        game.advancePlayer(.016);
        keys.get(KeyEvent.VK_W + "_released").actionPerformed(null);
        check(Math.abs((double) yaw.invoke(game)) < .001, "Camera should follow northward movement");
        player.x = x;
        player.y = y;
        player.face(0, -1);
    }

    private static BufferedImage paint(GamePanel game) {
        var image = new BufferedImage(game.getWidth(), game.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        game.printAll(graphics);
        graphics.dispose();
        return image;
    }

    private static int differentSamples(BufferedImage a, BufferedImage b) {
        // Sample the campus away from the help strip, map and transient mode notification.
        int count = 0;
        for (int y = 220; y < 610; y += 20) {
            for (int x = 100; x < 900; x += 20) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) count++;
            }
        }
        return count;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
