import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class BuildingInteractionTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-building-test-").toString());
        testDistances();
        SwingUtilities.invokeAndWait(() -> {
            try { testGameAndGuide(args.length == 0 ? null : Path.of(args[0])); }
            catch (Exception exception) { throw new RuntimeException(exception); }
        });
        System.out.println("PASS: 20-unit footprint/marker and NPC interaction, corners, courtyard holes, "
                + "grouped buildings, Q interaction, NPC priority, scrolling, reset and clickable links");
    }

    private static void testDistances() throws Exception {
        CampusWorld world = new CampusWorld();
        world.buildings.clear();
        world.places.clear();
        var building = new CampusWorld.Place("Test Building", "", 200, 230);
        var courtyard = new CampusWorld.Place("Courtyard", "", 650, 830);
        var grouped = new CampusWorld.Place("Service Building", "", 1000, 1000);
        world.places.addAll(List.of(building, courtyard, grouped));
        Area ring = new Area(new Rectangle2D.Double(500, 500, 300, 300));
        ring.subtract(new Area(new Rectangle2D.Double(540, 540, 220, 220)));
        world.buildings.add(new CampusWorld.Building("Test Building",
                new Rectangle2D.Double(100, 100, 200, 80), Color.GRAY));
        world.buildings.add(new CampusWorld.Building("Courtyard", ring, Color.GRAY));
        world.buildings.add(new CampusWorld.Building("Service Building I",
                new Rectangle2D.Double(800, 100, 60, 80), Color.GRAY));
        world.buildings.add(new CampusWorld.Building("Service Building II",
                new Rectangle2D.Double(960, 100, 60, 80), Color.GRAY));
        invoke(world, "bindPlaceInteractionAreas");
        check(world.nearestPlace(80, 140, 20) == building, "Exactly 20 from the wall must work");
        check(world.nearestPlace(79.9, 140, 20) == null, "More than 20 from the wall must not work");
        check(world.nearestPlace(80, 80, 20) == null, "Diagonal corners must use actual distance");
        check(world.nearestPlace(90, 90, 20) == building, "Nearby building corners must work");
        check(world.nearestPlace(200, 250, 20) == building, "Existing markers should still work");
        check(world.nearestPlace(650, 650, 20) == null, "An empty courtyard is not the building footprint");
        check(world.nearestPlace(550, 650, 20) == courtyard, "Inner courtyard walls must work");
        check(world.nearestPlace(790, 140, 20) == grouped, "First grouped building must work");
        check(world.nearestPlace(1030, 140, 20) == grouped, "Second grouped building must work");
        check(world.nearestPlace(Double.NaN, 140, 20) == null, "Invalid positions must not select a place");
        var npc = world.npcs.get(0);
        world.npcs.clear();
        world.npcs.add(npc);
        check(world.nearestNPC(npc.x + 20, npc.y, 20) == npc, "NPC range should include 20 units");
        check(world.nearestNPC(npc.x + 20.1, npc.y, 20) == null, "NPCs beyond 20 should not be selected");
    }

    private static void testGameAndGuide(Path previews) throws Exception {
        GamePanel game = new GamePanel();
        game.setSize(1500, 950);
        ((AnnouncementPanel) field(game, "announcementPanel")).getActionMap().get("close").actionPerformed(null);
        var world = (CampusWorld) field(game, "world");
        var library = world.places.stream().filter(p -> p.name.equals("Library")).findFirst().orElseThrow();
        var player = (Player) field(game, "player");
        Point2D spot = findLibraryApproach(world, library);
        check(spot.distance(library.x, library.y) > 40, "Test must approach far from the question mark");
        player.x = spot.getX();
        player.y = spot.getY();
        press(game, KeyEvent.VK_Q);
        invoke(game, "tick");
        check(field(game, "dialog") == library, "Q near the real wall must open the library");
        check(library.discovered, "Interacting at a wall must discover the place");
        PlaceInfoPanel guide = (PlaceInfoPanel) field(game, "placeInfoPanel");
        layout(game);
        layout(game);
        JScrollPane scroll = (JScrollPane) field(guide, "scroll");
        check(scroll.getVerticalScrollBar().getMaximum() > scroll.getVerticalScrollBar().getVisibleAmount(),
                "Long building guides must have scrollable content");
        if (previews != null) snapshot(game, previews.resolve("building-guide.png"));
        Rectangle titleFrame = guide.getBounds();
        guide.getActionMap().get("page-down").actionPerformed(null);
        check(scroll.getVerticalScrollBar().getValue() > 0, "Page Down must scroll the guide");
        guide.getActionMap().get("scroll-end").actionPerformed(null);
        check(scroll.getViewport().getViewPosition().y + scroll.getViewport().getExtentSize().height
                >= scroll.getViewport().getViewSize().height - 1, "The final paragraph must be reachable");
        check(guide.getBounds().equals(titleFrame), "Scrolling must keep the page frame fixed");
        if (previews != null) snapshot(game, previews.resolve("building-guide-links.png"));
        for (int[] size : new int[][]{{1000, 700}, {1500, 950}}) {
            game.setSize(size[0], size[1]);
            layout(game);
            layout(game);
            check(scroll.getViewport().getExtentSize().width == scroll.getViewport().getViewSize().width,
                    "The reading column must wrap to the viewport width");
            check(!scroll.getHorizontalScrollBar().isVisible(), "Reading must require no sideways scrolling");
        }
        guide.showPlace(library);
        layout(game);
        check(scroll.getVerticalScrollBar().getValue() == 0, "Opening a guide must reset it to the top");
        invoke(game, "closePlaceDialog");
        var npc = world.npcs.get(0);
        npc.x = player.x + 7;
        npc.y = player.y;
        press(game, KeyEvent.VK_Q);
        invoke(game, "tick");
        check((Boolean) field(game, "chatOpen"), "Nearby NPCs must not be masked by the building wall");
        invoke(game, "closeChat");
        game.stop();
        testLinks();
    }

    private static void testLinks() throws Exception {
        class LinkedGuide extends PlaceInfoPanel {
            URI clicked;
            LinkedGuide() { super(() -> { }); }
            @Override protected void openLink(URI uri) { clicked = uri; }
        }
        LinkedGuide guide = new LinkedGuide();
        guide.setSize(1000, 700);
        guide.showPlace(new CampusWorld.Place("Links", """
                **Resources**

                [Library](https://example.org/?a=1&b=2)
                https://plain.example/path?q=1&x=2.
                www.dku.example/resource
                help@dku.example
                https://example.org/Some_(Topic)
                <script>plain text</script>
                """, 0, 0));
        layout(guide);
        var description = (JEditorPane) field(guide, "description");
        HTMLDocument document = (HTMLDocument) description.getDocument();
        List<String> addresses = new ArrayList<>();
        for (var iterator = document.getIterator(HTML.Tag.A); iterator.isValid(); iterator.next()) {
            addresses.add(iterator.getAttributes().getAttribute(HTML.Attribute.HREF).toString());
        }
        check(addresses.equals(List.of("https://example.org/?a=1&b=2",
                "https://plain.example/path?q=1&x=2", "https://www.dku.example/resource",
                "mailto:help@dku.example", "https://example.org/Some_(Topic)")),
                "Markdown, plain URLs, www and email should each produce one correct link: " + addresses);
        for (String address : addresses) {
            var event = new HyperlinkEvent(description, HyperlinkEvent.EventType.ACTIVATED, null, address);
            for (var listener : description.getHyperlinkListeners()) listener.hyperlinkUpdate(event);
            check(URI.create(address).equals(guide.clicked), "Clicking must dispatch the actual link address");
        }
        check(guide.isVisible(), "Opening a link must keep the guide open");
        check(document.getText(0, document.getLength()).contains("<script>plain text</script>"),
                "Description text must be escaped as text");
    }

    private static Point2D findLibraryApproach(CampusWorld world, CampusWorld.Place library) {
        var shape = world.buildings.stream().filter(b -> b.name.equals("Library")).findFirst().orElseThrow().shape;
        PathIterator outline = shape.getPathIterator(null, 0.2);
        double[] values = new double[6];
        double startX = 0, startY = 0, lastX = 0, lastY = 0;
        while (!outline.isDone()) {
            int kind = outline.currentSegment(values);
            if (kind == PathIterator.SEG_MOVETO) {
                startX = lastX = values[0]; startY = lastY = values[1];
            } else {
                double x = kind == PathIterator.SEG_CLOSE ? startX : values[0];
                double y = kind == PathIterator.SEG_CLOSE ? startY : values[1];
                double length = Point2D.distance(lastX, lastY, x, y);
                for (double offset : new double[]{-10, 10}) {
                    if (length == 0) continue;
                    double px = (lastX + x) / 2 + offset * (y - lastY) / length;
                    double py = (lastY + y) / 2 - offset * (x - lastX) / length;
                    if (!world.blocked(px, py, Player.RADIUS) && Point2D.distance(px, py, library.x, library.y) > 40
                            && world.nearestPlace(px, py, 20) == library && world.nearestNPC(px, py, 20) == null
                            && world.nearestCat(px, py, 16) == null) return new Point2D.Double(px, py);
                }
                lastX = x; lastY = y;
            }
            outline.next();
        }
        throw new AssertionError("No walkable wall approach found");
    }

    private static Object field(Object object, String name) throws Exception {
        Class<?> type = object instanceof PlaceInfoPanel ? PlaceInfoPanel.class : object.getClass();
        var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(object);
    }
    private static void invoke(Object object, String name) throws Exception {
        var method = object.getClass().getDeclaredMethod(name); method.setAccessible(true); method.invoke(object);
    }
    private static void press(GamePanel game, int key) {
        game.getActionMap().get(key + "_pressed").actionPerformed(null);
    }
    private static void layout(Container parent) {
        parent.doLayout();
        for (var child : parent.getComponents()) if (child instanceof Container container) layout(container);
    }
    private static void snapshot(JPanel panel, Path path) throws Exception {
        Files.createDirectories(path.toAbsolutePath().getParent());
        var image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics(); panel.printAll(graphics); graphics.dispose();
        ImageIO.write(image, "png", path.toFile());
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
