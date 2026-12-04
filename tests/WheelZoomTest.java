import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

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
            trackpadGesture(1.0, "tiny trackpad noise changed the zoom", -.07);
            trackpadGesture(1.14, "three trackpad events did not become one zoom step", -.4, -.4, -.4);

            SwingUtilities.invokeAndWait(() -> wheel(9));
            check(close(targetZoom(), Math.pow(1.14, -3)), "a large wheel event exceeded its four-step limit");

            double expectedZoom = targetZoom();
            SwingUtilities.invokeAndWait(game::start);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (zoom() != expectedZoom) {
                check(System.nanoTime() < deadline, "the zoom animation did not settle on its target");
                Thread.sleep(20);
            }
            System.out.println("PASS: wheel debounce, trackpad coalescing, bounded steps and zoom settling");
        } finally {
            SwingUtilities.invokeAndWait(game::stop);
        }
    }

    private static void trackpadGesture(double expectedZoom, String failure, double... rotations) throws Exception {
        Timer debounce = (Timer) field("wheelCommitTimer").get(game);
        CountDownLatch fired = new CountDownLatch(1);
        ActionListener observeTimer = event -> fired.countDown();
        double previousZoom = targetZoom();
        try {
            SwingUtilities.invokeAndWait(() -> {
                debounce.addActionListener(observeTimer);
                // Deliver one gesture together even when the CI runner stalls between test instructions.
                for (double rotation : rotations) wheel(rotation);
                check(close(readZoom(field("targetZoom")), previousZoom),
                        "trackpad events were committed before the gesture ended");
            });
            check(fired.await(10, TimeUnit.SECONDS), "the trackpad debounce timer did not fire");
            check(close(targetZoom(), expectedZoom), failure);
        } finally {
            SwingUtilities.invokeAndWait(() -> debounce.removeActionListener(observeTimer));
        }
    }

    private static void wheel(double rotation) {
        game.dispatchEvent(new MouseWheelEvent(game,
                MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                600, 360, 600, 360, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, (int) rotation, rotation));
    }

    private static double targetZoom() throws Exception { return number("targetZoom"); }

    private static double zoom() throws Exception { return number("zoom"); }

    private static double number(String name) throws Exception {
        double[] value = new double[1];
        Field field = field(name);
        SwingUtilities.invokeAndWait(() -> value[0] = readZoom(field));
        return value[0];
    }

    private static Field field(String name) {
        try {
            Field field = GamePanel.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static double readZoom(Field field) {
        try {
            return field.getDouble(game);
        } catch (IllegalAccessException error) {
            throw new AssertionError(error);
        }
    }

    private static boolean close(double first, double second) {
        return Math.abs(first - second) < 1e-9;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
