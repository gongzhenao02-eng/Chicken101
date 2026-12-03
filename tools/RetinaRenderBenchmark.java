import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Times actual Swing window paints and reports their device transform. */
public final class RetinaRenderBenchmark {
    private static final class TimedGame extends GamePanel {
        private long elapsed;
        private double scale;
        TimedGame() { super(DeveloperAccess.Role.VISITOR, false); }

        @Override protected void paintComponent(Graphics graphics) {
            scale = ((Graphics2D) graphics).getTransform().getScaleX();
            long start = System.nanoTime();
            super.paintComponent(graphics);
            elapsed = System.nanoTime() - start;
        }
    }

    private static Field field(String name) throws ReflectiveOperationException {
        var field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object tileMetrics(TimedGame panel) throws Exception {
        try { return GamePanel.class.getDeclaredMethod("tileMetrics").invoke(panel); }
        catch (NoSuchMethodException baseline) { return "synchronous baseline"; }
    }

    private static void measure(TimedGame panel, Player player, String label, int frames,
                                double x, double y, boolean sweep) throws Exception {
        long[] times = new long[frames];
        var zoom = field("zoom");
        var target = field("targetZoom");
        for (int i = 0; i < frames; i++) {
            int step = i;
            SwingUtilities.invokeAndWait(() -> {
                player.x = x + step * .22;
                player.y = y;
                try {
                    zoom.setDouble(panel, sweep ? 1 + .8 * Math.abs(1 - 2 * (step % 30) / 29.) : 1.3);
                    target.setDouble(panel, 1.3);
                }
                catch (IllegalAccessException ex) { throw new IllegalStateException(ex); }
                panel.elapsed = 0;
                panel.paintImmediately(0, 0, panel.getWidth(), panel.getHeight());
                if (panel.elapsed == 0) throw new IllegalStateException("Window did not paint");
                times[step] = panel.elapsed;
            });
            Thread.sleep(5);
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT, "%s scale=%.2f median=%.2f p95=%.2f p99=%.2f >50ms=%d%n",
                label, panel.scale, times[frames / 2] / 1e6, times[(int) Math.ceil(.95 * frames) - 1] / 1e6,
                times[(int) Math.ceil(.99 * frames) - 1] / 1e6,
                Arrays.stream(times).filter(value -> value > 50_000_000).count());
        System.out.println("tiles " + tileMetrics(panel));
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("dku-retina-run-").toString());
        JFrame[] window = new JFrame[1];
        TimedGame[] game = new TimedGame[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                long start = System.nanoTime();
                window[0] = new JFrame("DKU rendering verification");
                game[0] = new TimedGame();
                Rectangle screen = window[0].getGraphicsConfiguration().getBounds();
                game[0].setPreferredSize(new Dimension(Math.min(1200, screen.width), Math.min(760, screen.height - 85)));
                window[0].setContentPane(game[0]);
                window[0].pack();
                window[0].setLocationRelativeTo(null);
                window[0].setVisible(true);
                System.out.printf(Locale.ROOT, "startup=%.2f window=%dx%d displayScale=%.2f%n",
                        (System.nanoTime() - start) / 1e6, game[0].getWidth(), game[0].getHeight(),
                        window[0].getGraphicsConfiguration().getDefaultTransform().getScaleX());
            });
            TimedGame panel = game[0];
            var player = (Player) field("player").get(panel);
            var world = (CampusWorld) field("world").get(panel);
            var sports = world.doors.stream()
                    .filter(door -> door.building().name.equals("Sports Complex") && door.side() == CampusDoors.Side.SOUTH)
                    .findFirst().orElseThrow();
            var library = world.doors.stream()
                    .filter(door -> door.building().name.equals("Library") && door.side() == CampusDoors.Side.SOUTH)
                    .findFirst().orElseThrow();
            measure(panel, player, "warmup", 24, Player.SPAWN_X, Player.SPAWN_Y, false);
            measure(panel, player, "sports cold", 50, sports.x() - 29, sports.y() + 13, false);
            measure(panel, player, "sports warm", 50, sports.x() - 29, sports.y() + 13, false);
            measure(panel, player, "zoom", 60, sports.x() - 29, sports.y() + 13, true);
            var light = field("neutralLight");
            SwingUtilities.invokeAndWait(() -> {
                try { light.setBoolean(panel, true); }
                catch (IllegalAccessException ex) { throw new IllegalStateException(ex); }
            });
            measure(panel, player, "day warmup", 24, sports.x() - 29, sports.y() + 13, false);
            measure(panel, player, "day warm", 50, sports.x() - 29, sports.y() + 13, false);
            measure(panel, player, "library cold", 50, library.x() - 25, library.y() + 10, false);
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (game[0] != null) game[0].stop();
                if (window[0] != null) window[0].dispose();
            });
        }
    }
}
