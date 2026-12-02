import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Checks the announcement user flow, input isolation, responsive controls and packaged emblem. */
public class AnnouncementTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-announcement-").toString());
        try (var stream = GameAssets.open(AnnouncementPanel.EMBLEM_PATH)) {
            check(ImageIO.read(stream) != null, "The official emblem must be readable from the JAR");
        }
        SwingUtilities.invokeAndWait(() -> {
            try {
                GamePanel game = new GamePanel();
                AnnouncementPanel page = (AnnouncementPanel) field(game, "announcementPanel");
                JButton notice = (JButton) field(game, "announcementButton");
                Player player = (Player) field(game, "player");
                check(page.isVisible(), "The announcement must appear on every fresh game launch");
                check("Hello DKU".equals(page.getAccessibleContext().getAccessibleDescription()),
                        "The announcement content must be Hello DKU");

                for (int[] size : new int[][]{{1000, 700}, {1500, 950}, {1920, 1080}}) {
                    game.setSize(size[0], size[1]);
                    layout(game);
                    var buttons = new ArrayList<JButton>();
                    for (Component child : game.getComponents()) {
                        if (child instanceof JButton button && child.isVisible()) buttons.add(button);
                    }
                    check(buttons.size() == 8 && buttons.stream().anyMatch(button -> "campus-orbit-space".equals(button.getName()))
                                    && buttons.stream().anyMatch(button -> "campus-community".equals(button.getName()))
                                    && buttons.stream().anyMatch(button -> "campus-study-spaces".equals(button.getName())),
                            "The persistent controls should include calendar/forum and study spaces");
                    Rectangle window = new Rectangle(0, 0, size[0], size[1]);
                    for (JButton button : buttons) {
                        check(window.contains(button.getBounds()), "Control must remain inside the window");
                        check(button.getHeight() >= 54 && button.getWidth() >= 54, "Pins must have room for artwork and a caption");
                        int mapHeight = (int) Math.round(211 * CampusWorld.HEIGHT
                                / (double) CampusWorld.WIDTH);
                        check(button.getX() > size[0] / 2 && button.getY() >= 24 + mapHeight + 35,
                                "Controls must be below the right-hand minimap");
                        int offset = button.getX() - notice.getX();
                        check(offset >= 0 && offset <= 2 * button.getWidth() && offset % button.getWidth() == 0,
                                "Controls must align with the three badge columns");
                        for (JButton other : buttons) {
                            check(button == other || !button.getBounds().intersects(other.getBounds()),
                                    "Controls must not overlap");
                        }
                    }
                }
                game.setSize(1500, 950);
                layout(game);
                if (args.length > 0) snapshot(game, Path.of(args[0], "announcement.png"));

                double x = player.x, y = player.y;
                press(game, KeyEvent.VK_D);
                press(game, KeyEvent.VK_TAB);
                tick(game);
                check(player.x == x && player.y == y, "The player must stay still beneath the notice");
                check(!(Boolean) field(game, "mapOpen"), "Map shortcut must not open behind the notice");
                JButton enter = childButton(page, "announcement-enter");
                enter.doClick(0);
                check(!page.isVisible(), "Enter Campus should dismiss the notice");
                check(!((Input) field(game, "input")).down(KeyEvent.VK_D), "Dismissal must clear held keys");
                layout(game);
                if (args.length > 0) snapshot(game, Path.of(args[0], "campus-controls.png"));

                notice.doClick(0);
                check(page.isVisible(), "The announcement button must reopen the page");
                childButton(page, "announcement-close").doClick(0);
                check(!page.isVisible(), "The close button must return to campus");
                for (int key : new int[]{KeyEvent.VK_ENTER, KeyEvent.VK_ESCAPE}) {
                    notice.doClick(0);
                    press(game, key);
                    tick(game);
                    check(!page.isVisible(), "Enter and Escape must dismiss the page");
                }
                // Opening on top of an existing chat must preserve that conversation's visibility.
                var world = (CampusWorld) field(game, "world");
                var openChat = GamePanel.class.getDeclaredMethod("openChat", NPC.class);
                openChat.setAccessible(true);
                openChat.invoke(game, world.npcs.get(0));
                notice.doClick(0);
                var chat = (ChatSidebar) field(game, "chatSidebar");
                check(!chat.isVisible(), "Chat must be hidden while reading the announcement");
                enter.doClick(0);
                check(chat.isVisible(), "Closing the announcement must restore the chat");
                game.stop();
            } catch (Exception exception) { throw new RuntimeException(exception); }
        });
        System.out.println("PASS: startup announcement, reopen, close/Enter/Escape, input isolation, "
                + "chat restoration, responsive right-hand controls and bundled DKU emblem");
    }

    private static Object field(GamePanel game, String name) throws Exception {
        var field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(game);
    }

    private static void tick(GamePanel game) throws Exception {
        var method = GamePanel.class.getDeclaredMethod("tick");
        method.setAccessible(true);
        method.invoke(game);
    }

    private static void press(GamePanel game, int key) {
        game.getActionMap().get(key + "_pressed").actionPerformed(null);
    }

    private static JButton childButton(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && name.equals(button.getName())) return button;
        }
        throw new AssertionError("Button not found: " + name);
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) layout(container);
        }
    }

    private static void snapshot(JPanel panel, Path path) throws Exception {
        Files.createDirectories(path.toAbsolutePath().getParent());
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        panel.printAll(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", path.toFile());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
