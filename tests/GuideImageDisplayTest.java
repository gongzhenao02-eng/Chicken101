import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Checks location cards and the rendered gallery from an isolated, offline JAR. */
public class GuideImageDisplayTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-guide-images-").toString());
        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyLocationCards(args.length > 0 ? Path.of(args[0]) : null);
                verifyGalleryControls();
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        });
        System.out.println("PASS: all 26 location cards, 17 decoded photographs, 9 game map illustrations, "
                + "offline rendering, captions, pagination, missing-image recovery, and release on close");
    }

    private static void verifyLocationCards(Path previewDirectory) throws Exception {
        var game = new GamePanel();
        var world = (CampusWorld) field(game, "world");
        var card = (PlaceInfoPanel) field(game, "placeInfoPanel");
        var gallery = (GuidePhotoGallery) field(card, "photo");
        var description = (JEditorPane) field(card, "description");
        var scroll = (JScrollPane) field(card, "scroll");
        var caption = (JLabel) field(gallery, "counter");
        ((AnnouncementPanel) field(game, "announcementPanel")).getActionMap().get("close").actionPerformed(null);
        var show = GamePanel.class.getDeclaredMethod("openPlaceDialog", CampusWorld.Place.class);
        show.setAccessible(true);
        int photos = 0;
        int maps = 0;
        try {
            for (var place : world.places) {
                var guide = CampusGuide.entry(place);
                check(guide != null && !guide.summary().isBlank(), "Missing campus guide for " + place.name);
                show.invoke(game, place);
                awaitPhoto(gallery);
                if (place.name.equals("Library")) {
                    var entrances = (javax.swing.JComboBox<?>)field(card,"entrance");
                    check(entrances.getItemCount()>=2,"Library has a selectable multi-door map");
                    entrances.setSelectedIndex(1);
                    check((Integer) field(field(card,"sketch"),"selected")==1,"Door list changes the map marker");
                }
                check(description.getText().contains("href=\"" + guide.source() + "\""),
                        "Official link must be visible for " + place.name);
                if (place.imagePaths.isEmpty()) {
                    maps++;
                    check(caption.getText().contains("地图示意"), "An illustration must be identified for " + place.name);
                } else {
                    photos++;
                    check(!guide.caption().isBlank() && caption.getText().equals(guide.caption()),
                            "Photograph must have a caption for " + place.name);
                }
                var image = (BufferedImage) field(gallery, "image");
                check(image != null && Math.max(image.getWidth(), image.getHeight()) <= 1000,
                        "The image must load at bounded size for " + place.name);
                for (int[] size : new int[][]{{1000, 700}, {1500, 950}}) {
                    game.setSize(size[0], size[1]);
                    layout(game);
                    layout(game);
                    check(gallery.isVisible() && gallery.getWidth() > 0 && caption.getHeight() > 0
                                    && scroll.getViewport().getViewRect().intersects(gallery.getBounds()),
                            "The image and caption must be laid out for " + place.name);
                    check(hasPaintedImage(gallery, caption.getY() - 4), "Image was not painted for " + place.name);
                }
                if (previewDirectory != null) {
                    String name=place.name.replaceAll("[^A-Za-z0-9_-]+","-");
                    snapshot(game, previewDirectory.resolve("locations").resolve(name+".png"));
                }
                card.getActionMap().get("close-place").actionPerformed(null);
                check(field(gallery, "image") == null && !gallery.isVisible(), "Media must be released on close");
            }
            check(photos == 17 && maps == 9, "Expected all 26 campus locations, got " + photos + " photos and " + maps + " maps");
        } finally {
            game.stop();
        }
    }

    private static void verifyGalleryControls() throws Exception {
        var gallery = new GuidePhotoGallery();
        var caption = (JLabel) field(gallery, "counter");
        var previous = (JButton) field(gallery, "previous");
        var next = (JButton) field(gallery, "next");
        gallery.setPhotos(List.of("images/library.png", "images/guide-image-test-missing.png",
                "images/academic-building.png"), false, "校园实景");
        for (int page = 1; page <= 3; page++) {
            awaitPhoto(gallery);
            gallery.setSize(480, gallery.heightFor(480));
            gallery.doLayout();
            check(caption.getText().contains(page + " / 3"), "Gallery must show current page");
            check(previous.isVisible() && next.isVisible() && !caption.getBounds().intersects(previous.getBounds())
                    && !caption.getBounds().intersects(next.getBounds()), "Navigation controls must leave room for the caption");
            check(new Rectangle(0, 0, gallery.getWidth(), gallery.getHeight()).contains(next.getBounds()),
                    "The next image control must remain within the gallery");
            check(previous.isEnabled() == (page > 1) && next.isEnabled() == (page < 3),
                    "Navigation must honor the first and last images");
            if (page == 2) {
                check(caption.getText().contains("图片暂不可用"), "Missing images must show a recoverable message");
            } else {
                check(hasPaintedImage(gallery, caption.getY() - 4), "Photograph must paint above the controls");
            }
            if (next.isEnabled()) next.doClick(0);
        }
        previous.doClick(0);
        check(caption.getText().contains("2 / 3"), "Previous image button must navigate back");
    }

    static void awaitPhoto(GuidePhotoGallery gallery) {
        if (!gallery.loading()) return;
        var loop = java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
        var timer = new javax.swing.Timer(10, e -> {
            if (!gallery.loading() || System.nanoTime() > deadline) loop.exit();
        });
        timer.start();
        try { loop.enter(); } finally { timer.stop(); }
        check(!gallery.loading(), "Timed out waiting for the gallery");
    }

    private static boolean hasPaintedImage(GuidePhotoGallery gallery, int photoHeight) {
        if (photoHeight <= 0) return false;
        var canvas = new BufferedImage(gallery.getWidth(), gallery.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        gallery.printAll(g);
        g.dispose();
        int coloredPixels = 0;
        for (int y = 0; y < photoHeight; y += 4) {
            for (int x = 0; x < canvas.getWidth(); x += 4) {
                if ((canvas.getRGB(x, y) >>> 24) > 0) coloredPixels++;
            }
        }
        canvas.flush();
        return coloredPixels > 80;
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component component : parent.getComponents()) {
            if (component instanceof Container child) layout(child);
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void snapshot(GamePanel game, Path path) throws Exception {
        Files.createDirectories(path.toAbsolutePath().getParent());
        var image = new BufferedImage(game.getWidth(), game.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        game.printAll(g);
        g.dispose();
        ImageIO.write(image, "png", path.toFile());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
