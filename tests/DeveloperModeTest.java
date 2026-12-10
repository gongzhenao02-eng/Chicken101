import java.awt.Component;
import java.awt.Container;
import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class DeveloperModeTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-developer-test-").toString());
        SwingUtilities.invokeAndWait(() -> {
            verifyLogin();
            verifyContent();
        });
        System.out.println("PASS: visitor bypass, developer permission, separate saves, shared announcement, four actor categories, and collision validation");
    }

    private static void verifyLogin() {
        AtomicReference<DeveloperAccess.Role> selected = new AtomicReference<>();
        LoginPanel login = new LoginPanel(session -> selected.set(session.role()));
        component(login, "developer-entry", JButton.class).doClick(0);
        component(login, "developer-username", JTextField.class).setText("Worthy");
        var password = component(login, "developer-password", JPasswordField.class);
        password.setText("wrong!");
        component(login, "developer-login", JButton.class).doClick(0);
        check(selected.get() == null && password.getPassword().length == 0, "Reject wrong credentials and clear the field");
        String correct = System.getenv("DKU_TEST_PASSWORD");
        if (correct != null) {
            selected.set(null);
            password.setText(correct);
            component(login, "developer-login", JButton.class).doClick(0);
            check(selected.get() == DeveloperAccess.Role.DEVELOPER, "The configured developer can sign in");
        }
        component(login, "visit-as-visitor", JButton.class).doClick(0);
        check(selected.get() == DeveloperAccess.Role.VISITOR, "Visitor skips credentials");
    }

    private static void verifyContent() {
        var guest = new GamePanel(DeveloperAccess.Role.VISITOR, false);
        var developer = new GamePanel(DeveloperAccess.Role.DEVELOPER, false);
        var draft = new CampusContent();
        draft.setNotice("欢迎探索 DKU", "第一行公告\n第二行公告");
        check(guest.editorActors().isEmpty() && guest.commitCampusContent(draft) != null
                && !Files.exists(CampusContent.settingsPath()), "Guest cannot edit or save shared content");
        check(!component(guest, "developer-editor", JButton.class).isVisible(), "Guest has no editor button");
        check(component(developer, "developer-editor", JButton.class).isVisible(), "Developer has the editor button");
        var catalog = developer.editorActors();
        check(catalog.size() == 102, "Main character, 19 outdoor NPCs, 36 indoor NPCs, 46 club representatives");
        CampusWorld world = (CampusWorld) field(developer, "world");
        var outdoor = world.npcs.stream().filter(person -> person.id.equals("conference_1")).findFirst().orElseThrow();
        var outdoorPosition = outsidePosition(world, outdoor.homePosition(), outdoor.collisionShape());
        draft.setEdit(CampusContent.npc(outdoor.id), new CampusContent.Edit("校园向导", outdoorPosition, "请从东门集合。"));
        var club = world.clubRepresentatives.get(0);
        var clubPosition = outsidePosition(world, club.homePosition(), club.collision);
        draft.setEdit(CampusContent.club(club.profile.id()), new CampusContent.Edit("社团小李", clubPosition, "开放日请来社团展位。"));
        var lib = world.doors.stream().filter(door -> door.label().equals("图书馆东门")).findFirst().orElseThrow();
        var room = new BuildingInterior(lib, world.doors);
        NPC librarian = room.people.get(0);
        CampusContent.Position librarianPosition = null;
        for (int angle = 0; angle < 360 && librarianPosition == null; angle += 45) {
            var at = new CampusContent.Position(librarian.x + 6 * Math.cos(Math.toRadians(angle)),
                    librarian.y + 6 * Math.sin(Math.toRadians(angle)));
            var trial = new BuildingInterior(lib, world.doors);
            var move = new CampusContent();
            move.setEdit(CampusContent.npc(librarian.id), new CampusContent.Edit(null, at));
            if (trial.applyContent(move).isEmpty()) librarianPosition = at;
        }
        check(librarianPosition != null, "Find a safe indoor position");
        draft.setEdit(CampusContent.npc(librarian.id), new CampusContent.Edit("一楼技术支持", librarianPosition));
        var spawn = outsidePosition(world, new CampusContent.Position(Player.SPAWN_X, Player.SPAWN_Y), null);
        draft.setEdit(CampusContent.PLAYER_ID, new CampusContent.Edit("新同学", spawn));
        check(developer.commitCampusContent(draft) == null, "Validated dev changes saved");
        check(Files.isRegularFile(CampusContent.settingsPath()), "A local shared file exists");
        draft.setEdit(CampusContent.npc(outdoor.id), new CampusContent.Edit(null, new CampusContent.Position(0, 0)));
        check(developer.commitCampusContent(draft) != null, "Invalid position rejected");
        var saved = CampusContent.load();
        check(saved.edit(CampusContent.npc(outdoor.id)).position().equals(outdoorPosition), "Failing draft preserves saved file");
        var freshGuest = new GamePanel(DeveloperAccess.Role.VISITOR, true);
        var updatedWorld = (CampusWorld) field(freshGuest, "world");
        var updatedOutdoor = updatedWorld.npcs.stream().filter(npc -> npc.id.equals(outdoor.id)).findFirst().orElseThrow();
        check(updatedOutdoor.name.equals("校园向导") && Point2D.distance(updatedOutdoor.x, updatedOutdoor.y,
                outdoorPosition.x(), outdoorPosition.y()) == 0, "Guest sees renamed and relocated outdoor character");
        updatedOutdoor.reset();
        check(updatedOutdoor.x == outdoorPosition.x(), "New game keeps an edited NPC position");
        var updatedClub = updatedWorld.clubRepresentatives.get(0);
        check(updatedClub.information.description.contains("开放日请来社团展位。"), "Club card loads the saved introduction");
        var start = updatedOutdoor.dialogue.stream().filter(node -> node.id.equals("start")).findFirst().orElseThrow();
        check(start.text.equals("请从东门集合。") && !start.options.isEmpty(), "New greeting keeps original dialogue choices");
        check(updatedClub.label().equals("社团小李") && updatedClub.information.displayTitle.equals("社团小李")
                && updatedClub.y == clubPosition.y(), "Club representative label, panel, and position update together");
        var player = (Player) field(freshGuest, "player");
        check(player.name().equals("新同学") && player.x == spawn.x(), "Player name and initial spawn load");
        var notice = (AnnouncementPanel) field(freshGuest, "announcementPanel");
        check(notice.getAccessibleContext().getAccessibleDescription().equals("欢迎探索 DKU\n第一行公告\n第二行公告"),
                "Guests receive the developer's multiline notice");
        var door = updatedWorld.doors.stream().filter(d -> d.label().equals(lib.label())).findFirst().orElseThrow();
        var pad = new BuildingInterior(door, updatedWorld.doors).landing(door);
        freshGuest.restoreIndoorVisit(new GamePanel.IndoorVisit(door.label(), pad.getX(), pad.getY()));
        var active = (BuildingInterior) field(freshGuest, "interior");
        check(active.people.get(0).name.equals("一楼技术支持") && active.people.get(0).x == librarianPosition.x(),
                "Library's edited person remains in the correct building scene");
        var didSave = new java.util.concurrent.atomic.AtomicBoolean();
        var eventLoop=java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        var wait=new javax.swing.Timer(7000,e -> eventLoop.exit());
        wait.setRepeats(false);
        var editor = new ContentEditor(saved, catalog, actor -> null, developer::commitCampusContent,
                () -> { didSave.set(true); eventLoop.exit(); }, () -> { });
        ((JTextField) field(editor, "title")).setText("工作台保存测试");
        editor.focusActor(CampusContent.club(club.profile.id()));
        ((javax.swing.JTextArea) field(editor, "actorText")).setText("社团卡预览草稿");
        editor.setClubPreview((actor, edit) -> check(edit.text().equals("社团卡预览草稿")
                && !updatedClub.information.description.contains(edit.text()), "Isolated preview"));
        ((JButton) field(editor, "previewClub")).doClick(0);
        component(editor, "publish-campus-content", JButton.class).doClick(0);
        wait.start(); eventLoop.enter(); wait.stop();
        check(didSave.get() && CampusContent.load().title().equals("工作台保存测试"), "Editor Save commits changes");
        check(guest.saveGame() && developer.saveGame(), "Both users can save their progress");
        check(Files.isRegularFile(CampusContent.settingsPath().resolveSibling("save.properties"))
                && Files.isRegularFile(CampusContent.settingsPath().resolveSibling("developer-save.properties")),
                "Guest and developer progress are stored separately");
        for (var game : List.of(guest, developer, freshGuest)) game.stop();
    }

    private static CampusContent.Position outsidePosition(CampusWorld world, CampusContent.Position start, java.awt.Shape ignore) {
        for (int angle = 0; angle < 360; angle += 30) {
            double rad = Math.toRadians(angle);
            var at = new CampusContent.Position(start.x() + 11 * Math.cos(rad), start.y() + 11 * Math.sin(rad));
            if (world.canPlaceActor(at, ignore) && Point2D.distance(at.x(), at.y(), Player.SPAWN_X, Player.SPAWN_Y) >= 5) return at;
        }
        throw new AssertionError("No test position near " + start);
    }

    private static Object field(Object instance, String name) {
        try {
            Field field = instance.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(instance);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static <T extends Component> T component(Container parent, String name, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName()) && type.isInstance(child)) return type.cast(child);
            if (child instanceof Container nested) {
                T found = component(nested, name, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
