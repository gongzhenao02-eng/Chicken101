import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Opens Main on a desktop display and runs the real registration, movement and change-character paths. */
public class PlayerEntryWindowTest {
    private static final String PASSWORD = "only-a-window-test";
    private static Path evidence;

    public static void main(String[] args) throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("dku-entry-window-").toString());
        if (args.length != 0) evidence = Files.createDirectories(Path.of(args[0]));
        try {
            JFrame frame = open();
            var start = (LoginPanel) edt(frame::getContentPane);
            shot(frame, "01-south-gate-login");

            typeRegistration(start, "first-player", "青禾玩家");
            await(() -> named(frame, "avatar-back", JButton.class) != null);
            click(frame, "avatar-back");
            LocalPlayerTest.check(!Files.exists(PlayerSession.root().resolve("players.properties")), "Back left a registered account");
            fill(start, "player-password", PASSWORD);
            click(start, "registration-next");
            await(() -> named(frame, "avatar-confirm", JButton.class) != null);
            shot(frame, "02-six-avatar-picker");
            click(frame, "avatar-confirm");
            GamePanel first = game(frame);
            stopSimulation(first);
            LocalPlayerTest.check(edt(first::avatar) == PlayableAvatar.QINGHE && edt(() -> player(first).y) == Player.SPAWN_Y,
                    "New player did not enter the South Gate with the selected avatar");
            onEdt(() -> verifyPerspectiveKeepsAvatar(first));
            screenshotRoute(first);

            var inside = edt(first::companionRoom);
            LocalPlayerTest.check(inside != null && inside.entry.building().name.equals("Library"), "The player did not walk into the library");
            double x = edt(() -> inside.player.x), y = edt(() -> inside.player.y);
            shot(frame, "03-library-before");
            edt(() -> { companion(first).showDiary(3); return null; });
            SwingUtilities.invokeLater(() -> named(first, "change-avatar", JButton.class).doClick(0));
            JDialog picker = awaitValue(() -> {
                for (Window window : Window.getWindows()) {
                    if (window instanceof JDialog dialog && dialog.isShowing() && named(dialog, "avatar-confirm", JButton.class) != null) return dialog;
                }
                return null;
            });
            onEdt(() -> named(picker, "avatar-04-xingran", JToggleButton.class).doClick(0));
            click(picker, "avatar-confirm");
            LocalPlayerTest.check(edt(first::avatar) == PlayableAvatar.XINGRAN && inside.player.design() == PlayableAvatar.XINGRAN.design
                    && inside.player.x == x && inside.player.y == y, "Changing avatar changed position or failed to update indoor player");
            shot(frame, "04-library-after");
            onEdt(() -> {
                move(first, KeyEvent.VK_D, 0, .018);
                var journal = companion(first).journal;
                var quests = companion(first).quests;
                quests.accept(quests.quest(CampusQuests.FIRST), false);
                addPlan(journal, "A 图书馆计划");
            });
            var finalVisit = edt(first::indoorVisit);
            LocalPlayerTest.check(finalVisit.x() != x || finalVisit.y() != y, "Player could not move after changing clothes");
            close(frame);

            // A new application window goes through the real credential screen and restores the persisted room.
            JFrame restarted = open();
            fill(restarted, "player-username", "first-player");
            fill(restarted, "player-password", "incorrect-password");
            click(restarted, "player-login");
            await(() -> named(restarted, "player-login", JButton.class).isEnabled());
            LocalPlayerTest.check(edt(restarted::getContentPane) instanceof LoginPanel, "Bad credentials opened the game");
            fill(restarted, "player-password", PASSWORD);
            click(restarted, "player-login");
            GamePanel restored = game(restarted);
            stopSimulation(restored);
            LocalPlayerTest.check(edt(restored::avatar) == PlayableAvatar.XINGRAN && edt(restored::indoorVisit).equals(finalVisit)
                    && edt(() -> companion(restored).journal.quests.containsKey(CampusQuests.FIRST)
                    && companion(restored).journal.plans.values().stream().anyMatch(p -> p.title().equals("A 图书馆计划"))),
                    "Restart did not restore player A's character, room, task and plan");

            onEdt(() -> companion(restored).showDiary(3));
            click(restarted, "player-sign-out");
            await(() -> restarted.getContentPane() instanceof LoginPanel);
            typeRegistration(restarted, "second-player", "闻澈玩家");
            await(() -> named(restarted, "avatar-confirm", JButton.class) != null);
            onEdt(() -> named(restarted, "avatar-06-wenche", JToggleButton.class).doClick(0));
            click(restarted, "avatar-confirm");
            GamePanel second = game(restarted);
            stopSimulation(second);
            LocalPlayerTest.check(edt(second::avatar) == PlayableAvatar.WENCHE && edt(second::indoorVisit) == null
                    && edt(() -> companion(second).journal.plans.isEmpty()), "Player B received A's role, location or plans");
            onEdt(() -> addPlan(companion(second).journal, "B 体育馆计划"));
            close(restarted);
            System.out.println("PASS: Main window registration, cancel and wrong password, South Gate to library by movement, room entry, same-position avatar change, logout and two independent player saves");
        } finally {
            onEdt(() -> {
                for (Window window : Window.getWindows()) {
                    if (window instanceof JFrame frame && frame.getContentPane() instanceof GamePanel panel && frame.isShowing()) panel.stop();
                    window.dispose();
                }
            });
        }
    }

    private static void verifyPerspectiveKeepsAvatar(GamePanel game) {
        try {
            var actions = GamePanel.class.getDeclaredMethod("handleActions");
            actions.setAccessible(true);
            var keys = game.getActionMap();
            keys.get(KeyEvent.VK_F8 + "_pressed").actionPerformed(null);
            actions.invoke(game);
            keys.get(KeyEvent.VK_F8 + "_released").actionPerformed(null);
            LocalPlayerTest.check(companion(game).journal.depthMode == CampusDepthMode.PEDESTRIAN,
                    "F8 did not activate pedestrian view in the new account");
            keys.get(KeyEvent.VK_X + "_pressed").actionPerformed(null);
            game.advancePlayer(.016);
            keys.get(KeyEvent.VK_X + "_released").actionPerformed(null);
            LocalPlayerTest.check((int) field(game, "streetDirection") == 1
                    && player(game).design() == PlayableAvatar.QINGHE.design,
                    "Quarter-turn changed the selected avatar");
            companion(game).journal.depthMode = CampusDepthMode.OBLIQUE;
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void addPlan(PlayerJournal journal, String title) {
        String id = PlayerJournal.Plan.newId();
        journal.plans.put(id, new PlayerJournal.Plan(id, title, LocalDate.of(2026, 12, 6), LocalTime.of(9, 0),
                LocalTime.of(10, 0), journal.zone, CampusTargets.LIBRARY, "", "", false, 0, Instant.now(), Instant.now(), false));
    }

    private static void screenshotRoute(GamePanel game) throws Exception {
        var world = edt(() -> (CampusWorld) field(game, "world"));
        var targets = edt(() -> companion(game).targets);
        var start = edt(() -> new CampusTargets.Point(player(game).x, player(game).y));
        NavigationService.Route route;
        try (var navigation = new NavigationService(targets)) {
            var collision = world.navigationCollision();
            route = navigation.plan(start, null, targets.get(CampusTargets.LIBRARY),
                    (x, y, radius) -> collision.blocked(x, y, radius + .32));
        }
        var leg = route.first();
        LocalPlayerTest.check(leg != null && leg.door() != null, "Can't plan a path from South Gate to library: " + route.problem());
        onEdt(() -> {
            Player outside = player(game);
            for (var point : leg.points()) {
                double sx = outside.x, sy = outside.y;
                int count = Math.max(1, (int)Math.ceil(Math.hypot(point.x() - sx, point.y() - sy) / .27));
                for (int step = 1; step <= count && game.companionRoom() == null; step++) {
                    double fraction = step / (double)count;
                    double dx = sx + (point.x() - sx) * fraction - outside.x;
                    double dy = sy + (point.y() - sy) * fraction - outside.y;
                    if (Math.abs(dx) > .0001) move(game, dx < 0 ? KeyEvent.VK_A : KeyEvent.VK_D, 0, Math.abs(dx) / 90.);
                    if (game.companionRoom() == null && Math.abs(dy) > .0001) {
                        move(game, 0, dy < 0 ? KeyEvent.VK_W : KeyEvent.VK_S, Math.abs(dy) / 90.);
                    }
                }
                if (game.companionRoom() == null && Math.hypot(point.x() - outside.x, point.y() - outside.y) > .6) {
                    throw new AssertionError("Walk stalled at " + outside.x + "," + outside.y + " toward " + point);
                }
            }
            var side = leg.door().side();
            int h = side.dx == 0 ? 0 : side.dx > 0 ? KeyEvent.VK_A : KeyEvent.VK_D;
            int v = side.dy == 0 ? 0 : side.dy > 0 ? KeyEvent.VK_W : KeyEvent.VK_S;
            for (int i = 0; i < 20 && game.companionRoom() == null; i++) move(game, h, v, .035);
        });
    }

    private static void move(GamePanel game, int h, int v, double dt) {
        if (h != 0) game.getActionMap().get(h + "_pressed").actionPerformed(null);
        if (v != 0) game.getActionMap().get(v + "_pressed").actionPerformed(null);
        game.advancePlayer(dt);
        game.clearInput();
    }

    private static void stopSimulation(GamePanel game) throws Exception {
        onEdt(() -> {
            ((Timer)field(game, "timer")).stop();
            var announcement = named(game, "announcement-enter", JButton.class);
            if (announcement != null) announcement.doClick(0);
        });
    }

    private static void typeRegistration(Container page, String name, String nickname) throws Exception {
        click(page, "create-player");
        fill(page, "player-username", name);
        fill(page, "player-nickname", nickname);
        fill(page, "player-password", PASSWORD);
        click(page, "registration-next");
    }

    private static void fill(Container parent, String name, String value) throws Exception {
        onEdt(() -> named(parent, name, JTextField.class).setText(value));
    }

    private static void click(Container parent, String name) throws Exception {
        onEdt(() -> named(parent, name, JButton.class).doClick(0));
    }

    private static JFrame open() throws Exception {
        Main.main(new String[0]);
        return awaitValue(() -> {
            for (var window : JFrame.getFrames()) {
                if (window instanceof JFrame frame && frame.isShowing() && frame.getContentPane() instanceof LoginPanel) return frame;
            }
            return null;
        });
    }

    private static GamePanel game(JFrame frame) throws Exception {
        return awaitValue(() -> frame.getContentPane() instanceof GamePanel game ? game : null);
    }

    private static void close(JFrame frame) throws Exception {
        onEdt(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        await(() -> !frame.isDisplayable());
    }

    private static void shot(Window window, String name) throws Exception {
        if (evidence == null) return;
        onEdt(() -> { window.repaint(); java.awt.Toolkit.getDefaultToolkit().sync(); });
        var robot = new Robot();
        robot.waitForIdle();
        robot.delay(220);
        Rectangle bounds = edt(() -> new Rectangle(window.getLocationOnScreen(), window.getSize()));
        ImageIO.write(robot.createScreenCapture(bounds), "png", evidence.resolve(name + ".png").toFile());
    }

    private static <T extends Component> T named(Container parent, String name, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) continue;
            if (type.isInstance(child) && name.equals(child.getName())) return type.cast(child);
            if (child instanceof Container container) {
                T next = named(container, name, type);
                if (next != null) return next;
            }
        }
        return null;
    }

    private static Player player(GamePanel game) { return (Player)field(game, "player"); }
    private static CampusCompanion companion(GamePanel game) { return (CampusCompanion)field(game, "companion"); }

    private static Object field(Object instance, String name) {
        try {
            Field field = instance.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(instance);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }

    private static <T> T edt(Supplier<T> action) throws Exception {
        var value = new AtomicReference<T>();
        onEdt(() -> value.set(action.get()));
        return value.get();
    }

    private static void await(Supplier<Boolean> action) throws Exception { awaitValue(() -> action.get() ? Boolean.TRUE : null); }

    private static <T> T awaitValue(Supplier<T> action) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        T value;
        while ((value = edt(action)) == null) {
            if (System.nanoTime() > deadline) throw new AssertionError("Timed out waiting for Swing state");
            Thread.sleep(35);
        }
        return value;
    }
}
