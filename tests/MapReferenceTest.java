import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import javax.swing.SwingUtilities;

/** Keeps the new plaza and map annotation usable with a save made before the redesign. */
public class MapReferenceTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path home = Files.createTempDirectory("dku-map-reference-");
        System.setProperty("user.home", home.toString());

        CampusWorld sample = new CampusWorld();
        var tower = named(sample, "Duke Kunshan Square");
        var court = named(sample, CampusMapDetails.BASKETBALL_NAME);
        var tennis = named(sample, "Tennis Courts");
        check(tower.x > CampusMapDetails.SQUARE_WEST && tower.x < CampusMapDetails.SQUARE_EAST
                && tower.y > 960, "Tower must be at the south end of the civic square");
        check(!sample.blocked(Player.SPAWN_X, Player.SPAWN_Y, Player.RADIUS), "Spawn must be walkable");
        check(!sample.blocked(court.x, court.y, Player.RADIUS)
                && sample.nearestPlace(court.x, court.y, 20) == court, "The court must have walkable, interactive ground");
        check(!sample.blocked(808, 320, Player.RADIUS) && !sample.blocked(1455, 194, Player.RADIUS),
                "The west bend and north campus loop must remain traversable");

        Path save = home.resolve(".dku-explorer/save.properties");
        Files.createDirectories(save.getParent());
        var prior = new Properties();
        prior.setProperty("mapVersion", "dku-tennis-courts-marker-v33");
        char[] discovered = "0".repeat(sample.places.size() - 1).toCharArray();
        discovered[sample.places.indexOf(tower)] = '1';
        discovered[sample.places.indexOf(tennis)] = '1';
        prior.setProperty("places", new String(discovered));
        prior.setProperty("x", "1141");
        prior.setProperty("y", "1009");
        try (var out = Files.newOutputStream(save)) { prior.store(out, null); }

        SwingUtilities.invokeAndWait(() -> {
            try {
                GamePanel game = new GamePanel();
                game.setSize(1500, 950);
                ((AnnouncementPanel) field(game, "announcementPanel")).getActionMap()
                        .get("close").actionPerformed(null);
                CampusWorld world = (CampusWorld) field(game, "world");
                Player player = (Player) field(game, "player");
                check(named(world, tower.name).discovered && named(world, tennis.name).discovered,
                        "The v33 save must keep its old discoveries");
                check(!named(world, court.name).discovered, "An appended marker must start undiscovered");
                check(player.x == 1141 && player.y == 1009, "A safe saved position must be retained");
                press(game, KeyEvent.VK_G);
                check(!(boolean) field(game, "mapRouteStudy"), "G must do nothing in the walking view");
                press(game, KeyEvent.VK_TAB);
                check((boolean) field(game, "mapOpen"), "Tab must open the full map");
                press(game, KeyEvent.VK_G);
                check((boolean) field(game, "mapRouteStudy"), "G must enable the provisional layer on the full map");
                var canvas = new BufferedImage(1500, 950, BufferedImage.TYPE_INT_RGB);
                var graphics = canvas.createGraphics();
                game.printAll(graphics);
                graphics.dispose();
                press(game, KeyEvent.VK_G);
                check(!(boolean) field(game, "mapRouteStudy"), "G must also disable the layer");
                game.stop();
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        System.out.println("PASS: relocated plaza, accessible court and ring road, v33 saves, and map route overlay");
    }

    private static CampusWorld.Place named(CampusWorld world, String name) {
        return world.places.stream().filter(p -> p.name.equals(name)).findFirst().orElseThrow();
    }

    private static Object field(GamePanel game, String name) throws ReflectiveOperationException {
        var field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(game);
    }

    private static void press(GamePanel game, int key) throws ReflectiveOperationException {
        game.getActionMap().get(key + "_pressed").actionPerformed(null);
        var handle = GamePanel.class.getDeclaredMethod("handleActions");
        handle.setAccessible(true);
        handle.invoke(game);
        game.getActionMap().get(key + "_released").actionPerformed(null);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
