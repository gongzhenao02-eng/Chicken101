import java.awt.Color;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.BufferedOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import javax.swing.SwingUtilities;

/** Writes 960x640 BGR frames to stdout. Use an encoder in a separate process. */
public final class CampusVerificationVideo {
    private static final int WIDTH = 960, HEIGHT = 640;
    private static final BufferedImage IMAGE = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_3BYTE_BGR);
    private static final byte[] PIXELS = ((DataBufferByte) IMAGE.getRaster().getDataBuffer()).getData();
    private static GamePanel game;
    private static Player player;
    private static Field zoom, light, time;

    private static Field field(String name) throws ReflectiveOperationException {
        var field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void paint(OutputStream output, String caption) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try { time.setDouble(game, time.getDouble(game) + 1.0 / 12); }
            catch (IllegalAccessException ex) { throw new IllegalStateException(ex); }
            var graphics = IMAGE.createGraphics();
            try {
                game.paint(graphics);
                graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
                int width = graphics.getFontMetrics().stringWidth(caption);
                graphics.setColor(new Color(20, 28, 38, 226));
                graphics.fillRoundRect(14, 13, width + 28, 34, 9, 9);
                graphics.setColor(Color.WHITE);
                graphics.drawString(caption, 28, 35);
            } finally {
                graphics.dispose();
            }
        });
        output.write(PIXELS);
        Thread.sleep(40);
    }

    private static void key(int code, boolean pressed) {
        game.getActionMap().get(code + (pressed ? "_pressed" : "_released")).actionPerformed(null);
    }

    private static void step(CampusDoors.Door door, boolean entering) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            boolean across = entering && player.x < door.x() - .24;
            key(KeyEvent.VK_D, across);
            key(KeyEvent.VK_W, entering && !across);
            key(KeyEvent.VK_S, !entering);
            for (int i = 0; i < 3; i++) {
                game.advancePlayer(1.0 / 45);
                if ((game.companionRoom() != null) == entering) break;
            }
            key(KeyEvent.VK_D, false);
            key(KeyEvent.VK_W, false);
            key(KeyEvent.VK_S, false);
        });
    }

    private static void location(double x, double y, double magnification, boolean daytime) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            player.x = x;
            player.y = y;
            try {
                zoom.setDouble(game, magnification);
                light.setBoolean(game, daytime);
            } catch (IllegalAccessException ex) { throw new IllegalStateException(ex); }
        });
    }

    private static void record(OutputStream output, CampusDoors.Door door) throws Exception {
        String building = door.buildingLabel();
        for (int i = 0; i < 28; i++) {
            location(door.x() - 34 + .72 * i, door.y() + 14, 1.3, false);
            paint(output, building + " | first approach");
        }

        for (int i = 0; i < 44; i++) {
            location(door.x() - 25, door.y() + 10, 1 + .8 * Math.abs(1 - 2 * (i % 22) / 21.), false);
            paint(output, building + " | rapid zoom");
        }

        for (int i = 0; i < 42; i++) {
            boolean daytime = i < 20;
            location(door.x() - 25, door.y() + 10, 1.8, daytime);
            paint(output, building + (daytime ? " | neutral daylight" : " | sunset"));
        }

        location(door.x() - 11, door.y() + 11, 1.3, false);
        for (int i = 0; i < 42 && game.companionRoom() == null; i++) {
            step(door, true);
            paint(output, building + " | automatic entry");
        }
        if (game.companionRoom() == null) throw new IllegalStateException("Could not enter " + building);
        for (int i = 0; i < 15; i++) paint(output, building + " | inside");
        for (int i = 0; i < 32 && game.companionRoom() != null; i++) {
            step(door, false);
            paint(output, building + " | automatic exit");
        }
        if (game.companionRoom() != null) throw new IllegalStateException("Could not leave " + building);
        for (int i = 0; i < 8; i++) paint(output, building + " | outside");
        System.err.println("Verified automatic entry and exit for " + building);
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("dku-video-").toString());
        SwingUtilities.invokeAndWait(() -> {
            game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
            game.setSize(WIDTH, HEIGHT);
            game.doLayout();
        });
        player = (Player) field("player").get(game);
        var world = (CampusWorld) field("world").get(game);
        zoom = field("zoom");
        light = field("neutralLight");
        time = field("time");
        try (var output = new BufferedOutputStream(System.out)) {
            for (String name : new String[]{"Sports Complex", "Library"}) {
                var door = world.doors.stream()
                        .filter(d -> d.building().name.equals(name) && d.side() == CampusDoors.Side.SOUTH)
                        .findFirst().orElseThrow();
                record(output, door);
            }
        } finally {
            SwingUtilities.invokeAndWait(game::stop);
        }
    }
}
