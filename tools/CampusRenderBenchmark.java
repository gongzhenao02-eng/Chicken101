import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import javax.swing.SwingUtilities;

/** Fixed Swing paint workload for comparing two packaged HD builds. */
public final class CampusRenderBenchmark {
    private static final int WIDTH = 1200;
    private static final int HEIGHT = 760;
    private static GamePanel game;
    private static Player player;

    private static Field field(String name) throws ReflectiveOperationException {
        Field field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void measure(String name, int frames, double x, double y, boolean zoom,
                                BufferedImage image, int scale) throws Exception {
        var times = new long[frames];
        var cameraZoom = field("zoom");
        var targetZoom = field("targetZoom");
        for (int i = 0; i < frames; i++) {
            int step = i;
            SwingUtilities.invokeAndWait(() -> {
                player.x = x + step * .22;
                player.y = y;
                try {
                    double magnification = zoom ? 1 + .8 * Math.abs(1 - 2 * (step % 30) / 29.) : 1.3;
                    cameraZoom.setDouble(game, magnification);
                    targetZoom.setDouble(game, zoom ? 1.3 : magnification);
                } catch (IllegalAccessException ex) {
                    throw new IllegalStateException(ex);
                }

                var graphics = image.createGraphics();
                try {
                    graphics.scale(scale, scale);
                    long start = System.nanoTime();
                    game.paint(graphics);
                    times[step] = System.nanoTime() - start;
                } finally {
                    graphics.dispose();
                }
            });
            Thread.sleep(5);
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT, "%s median=%.2f p95=%.2f p99=%.2f >50ms=%d%n", name,
                times[frames / 2] / 1e6, percentile(times, .95), percentile(times, .99),
                Arrays.stream(times).filter(time -> time > 50_000_000).count());
        try {
            var metrics = GamePanel.class.getDeclaredMethod("tileMetrics");
            System.out.println("tiles " + metrics.invoke(game));
        } catch (NoSuchMethodException baseline) {
            System.out.println("tiles synchronous baseline");
        }
    }

    private static double percentile(long[] sorted, double percentile) {
        return sorted[(int) Math.ceil(percentile * sorted.length) - 1] / 1e6;
    }

    public static void main(String[] args) throws Exception {
        int scale = args.length == 0 ? 1 : Integer.parseInt(args[0]);
        if (scale != 1 && scale != 2) throw new IllegalArgumentException("Use 1 or 2 for simulated display scale");
        var image = new BufferedImage(WIDTH * scale, HEIGHT * scale, BufferedImage.TYPE_INT_RGB);
        System.setProperty("user.home", Files.createTempDirectory("dku-benchmark-").toString());
        SwingUtilities.invokeAndWait(() -> {
            long start = System.nanoTime();
            game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
            game.setSize(WIDTH, HEIGHT);
            game.doLayout();
            System.out.printf(Locale.ROOT, "startup=%.2f%n", (System.nanoTime() - start) / 1e6);
        });
        player = (Player) field("player").get(game);
        var world = (CampusWorld) field("world").get(game);
        var door = world.doors.stream()
                .filter(d -> d.building().name.equals("Sports Complex") && d.side() == CampusDoors.Side.SOUTH)
                .findFirst().orElseThrow();
        double x = door.x() - 29, y = door.y() + 13;
        try {
            measure("spawn warmup", 24, Player.SPAWN_X, Player.SPAWN_Y, false, image, scale);
            measure("sports cold", 50, x, y, false, image, scale);
            measure("sports warm", 50, x, y, false, image, scale);
            measure("zoom", 60, x, y, true, image, scale);
            var neutral = field("neutralLight");
            SwingUtilities.invokeAndWait(() -> {
                try {
                    neutral.setBoolean(game, true);
                } catch (IllegalAccessException ex) {
                    throw new IllegalStateException(ex);
                }
            });
            measure("day warmup", 24, x, y, false, image, scale);
            measure("day warm", 50, x, y, false, image, scale);
        } finally {
            SwingUtilities.invokeAndWait(game::stop);
        }
    }
}
