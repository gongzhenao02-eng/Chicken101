import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import javax.swing.JButton;
import java.nio.file.Files;
import java.util.HashSet;
import javax.swing.SwingUtilities;

/** Checks every club is selectable from campus and opens its own information card. */
public class ClubInteractionTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-club-test-").toString());
        int expectedPosters = args.length == 0 ? -1 : Integer.parseInt(args[0]);
        var evidence = args.length < 2 ? null : Files.createDirectories(java.nio.file.Path.of(args[1]).resolve("clubs"));
        SwingUtilities.invokeAndWait(() -> {
            try {
                checkInteractions(expectedPosters,evidence);
            } catch (ReflectiveOperationException | java.io.IOException exception) {
                throw new IllegalStateException(exception);
            }
        });
        System.out.println("PASS: 46 reachable roadside stands, poster navigation where available, "
                + "original links, and unchanged discovery count");
    }

    private static void checkInteractions(int expectedPosters,java.nio.file.Path evidence) throws ReflectiveOperationException,java.io.IOException {
        GamePanel game = new GamePanel();
        CampusWorld world = (CampusWorld) field(game, "world");
        Player player = (Player) field(game, "player");
        var announcement = (AnnouncementPanel) field(game, "announcementPanel");
        announcement.getActionMap().get("close").actionPerformed(null);
        int discovered = world.discoveredCount();
        var ids = new HashSet<String>();
        int fallbackCount = 0;
        int posterCount = 0;

        for (ClubRepresentative representative : world.clubRepresentatives) {
            var profile = representative.profile;
            check(ids.add(profile.id()), "Duplicate club: " + profile.id());
            if (profile.location().equals(ClubRepresentative.CCTE_ENTRANCE)) {
                fallbackCount++;
                var entrance = world.places.stream().filter(p->p.name.equals("Community Center E")).findFirst().orElseThrow();
                check(Point2D.distance(representative.x, representative.y, entrance.x, entrance.y) <= 95,
                        "Fallback representative must stay near the CCTE entrance: " + profile.id());
            }
            for (var other : world.clubRepresentatives) {
                if (other == representative) continue;
                check(Point2D.distance(representative.x, representative.y, other.x, other.y) >= ClubStands.SPACING,
                        "Roadside stands are too close: " + profile.id() + " and " + other.profile.id());
            }
            Point2D approach = findApproach(world, representative);
            player.x = approach.getX();
            player.y = approach.getY();
            game.getActionMap().get(KeyEvent.VK_Q + "_pressed").actionPerformed(null);
            invoke(game, "handleActions");
            check(field(game, "dialog") == representative.information, "Q must open the correct club card: " + profile.id());
            var panel = (PlaceInfoPanel) field(game, "placeInfoPanel");
            check(panel.isVisible(), "The building-style information panel must be visible");
            check(representative.information.description.contains("tab=BB08J2"), "Club card must keep the original source link");
            if (profile.id().equals("heart")) {
                var details = (JButton) field(PlaceInfoPanel.class,panel,"clubStory");
                details.doClick(0);
                check(details.getText().equals("返回原对话"), "Club story opens over the conversation");
                panel.getActionMap().get("close-place").actionPerformed(null);
                check(panel.isVisible() && details.getText().equals("翻开社团手记"), "Esc restores the conversation");
            }
            GuidePhotoGallery gallery = (GuidePhotoGallery) field(PlaceInfoPanel.class, panel, "photo");
            if (!profile.posters().isEmpty()) {
                for (int i = 0; i < profile.posters().size(); i++) {
                    if (i > 0) ((JButton) field(GuidePhotoGallery.class, gallery, "next")).doClick(0);
                    GuideImageDisplayTest.awaitPhoto(gallery);
                    BufferedImage photo = (BufferedImage) field(GuidePhotoGallery.class, gallery, "image");
                    check(photo != null && Math.max(photo.getWidth(), photo.getHeight()) <= 1000,
                            "Offline announcement image must load at a bounded size: " + profile.id());
                    check((int) field(GuidePhotoGallery.class, gallery, "index") == i,
                            "Poster navigation must reach every photograph: " + profile.id());
                    posterCount++;
                }
                if (profile.posters().size() > 1) {
                    ((JButton) field(GuidePhotoGallery.class, gallery, "previous")).doClick(0);
                    check((int) field(GuidePhotoGallery.class, gallery, "index") == profile.posters().size() - 2,
                            "Previous poster should work: " + profile.id());
                }
            } else {
                check(!gallery.isVisible(), "Text-only cards should leave the gallery hidden");
            }
            if(evidence!=null){
                var story=(JButton)field(PlaceInfoPanel.class,panel,"clubStory");
                story.doClick(0);
                game.setSize(1024,720);
                layout(game);
                layout(game);
                var screen=new BufferedImage(game.getWidth(),game.getHeight(),BufferedImage.TYPE_INT_RGB);
                var graphics=screen.createGraphics();game.printAll(graphics);graphics.dispose();
                javax.imageio.ImageIO.write(screen,"png",evidence.resolve(profile.id()+".png").toFile());
                story.doClick(0);
            }
            panel.getActionMap().get("close-place").actionPerformed(null);
            check(field(GuidePhotoGallery.class, gallery, "image") == null, "Closing must release the decoded image");
            check(!panel.isVisible(), "The existing Esc binding must dismiss the club card");
        }

        if (expectedPosters >= 0) {
            check(posterCount == expectedPosters, "Expected " + expectedPosters
                    + " bundled promotional images, loaded " + posterCount);
        }
        check(ids.size() == 46 && fallbackCount > 0, "Expected the 46 reconciled club records including CCTE representatives");
        check(world.discoveredCount() == discovered, "Club interactions must not change building discovery");
        for (int index = 0; index < 17; index++) {
            String id = DialogueLibrary.profile(index).id;
            check(world.npcs.stream().anyMatch(npc -> npc.id.equals(id)), "Missing original dialogue NPC: " + id);
        }
        game.stop();
    }

    private static void layout(java.awt.Container root) {
        root.doLayout();
        for(var child:root.getComponents())if(child instanceof java.awt.Container group)layout(group);
    }

    private static Point2D findApproach(CampusWorld world, ClubRepresentative rep) {
        for (int degrees = 0; degrees < 360; degrees += 45) {
            double angle = Math.toRadians(degrees);
            double x = rep.x + 5 * Math.cos(angle);
            double y = rep.y + 5 * Math.sin(angle);
            if (!world.blocked(x, y, Player.RADIUS)
                    && world.nearestClubRepresentative(x, y, 20) == rep
                    && world.nearestNPC(x, y, 5.1) == null
                    && world.nearestCat(x, y, 5.1) == null) {
                return new Point2D.Double(x, y);
            }
        }
        throw new AssertionError("No walkable approach for " + rep.profile.id());
    }

    private static Object field(GamePanel game, String name) throws ReflectiveOperationException {
        return field(GamePanel.class, game, name);
    }

    private static Object field(Class<?> owner, Object instance, String name) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(instance);
    }

    private static void invoke(GamePanel game, String name) throws ReflectiveOperationException {
        var method = GamePanel.class.getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(game);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
