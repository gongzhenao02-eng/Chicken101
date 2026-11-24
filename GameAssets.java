import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/** Loads bundled resources first, then resources beside a source checkout or classes. */
public final class GameAssets {
    private GameAssets() { }

    public static boolean isAvailable(String name) {
        try (InputStream resource = open(name)) {
            return true;
        } catch (IOException unavailable) {
            return false;
        }
    }

    public static InputStream open(String name) throws IOException {
        String canonical = name.startsWith("assets/") ? name.substring(7) : name;
        String[] names = {canonical, "assets/" + canonical};
        for (String candidate : names) {
            InputStream resource = GameAssets.class.getResourceAsStream("/" + candidate);
            if (resource != null) return resource;
        }
        InputStream webMedia = GameAssets.class.getResourceAsStream("/static/campus-media/" + canonical);
        if (webMedia != null) return webMedia;
        Set<Path> roots = new LinkedHashSet<>();
        try {
            Path location = Path.of(GameAssets.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath();
            Path directory = Files.isDirectory(location) ? location : location.getParent();
            // Covers classes in out/, build/classes/ and a JAR in dist/.
            for (int i = 0; directory != null && i < 4; i++, directory = directory.getParent()) {
                roots.add(directory);
            }
        } catch (Exception ignored) {
            // A restricted class loader may not expose a file location.
        }
        roots.add(Path.of("").toAbsolutePath());
        for (Path root : roots) {
            for (String candidate : names) {
                Path file = root.resolve(candidate);
                if (Files.isRegularFile(file)) return Files.newInputStream(file);
            }
        }
        throw new IOException("Missing game asset: " + canonical);
    }
}
