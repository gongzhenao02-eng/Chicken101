import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import javax.swing.SwingUtilities;

/** Checks the public street loop, guard placements, interior circulation and older fog layout. */
public class CampusExpansionTest {
    public static void main(String[] args) throws Exception {
        var world = new CampusWorld();
        verifyStreets(world);
        int rooms = verifyRooms(world);
        verifyLegacySave(world);
        System.out.printf("PASS: four connected street sides, three gate guards, %d reachable furnished rooms, v34 save%n", rooms);
    }

    private static void verifyStreets(CampusWorld world) {
        check(CampusWorld.WIDTH > 1829 && CampusWorld.HEIGHT > 1336, "World bounds must grow in both axes");
        for (var gate : CampusPerimeter.GATES) {
            NPC npc = world.npcs.stream().filter(n -> n.id.equals(gate.guardId())).findFirst().orElseThrow();
            check(npc.x == gate.guardX() && npc.y == gate.guardY(), "Guard placement: " + gate.name());
            check(world.facilities.stream().anyMatch(f -> f.type.equals("securityBooth")
                    && f.x == gate.boothX() && f.y == gate.boothY()), "Booth placement: " + gate.name());
            for (int i = -12; i <= 12; i++) {
                double x = gate.x() + (gate == CampusPerimeter.WEST ? i : 0);
                double y = gate.y() + (gate == CampusPerimeter.WEST ? 0 : i);
                check(!world.blocked(x, y, Player.RADIUS), "Open gate: " + gate.name());
            }
        }
        int east = CampusWorld.WIDTH;
        while (east > 0 && !world.isInsideCampus(east, 500)) east--;
        check(east > 0 && world.blocked(east, 500, Player.RADIUS), "Surveyed east perimeter stays closed");
        check(world.blocked(east + 40, 500, Player.RADIUS), "Planned land is outside the public play area");
        boolean[] reached = flood(CampusWorld.WIDTH, CampusWorld.HEIGHT, 4,
                List.of(new Point2D.Double(Player.SPAWN_X, Player.SPAWN_Y)), world::blocked);
        int columns = CampusWorld.WIDTH / 4 + 1;
        for (Point2D p : List.of(new Point2D.Double(1280,128), new Point2D.Double(2052,200),
                new Point2D.Double(2052,740), new Point2D.Double(1840,1178), new Point2D.Double(665,1252),
                new Point2D.Double(109,704), new Point2D.Double(66,352))) {
            check(reached[(int) (p.getY() / 4) * columns + (int) (p.getX() / 4)], "Walk to street " + p);
        }
    }

    private static int verifyRooms(CampusWorld world) {
        int total = 0;
        int studyRooms = 0;
        var actors = new HashSet<String>();
        var checked = new HashSet<CampusWorld.Building>();
        for (var door : world.doors) {
            if (!checked.add(door.building())) continue;
            BuildingInterior interior = new BuildingInterior(door, world.doors);
            Rectangle2D b = interior.floor.getBounds2D();
            check(b.getWidth() >= door.building().legacyShape.getBounds2D().getWidth() * 1.39, "Enlarged indoor plan scale");
            check(!interior.rooms.isEmpty(), "Furnished interior: " + door.building().name);
            check(interior.people.size() >= 1 && interior.people.size() <= 2, "One or two indoor NPCs per building");
            for (NPC npc : interior.people) {
                check(actors.add(npc.id) && npc.dialogue.size() > 2, "Distinct conversation: " + npc.id);
                check(interior.blocked(npc.x, npc.y, Player.RADIUS), "Indoor characters have collision");
            }
            List<Point2D> starts = world.doors.stream().filter(d -> d.building() == door.building()).map(interior::landing).toList();
            int step = interior.rooms.stream().anyMatch(room -> !room.enclosed()) ? 1 : 2;
            int columns = (int)b.getWidth() / step + 1;
            boolean[] reached = flood((int)b.getWidth(), (int)b.getHeight(), step, starts, interior::blocked);
            for (NPC npc : interior.people) {
                boolean accessible = false;
                for (int angle = 0; angle < 360; angle += 15) {
                    double radians = Math.toRadians(angle);
                    int x = (int)Math.round((npc.x + 5 * Math.cos(radians)) / step);
                    int y = (int)Math.round((npc.y + 5 * Math.sin(radians)) / step);
                    if (x < 0 || x >= columns || y < 0 || y * columns >= reached.length || !reached[y * columns + x]) continue;
                    interior.player.x = x * step;
                    interior.player.y = y * step;
                    if (interior.nearbyPerson() == npc) accessible = true;
                }
                check(accessible, "Walk up and talk to: " + npc.id);
            }
            for (var room : interior.rooms) {
                total++;
                if (room.name().contains("自习")) {
                    check(door.building().name.equals("Library"), "Self-study rooms belong to the modeled Library");
                    studyRooms++;
                }
                check(room.solids().size() >= 3, "Table and chairs: " + room.name());
                for (var solid : room.solids()) {
                    Rectangle2D furniture = solid.getBounds2D();
                    check(interior.blocked(furniture.getCenterX(), furniture.getCenterY(), Player.RADIUS),
                            "Furniture collision: " + room.name());
                }
                Point2D target = room.walkingPoint();
                boolean accessible = false;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int x = (int)Math.round(target.getX() / step) + dx, y = (int)Math.round(target.getY() / step) + dy;
                        if (x < 0 || x >= columns || y < 0 || y * columns >= reached.length) continue;
                        if (room.bounds().contains(x * step, y * step) && reached[y * columns + x]) accessible = true;
                    }
                }
                check(accessible, "Walk through doorway: " + door.building().name + " / " + room.name());
            }
        }
        check(studyRooms == 1, "A deliberate Library self-study room replaces repeated template rooms");
        return total;
    }

    private static boolean[] flood(int width, int height, int step, List<Point2D> starts, Player.Collision collision) {
        int cols = width / step + 1, rows = height / step + 1;
        boolean[] seen = new boolean[cols * rows], solid = new boolean[seen.length];
        var work = new ArrayDeque<Integer>();
        for (Point2D start : starts) {
            int x = (int)Math.round(start.getX() / step), y = (int)Math.round(start.getY() / step);
            check(!collision.blocked(x * step, y * step, Player.RADIUS), "Walkable start: " + start);
            work.add(y * cols + x);
            seen[y * cols + x] = true;
        }
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!work.isEmpty()) {
            int cell = work.remove(), x = cell % cols, y = cell / cols;
            for (var d : directions) {
                int nx = x + d[0], ny = y + d[1];
                if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue;
                int next = ny * cols + nx;
                if (seen[next] || solid[next]) continue;
                if (collision.blocked(nx * step, ny * step, Player.RADIUS)) { solid[next] = true; continue; }
                if (collision.blocked((x + nx) * step / 2.0, (y + ny) * step / 2.0, Player.RADIUS)) continue;
                seen[next] = true;
                work.add(next);
            }
        }
        return seen;
    }

    private static void verifyLegacySave(CampusWorld sample) throws Exception {
        var home = Files.createTempDirectory("dku-perimeter-save");
        System.setProperty("user.home", home.toString());
        var save = home.resolve(".dku-explorer/save.properties");
        Files.createDirectories(save.getParent());
        Properties data = new Properties();
        data.setProperty("mapVersion", "dku-campus-map-reference-v34");
        var fog = "0".repeat(CampusWorld.LEGACY_COLS * 56).toCharArray();
        fog[28 * CampusWorld.LEGACY_COLS + 23] = '1';
        data.setProperty("explored", new String(fog));
        var flags = "0".repeat(sample.places.size()).toCharArray();
        int court = sample.places.stream().map(p -> p.name).toList().indexOf(CampusMapDetails.BASKETBALL_NAME);
        flags[court] = '1';
        data.setProperty("places", new String(flags));
        try (var output = Files.newOutputStream(save)) { data.store(output, null); }
        var field = GamePanel.class.getDeclaredField("world");
        field.setAccessible(true);
        SwingUtilities.invokeAndWait(() -> {
            try {
                var game = new GamePanel();
                var loaded = (CampusWorld) field.get(game);
                check(loaded.explored[23][28], "Legacy fog retains the same row and column after expansion");
                check(loaded.places.get(court).discovered, "Keep v34 basketball discovery");
                game.stop();
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
