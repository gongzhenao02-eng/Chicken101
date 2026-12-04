import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.lang.reflect.Field;
import java.nio.file.Files;
import javax.swing.SwingUtilities;

/** Mouse wheel and trackpad input is coalesced before one bounded zoom animation. */
public final class WheelZoomTest {
    private static GamePanel game;

    public static void main(String[] args) throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("dku-wheel-zoom").toString());
        SwingUtilities.invokeAndWait(() -> {
            game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
            game.setSize(1200, 760);
        });

        try {
            wheel(-.07);
            Thread.sleep(160);
            check(targetZoom() == 1.0, "tiny trackpad noise changed the zoom");

            wheel(-.4);
            wheel(-.4);
            wheel(-.4);
            check(targetZoom() == 1.0, "trackpad events were committed before the gesture ended");
            Thread.sleep(160);
            check(close(targetZoom(), 1.08), "three trackpad events did not become one zoom step");

            wheel(9);
            check(close(targetZoom(), Math.pow(1.08, -3)), "a large wheel event exceeded its four-step limit");

            SwingUtilities.invokeAndWait(game::start);
            Thread.sleep(750);
            check(zoom() == targetZoom(), "the zoom animation did not settle on its target");
            System.out.println("PASS: wheel debounce, trackpad coalescing, bounded steps and zoom settling");
        } finally {
            SwingUtilities.invokeAndWait(game::stop);
        }
    }

    private static void wheel(double rotation) throws Exception {
        SwingUtilities.invokeAndWait(() -> game.dispatchEvent(new MouseWheelEvent(game,
                MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                600, 360, 600, 360, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, (int) rotation, rotation)));
    }

    private static double targetZoom() throws Exception { return number("targetZoom"); }

    private static double zoom() throws Exception { return number("zoom"); }

    private static double number(String name) throws Exception {
        Field field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        double[] value = new double[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                value[0] = field.getDouble(game);
            } catch (IllegalAccessException error) {
                throw new AssertionError(error);
            }
        });
        return value[0];
    }

    private static boolean close(double first, double second) {
        return Math.abs(first - second) < 1e-9;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
