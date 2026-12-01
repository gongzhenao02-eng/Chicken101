import java.awt.Rectangle;
import java.nio.file.Files;
import java.util.Properties;
import javax.swing.SwingUtilities;

/** Regression checks for the footpoint, the outlined ring and map transforms. */
public class CampusCalibrationTest {
    public static void main(String[] args) throws Exception {
        var home = Files.createTempDirectory("dku-old-footpoint-");
        System.setProperty("user.home", home.toString());
        var save = home.resolve(".dku-explorer/save.properties");
        Files.createDirectories(save.getParent());
        var before = new Properties();
        before.setProperty("mapVersion", "dku-perimeter-and-rooms-v35");
        var bench = ModelCoordinateMapper.point(-21.15,-22.22);
        before.setProperty("x", Double.toString(bench.x));
        before.setProperty("y", Double.toString(bench.y));
        before.setProperty("night", "true");
        before.setProperty("zoom", "1.4");
        try (var stream = Files.newOutputStream(save)) { before.store(stream, null); }
        SwingUtilities.invokeAndWait(() -> {
            var game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
            try {
                var world = new CampusWorld();
                var old = new CampusTargets.Point(bench.x,bench.y);
                check(world.blocked(old.x(), old.y(), Player.RADIUS), "Academic quad bench has a physical base");
                var repaired = game.companionPoint();
                check(old.distance(repaired) < 5 && !world.blocked(repaired.x(), repaired.y(), Player.RADIUS),
                        "Load the old occupied position on adjacent walkable paving");
                check(game.companionNight(), "Keep saved night mode");
                var mesh = ModelCoordinateMapper.point(254,186.45);
                var gate = ModelCoordinateMapper.point(263,186.45);
                check(world.blocked(mesh.x,mesh.y,Player.RADIUS) && !world.blocked(gate.x,gate.y,Player.RADIUS),
                        "Surveyed tennis fence has a solid footline and accessible opening");
                check(!world.blocked(OrbitPortal.X, OrbitPortal.Y, Player.RADIUS), "Orbital threshold is reachable");
                var targets = new CampusTargets(world, CampusContent.load());
                var orbit = targets.get(CampusTargets.SPACE);
                check(orbit.point().x() == OrbitPortal.X && orbit.point().y() == OrbitPortal.Y,
                        "Space search and navigation share the physical threshold");
                check(targets.locations(CampusTargets.resource("transport")).contains(orbit),
                        "Visitor directions include the game portal");
                for (int[] size : new int[][]{{940, 610}, {1280, 720}, {1850, 880}}) {
                    for (double zoom : new double[]{.65, 1, 1.6}) {
                        var camera = CampusProjection.campus(Player.SPAWN_X, Player.SPAWN_Y, zoom,
                                size[0], size[1], 0, 235);
                        var pixel = camera.pixel(OrbitPortal.X, OrbitPortal.Y);
                        check(camera.world(pixel.x, pixel.y).distance(OrbitPortal.X, OrbitPortal.Y) < 1e-8,
                                "World-camera round trip");
                        Rectangle map = new Rectangle(35, 83, size[0] - 70, size[1] - 150);
                        var projection = CampusProjection.map(map.x, map.y, map.width, map.height);
                        var pin = projection.pixel(orbit.point().x(), orbit.point().y());
                        check(projection.world(Math.rint(pin.x), Math.rint(pin.y)).distance(orbit.point().x(),
                                orbit.point().y()) <= .71 / projection.scale(), "Map picking respects margins and pixel rounding");
                    }
                }
                check(game.saveGame(), "Save repaired copy");
            } finally { game.stop(); }
            var again = new GamePanel(DeveloperAccess.Role.VISITOR, false);
            try {
                var point = again.companionPoint();
                check(Math.hypot(point.x()-bench.x,point.y()-bench.y) < 5 && again.companionNight(),
                        "Reload the repaired copy");
            } finally { again.stop(); }
        });
        System.out.println("PASS: local old-save recovery, entrance and court bases, Space directory, map round trips");
    }
    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}
