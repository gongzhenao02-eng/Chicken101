import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Properties;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Checks every doorway, including both sides of the scene transition. */
public class BuildingEntranceTest {
    public static void main(String[] args) throws Exception {
        var home = Files.createTempDirectory("dku-building-entrance-");
        System.setProperty("user.home", home.toString());
        var world = new CampusWorld();
        verifyApproaches(world);
        SwingUtilities.invokeAndWait(() -> {
            GamePanel game = new GamePanel();
            JFrame frame = null;
            try {
                if (args.length > 0 && args[0].equals("--window")) {
                    frame = new JFrame("DKU entrance check");
                    frame.setContentPane(game);
                    frame.setSize(1500, 950);
                    frame.setVisible(true);
                    check(game.isShowing(), "Open a visible Swing window before testing doors");
                } else {
                    game.setSize(1500, 950);
                }
                game.doLayout();
                game.getActionMap().get(KeyEvent.VK_ENTER + "_pressed").actionPerformed(null);
                runActions(game);
                key(game, KeyEvent.VK_ENTER, false);
                verifyTransitions(game);
                verifyIndoorChat(game);
            } finally {
                game.stop();
                if (frame != null) frame.dispose();
            }
        });
        System.out.printf("PASS: %d named doors reachable from spawn, automatic entry and exit, animated doors, movement, indoor conversations, and outdoor saves%n",
                world.doors.size());
    }

    private static void verifyApproaches(CampusWorld world) {
        var labels = new HashSet<String>();
        check(world.doors.size() == 72 && world.doors.stream().map(d -> CampusTargets.sceneId(d.building()))
                .distinct().count() == 24, "Preserve all published entrances and interior scene keys");
        int step = 3;
        int columns = CampusWorld.WIDTH / step + 1, rows = CampusWorld.HEIGHT / step + 1;
        boolean[] visited = new boolean[columns * rows];
        boolean[] checked = new boolean[visited.length];
        var queue = new ArrayDeque<Integer>();
        int start = (int) Math.round(Player.SPAWN_Y / step) * columns
                + (int) Math.round(Player.SPAWN_X / step);
        queue.add(start);
        visited[start] = true;
        int[][] directions = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
        while (!queue.isEmpty()) {
            int from = queue.remove();
            int x = from % columns, y = from / columns;
            for (int[] direction : directions) {
                int nx = x + direction[0], ny = y + direction[1];
                if (nx < 1 || ny < 1 || nx >= columns - 1 || ny >= rows - 1) continue;
                int cell = ny * columns + nx;
                if (visited[cell]) continue;
                if (!checked[cell] && world.blocked(nx * step, ny * step, Player.RADIUS)) {
                    checked[cell] = true;
                    continue;
                }
                if (checked[cell]) continue;
                if (world.blocked((x + nx) * step / 2.0, (y + ny) * step / 2.0, Player.RADIUS)) continue;
                visited[cell] = true;
                queue.add(cell);
            }
        }
        for (var door : world.doors) {
            check(labels.add(door.label()) && door.label().matches(".+[东南西北]门"), "Door label: " + door.label());
            int normalX = door.side().dx, normalY = door.side().dy;
            check(door.building().shape.contains(door.x() - normalX * .4, door.y() - normalY * .4)
                    && !door.building().shape.contains(door.x() + normalX * .4, door.y() + normalY * .4),
                    "Exterior threshold crosses the actual facade: " + door.label());
            int x = (int) Math.round(door.outsideX() / step), y = (int) Math.round(door.outsideY() / step);
            boolean walkable = false;
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    if (visited[(y + dy) * columns + x + dx]
                            && NavigationService.clear(new CampusTargets.Point((x + dx) * step, (y + dy) * step),
                                    NavigationService.outside(door), world::blocked, Player.RADIUS)) walkable = true;
                }
            }
            check(walkable, "Door must be reachable from spawn: " + door.label());
        }
        for (var building : world.buildings) {
            check(world.doors.stream().filter(door -> door.building() == building).count() >= 2, "Building needs alternative access: " + building.name);
        }
    }

    private static void verifyTransitions(GamePanel game) {
        var world = (CampusWorld) field(game, "world");
        var player = (Player) field(game, "player");
        var sensors = (AutomaticDoors) field(game, "automaticDoors");
        game.advancePlayer(.05);
        check(sensors.nearest() == null, "Doors stay closed when the player is far away");
        for (var door : world.doors) {
            player.x = door.outsideX();
            player.y = door.outsideY();
            game.advancePlayer(.04);
            check(sensors.openness(door) > 0 && sensors.openness(door) < 1, "Door starts sliding open: " + door.label());
            game.advancePlayer(.05);
            check(sensors.openness(door) == 1 && game.companionRoom() == null,
                    "Standing near an open door does not enter: " + door.label());

            int outward = direction(door.side().dx, door.side().dy);
            int inward = direction(-door.side().dx, -door.side().dy);
            move(game, inward, .05, true);
            var room = game.companionRoom();
            check(room != null && room.entry == door, "Sprint across threshold enters the correct building: " + door.label());
            check(!room.blocked(room.player.x, room.player.y, Player.RADIUS), "Clear indoor standing position");
            move(game, inward, .01, true);
            check(game.companionRoom() == room && sensors.openness(door) == 1,
                    "Holding the same movement key after entering cannot immediately exit");

            move(game, outward, .05, true);
            check(game.companionRoom() == null && player.x == door.outsideX() && player.y == door.outsideY(),
                    "Walk out to the matched exterior landing: " + door.label());
            move(game, outward, .01, true);
            check(game.companionRoom() == null, "Holding the same key while leaving cannot immediately reenter");
        }

        var east = world.doors.stream().filter(d -> d.label().equals("图书馆东门")).findFirst().orElseThrow();
        var doorway = AutomaticDoors.Doorway.outside(east);
        check(doorway.touches(east.x() + 4, east.y() + 4, east.x() + 2, east.y() + 4),
                "The player's feet overlap the edge of the opening");
        check(!doorway.touches(east.x() + 4, east.y() + 7, east.x() + 2, east.y() + 7),
                "The frame outside the opening does not trigger entry");
        check(renderedDoor(east, false, 0) != renderedDoor(east, false, 1)
                && renderedDoor(east, true, 0) != renderedDoor(east, true, 1),
                "The interior and exterior sprites both show the leaves sliding away");
        player.x = east.outsideX();
        player.y = east.outsideY() + 7;
        move(game, KeyEvent.VK_A, .05, true);
        move(game, KeyEvent.VK_A, .05, true);
        check(game.companionRoom() == null && !world.blocked(player.x, player.y, Player.RADIUS),
                "A player touching the facade beside the door cannot enter");
        player.x = east.outsideX();
        player.y = east.outsideY();
        move(game, KeyEvent.VK_D, .05, true);
        move(game, KeyEvent.VK_D, .05, true);
        move(game, KeyEvent.VK_D, .05, true);
        for (int i = 0; i < 4; i++) game.advancePlayer(.05);
        check(sensors.openness(east) == 0, "Door closes when the player leaves the sensor area");

        var north = world.doors.stream().filter(d -> d.label().equals("学生公寓北门")).findFirst().orElseThrow();
        var south = world.doors.stream().filter(d -> d.label().equals("学生公寓南门")).findFirst().orElseThrow();
        player.x = north.outsideX();
        player.y = north.outsideY();
        cross(game, north, true);
        var room = game.companionRoom();
        verifyOutdoorSave(game, north);
        room.player.x = room.landing(south).getX();
        room.player.y = room.landing(south).getY();
        cross(game, south, false);
        check(player.x == south.outsideX() && player.y == south.outsideY(), "Exit through another door in the same scene");
    }

    private static int renderedDoor(CampusDoors.Door door, boolean inside, double openness) {
        var image = new java.awt.image.BufferedImage(60, 60, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        graphics.translate(30, 30);
        graphics.scale(4, 4);
        graphics.translate(-(inside ? door.planX() : door.x()), -(inside ? door.planY() : door.y()));
        door.draw(graphics, inside, openness);
        graphics.dispose();
        return image.getRGB(30, 30);
    }

    private static void cross(GamePanel game, CampusDoors.Door door, boolean entering) {
        int sign = entering ? -1 : 1;
        move(game, direction(door.side().dx * sign, door.side().dy * sign), .05, true);
        check((game.companionRoom() != null) == entering, "Crossed " + door.label());
    }

    private static int direction(int dx, int dy) {
        if (dx < 0) return KeyEvent.VK_A;
        if (dx > 0) return KeyEvent.VK_D;
        return dy < 0 ? KeyEvent.VK_W : KeyEvent.VK_S;
    }

    private static void move(GamePanel game, int direction, double duration, boolean sprint) {
        if (sprint) key(game, KeyEvent.VK_SHIFT, true);
        key(game, direction, true);
        game.advancePlayer(duration);
        key(game, direction, false);
        if (sprint) key(game, KeyEvent.VK_SHIFT, false);
    }

    private static void verifyIndoorChat(GamePanel game) {
        var world = (CampusWorld) field(game, "world");
        var outdoor = (Player) field(game, "player");
        var east = world.doors.stream().filter(d -> d.label().equals("图书馆东门")).findFirst().orElseThrow();
        var south = world.doors.stream().filter(d -> d.label().equals("图书馆南门")).findFirst().orElseThrow();
        outdoor.x = east.outsideX();
        outdoor.y = east.outsideY();
        cross(game, east, true);
        var interior = (BuildingInterior) field(game, "interior");
        check("library-east-1ujcrvu".equals(CampusTargets.doorId(east))
                && interior.landing(east).distance(242.2, 53.2) < 1e-6, "Restore the published Library east door save");
        var it = interior.people.stream().filter(npc -> npc.name.contains("IT 服务台")).findFirst().orElseThrow();
        check(it.x > interior.floor.getBounds2D().getWidth() * .72, "The IT desk must be on the east side");
        check(interior.rooms.stream().anyMatch(room -> room.name().equals("IT 服务台")
                && room.center().getX() > interior.floor.getBounds2D().getWidth() * .7), "East-side IT desk room");
        pointPlayerAt(interior, it);
        press(game, KeyEvent.VK_Q);
        var chat = (ChatSidebar) field(game, "chatSidebar");
        check(chat.isVisible() && ((JLabel) field(chat, "characterLabel")).getText().contains(it.name),
                "Q opens the current building character's chat");
        var options = (JPanel) field(chat, "optionsPanel");
        ((JButton) options.getComponent(0)).doClick(0);
        var sessions = (java.util.List<?>) field(chat, "conversations");
        int index = (int) field(chat, "selectedIndex");
        var session = (DialogueSession) field(sessions.get(index), "session");
        check(session.current().text.contains("一楼东门"), "The IT character gives the location in its reply");
        var landing = interior.landing(east);
        interior.player.x = landing.getX();
        interior.player.y = landing.getY();
        key(game, KeyEvent.VK_D, true);
        try {
            var tick = GamePanel.class.getDeclaredMethod("tick");
            tick.setAccessible(true);
            tick.invoke(game);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        key(game, KeyEvent.VK_D, false);
        check(game.companionRoom() == interior && interior.player.x == landing.getX(),
                "Chat pauses movement and automatic doors");
        press(game, KeyEvent.VK_ESCAPE);
        check(!chat.isVisible(), "Esc closes indoor chat");
        interior.player.x = interior.landing(south).getX();
        interior.player.y = interior.landing(south).getY();
        cross(game, south, false);
        check(outdoor.x == south.outsideX() && field(game, "interior") == null, "Use the other library door");
        cross(game, south, true);
        var revisit = (BuildingInterior) field(game, "interior");
        pointPlayerAt(revisit, revisit.people.get(0));
        press(game, KeyEvent.VK_Q);
        check((int) field(chat, "selectedIndex") == index && ((java.util.List<?>)field(chat, "conversations")).size() == index + 1,
                "Reloading the building keeps one conversation per indoor character");
        press(game, KeyEvent.VK_ESCAPE);
    }

    private static void pointPlayerAt(BuildingInterior interior, NPC npc) {
        for (int angle = 0; angle < 360; angle += 30) {
            double radians = Math.toRadians(angle);
            interior.player.x = npc.x + 6 * Math.cos(radians);
            interior.player.y = npc.y + 6 * Math.sin(radians);
            if (!interior.blocked(interior.player.x, interior.player.y, Player.RADIUS)
                    && interior.nearbyPerson() == npc) return;
        }
        throw new AssertionError("NPC has no nearby approach: " + npc.id);
    }

    private static void verifyOutdoorSave(GamePanel game, CampusDoors.Door door) {
        check(game.saveGame(), "Save works indoors");
        var properties = new Properties();
        try (var in = Files.newInputStream((java.nio.file.Path) field(game, "savePath"))) {
            properties.load(in);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        check(Double.parseDouble(properties.getProperty("x")) == door.outsideX()
                && Double.parseDouble(properties.getProperty("y")) == door.outsideY(), "Save keeps a valid outdoor coordinate");
    }

    private static void press(GamePanel game, int key) {
        key(game, key, true);
        runActions(game);
        key(game, key, false);
    }

    private static void key(GamePanel game, int key, boolean pressed) {
        game.getActionMap().get(key + (pressed ? "_pressed" : "_released")).actionPerformed(null);
    }

    private static void runActions(GamePanel game) {
        try {
            Method method = GamePanel.class.getDeclaredMethod("handleActions");
            method.setAccessible(true);
            method.invoke(game);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object field(Object game, String name) {
        try {
            Field field = game.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(game);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
