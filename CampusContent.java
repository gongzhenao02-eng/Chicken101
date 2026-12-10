import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Local content overrides are shared by both roles and are separate from progress. */
final class CampusContent {
    static final String DEFAULT_TITLE = "Hello DKU";
    static final String PLAYER_ID = "player";
    static final String OUTDOOR = "校园室外";

    record Position(double x, double y) {
        Position {
            if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("坐标必须是有效数字。");
        }
    }

    record Edit(String name, Position position, String text) {
        Edit(String name, Position position) { this(name, position, null); }
        Edit {
            if (text != null && (text.isBlank() || text.length() > 2400 ||
                    text.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t'))) {
                throw new IllegalArgumentException("人物文字须为 1 至 2400 字。");
            }
            if (name != null && (name.isBlank() || name.length() > 48 || name.codePoints().anyMatch(Character::isISOControl))) {
                throw new IllegalArgumentException("名称须为 1 至 48 个字符，保持为一行。");
            }
        }
    }

    record Actor(String id, String scene, String name, Position position, String defaultText) {
        Actor(String id, String scene, String name, Position position) { this(id, scene, name, position, null); }
        @Override public String toString() { return scene + "  ·  " + name; }
    }

    private final Map<String, Edit> edits = new LinkedHashMap<>();
    private String title = DEFAULT_TITLE;
    private String body = "";
    private final Properties companion = new Properties();

    Properties companion() {
        Properties copy = new Properties(); copy.putAll(companion); return copy;
    }
    void setCompanion(Properties overrides) { companion.clear(); companion.putAll(overrides); }

    String title() { return title; }
    String body() { return body; }
    Edit edit(String id) { return edits.get(id); }
    static String npc(String id) { return "npc:" + id; }
    static String club(String id) { return "club:" + id; }

    void setNotice(String title, String body) {
        String clean = title.strip();
        String message = body.strip();
        if (clean.isEmpty() || clean.length() > 72 || clean.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("公告标题须为 1 至 72 个字符，保持为一行。");
        }
        if (message.length() > 2400) throw new IllegalArgumentException("公告正文上限为 2400 字。");
        this.title = clean;
        this.body = message;
    }

    void setEdit(String id, Edit edit) {
        if (edit == null || (edit.name == null && edit.position == null && edit.text == null)) edits.remove(id);
        else edits.put(id, edit);
    }

    CampusContent copy() {
        CampusContent draft = new CampusContent();
        draft.title = title;
        draft.body = body;
        draft.edits.putAll(edits);
        draft.setCompanion(companion);
        return draft;
    }

    static Path settingsPath() {
        return Path.of(System.getProperty("user.home"), ".dku-explorer", "campus-content.properties");
    }

    static CampusContent load() {
        CampusContent result = new CampusContent();
        if (!Files.isRegularFile(settingsPath())) return result;
        Properties cache = new Properties();
        try (var reader = Files.newBufferedReader(settingsPath(), StandardCharsets.UTF_8)) {
            cache.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            return result;
        }
        try {
            result.setNotice(cache.getProperty("announcement.title", DEFAULT_TITLE),
                    cache.getProperty("announcement.body", ""));
        } catch (IllegalArgumentException ignored) {
            // A hand-edited invalid notice falls back to the bundled default.
        }
        var ids = new java.util.TreeSet<String>();
        for (String key : cache.stringPropertyNames()) {
            if (key.startsWith("companion.")) result.companion.setProperty(key.substring(10),cache.getProperty(key));
            if (key.startsWith("actor.") && key.lastIndexOf('.') > 6) ids.add(key.substring(6, key.lastIndexOf('.')));
        }
        for (String id : ids) {
            String prefix = "actor." + id + ".";
            try {
                String name = cache.getProperty(prefix + "name");
                String x = cache.getProperty(prefix + "x"), y = cache.getProperty(prefix + "y");
                Position position = x == null || y == null ? null : new Position(Double.parseDouble(x), Double.parseDouble(y));
                result.setEdit(id, new Edit(name, position, cache.getProperty(prefix + "text")));
            } catch (IllegalArgumentException ignored) {
                // Ignore a single malformed entry without dropping the other actors.
            }
        }
        return result;
    }

    void save() throws IOException {
        Path path = settingsPath();
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "campus-content-", ".tmp");
        try {
            Properties data = new Properties();
            data.setProperty("announcement.title", title);
            data.setProperty("announcement.body", body);
            for(String key:companion.stringPropertyNames()) data.setProperty("companion."+key,companion.getProperty(key));
            for (var entry : edits.entrySet()) {
                String prefix = "actor." + entry.getKey() + ".";
                var edit = entry.getValue();
                if (edit.name != null) data.setProperty(prefix + "name", edit.name);
                if (edit.text != null) data.setProperty(prefix + "text", edit.text);
                if (edit.position != null) {
                    data.setProperty(prefix + "x", Double.toString(edit.position.x));
                    data.setProperty(prefix + "y", Double.toString(edit.position.y));
                }
            }
            try (var writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                data.store(writer, "DKU Online campus content");
            }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
