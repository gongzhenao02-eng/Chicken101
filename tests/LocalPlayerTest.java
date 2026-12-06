import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Properties;
import java.util.UUID;

/** Verifies ownership, account persistence and the compatibility paths from the packaged desktop JAR. */
public class LocalPlayerTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-local-player-").toString());
        Path root = PlayerSession.root();
        Files.createDirectories(root);
        var local = new LocalProfiles(root);
        var password = "test-only-password";
        var a = LocalProfiles.registration("Worthy_A", "青禾玩家", password.toCharArray());
        local.checkAvailable(a);
        check(local.login(a.username(), password.toCharArray()) == null, "Validation alone registered an account");

        Properties oldMap = new Properties();
        oldMap.setProperty("x", "660");
        oldMap.setProperty("avatar", PlayableAvatar.WENCHE.id);
        try (var out = Files.newOutputStream(root.resolve("save.properties"))) { oldMap.store(out, "guest fixture"); }
        var oldJournal = new PlayerJournal("VISITOR");
        oldJournal.favorites.put("place:library", new PlayerJournal.Favorite("place:library", "游客资料"));
        try (var out = Files.newOutputStream(root.resolve("companion.properties"))) { oldJournal.snapshot().store(out, "guest fixture"); }
        check(local.hasGuestProgress(), "Valid legacy progress cannot be imported");
        byte[] guestMap = Files.readAllBytes(root.resolve("save.properties"));
        byte[] guestJournal = Files.readAllBytes(root.resolve("companion.properties"));
        char[] enrollment = password.toCharArray();
        var first = local.create(a, enrollment, PlayableAvatar.QINGHE, true);
        var b = LocalProfiles.registration("同学B", "星苒玩家", password.toCharArray());
        var second = local.create(b, password.toCharArray(), PlayableAvatar.XINGRAN, false);
        for (char value : enrollment) check(value == '\0', "Credential buffer not cleared");
        check(local.login("worthy_a", password.toCharArray()).equals(first), "Restart did not find UUID profile");
        check(local.login("同学Ｂ", password.toCharArray()).equals(second), "Unicode username did not normalize");
        check(local.login(a.username(), "wrong-password".toCharArray()) == null, "Wrong password accepted");
        try { local.checkAvailable(new LocalProfiles.Registration("worthy_a", "重复")); throw new AssertionError("Duplicate accepted"); }
        catch (IllegalArgumentException expected) { }
        check(!first.id().equals(second.id()) && first.directory().getFileName().toString().equals(first.id().toString()), "Unstable profile directory");
        Properties index = new Properties();
        try (var in = Files.newInputStream(root.resolve("players.properties"))) { index.load(in); }
        check(!index.containsValue(password) && !index.getProperty("worthy_a.salt").equals(index.getProperty("同学b.salt"))
                && !index.getProperty("worthy_a.hash").equals(index.getProperty("同学b.hash")), "Credentials were not independently salted");
        check(Arrays.equals(guestMap, Files.readAllBytes(root.resolve("save.properties")))
                && Arrays.equals(guestJournal, Files.readAllBytes(root.resolve("companion.properties"))), "Guest copy modified the original");

        var sessionA = PlayerSession.player(first);
        var sessionB = PlayerSession.player(second);
        check(Files.isRegularFile(sessionA.map()) && !Files.exists(sessionB.map()), "Blank registration accidentally copied data");
        try (var copy = new JournalStore(sessionA.journal())) {
            check(copy.load("PLAYER").favorites.containsKey("place:library"), "Guest favorites were not imported as PLAYER");
        }
        check(sessionA.role() == DeveloperAccess.Role.PLAYER && !sessionA.map().equals(PlayerSession.legacy(DeveloperAccess.Role.DEVELOPER).map()), "Player received developer identity");

        var shared = PlayerSession.legacy(DeveloperAccess.Role.VISITOR).community();
        var legacy = schedule("公开活动", 8);
        shared.saveSchedule(legacy, false);
        var post = shared.savePost(null, "校园活动", "本机共用的帖子", CampusCommunityData.Section.EVENTS, "游客", legacy.id());
        shared.toggleFavorite(post.id());
        var privateA = sessionA.community();
        var privateB = sessionB.community();
        var itemA = schedule("A 的私人计划", 9);
        var itemB = schedule("B 的私人计划", 9);
        privateA.saveSchedule(itemA, false);
        privateB.saveSchedule(itemB, false);
        privateA.toggleFavorite(post.id());
        check(privateA.schedule(legacy.id()) == null && privateB.schedule(itemA.id()) == null, "Calendar leaked across profiles");
        check(sessionA.community().posts(null, "", true).size() == 1 && sessionB.community().posts(null, "", true).isEmpty(), "Forum favorite was shared between players");
        check(privateB.posts(null, "", false).size() == 1, "Shared forum post disappeared");
        check(privateB.publishedSchedule(post).equals(legacy), "Previously published activity details were lost");
        try { privateA.savePost(null, "泄露", "私人日历", CampusCommunityData.Section.EVENTS, "A", itemA.id()); throw new AssertionError("Private event published"); }
        catch (IllegalArgumentException expected) { }
        check(sessionA.community().schedule(itemA.id()).title().equals("A 的私人计划"), "Private calendar did not persist");
        check(sessionB.community().schedule(itemB.id()).title().equals("B 的私人计划"), "Second profile did not persist");

        var badIndex = root.resolve("players.properties");
        String broken = "version=1\nwrong.id=not-a-uuid\n";
        Files.writeString(badIndex, broken);
        try { local.create(a, password.toCharArray(), PlayableAvatar.QINGHE, false); throw new AssertionError("Corrupt index overwritten"); }
        catch (IOException expected) { check(Files.readString(badIndex).equals(broken), "Corrupt index was replaced"); }
        var privateFile = first.directory().resolve("private-calendar.properties");
        Files.writeString(privateFile, "bad-data");
        check(sessionA.community().loadError() != null && Files.readString(privateFile).equals("bad-data"), "Private corruption was hidden");
        check(PlayableAvatar.find("future-avatar") == null && new Player().design() == CharacterDesign.AGNES, "Unknown avatar fallback failed");

        var fronts = new HashSet<Integer>();
        for (PlayableAvatar avatar : PlayableAvatar.values()) {
            check(GameAssets.isAvailable("images/player-selection/" + avatar.id + ".png") &&
                    GameAssets.isAvailable("images/player-selection/scale/" + avatar.id + ".png"), "Missing packaged artwork " + avatar.id);
            fronts.add(render(avatar, 0, 1, 0));
            check(render(avatar, 0, -1, 0) != render(avatar, 1, 0, .6), "Directional animation produced identical frames");
            check(render(avatar, 0, 1, .7) != render(avatar, 0, 1, 1.6), "Walking poses did not change");
        }
        check(fronts.size() == 6, "The six playable appearances are not distinct");
        System.out.println("PASS: six bundled avatars, directional movement, guest migration, separate identities and calendars, private favorites, shared activity, corruption protection");
    }

    private static int render(PlayableAvatar avatar, double x, double y, double phase) {
        var image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        g.translate(50, 83); g.scale(8, 8);
        CharacterArt.draw(g, avatar.design, x, y, phase, true, false, false);
        g.dispose();
        return Arrays.hashCode(image.getRGB(0, 0, 100, 100, null, 0, 100));
    }

    private static CampusCommunityData.Schedule schedule(String title, int hour) {
        return new CampusCommunityData.Schedule(UUID.randomUUID(), title, "", LocalDate.of(2026,12,6),
                LocalTime.of(hour,0), LocalTime.of(hour+1,0), "图书馆", CampusCommunityData.Category.STUDY);
    }

    static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
