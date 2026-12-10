import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Public entry addresses only. The destination website owns its session and access decisions. */
final class CampusChannelLinks {
    static Path path() {
        return Path.of(System.getProperty("user.home"), ".dku-explorer", "channel-links.properties");
    }

    static URI resolve(Path file, String target) throws IOException {
        if (!target.matches("directory|(?:point|club|place|npc):[a-zA-Z0-9_-]+")) {
            throw new IllegalArgumentException("校园入口无效。");
        }
        if (Files.notExists(file)) {
            URI origin = server();
            if (origin == null) return null;
            return origin.resolve(target.equals("directory") ? "/#channels" : "/#go/" + target);
        }
        Properties links = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            links.load(reader);
        }
        String path = links.getProperty(target.replace(':', '.'));
        if (path == null || path.isBlank()) return null;
        URI origin = checkedOrigin(links.getProperty("origin", ""));
        if (!path.matches("/[a-zA-Z0-9/_~.:-]*") || path.startsWith("//") || path.contains("..")) {
            throw new IllegalArgumentException("请填写同站的公开入口路径。");
        }
        return origin.resolve(path);
    }

    static URI server() {
        String configured = System.getenv("DKU_SERVER_ORIGIN");
        return configured == null || configured.isBlank() ? null : checkedOrigin(configured.strip());
    }

    private static URI checkedOrigin(String value) {
        URI origin = URI.create(value);
        boolean local = "127.0.0.1".equals(origin.getHost()) || "localhost".equals(origin.getHost());
        if (origin.getHost() == null || origin.getUserInfo() != null ||
                !("https".equals(origin.getScheme()) || local && "http".equals(origin.getScheme())) ||
                origin.getRawQuery() != null || origin.getRawFragment() != null ||
                !(origin.getPath().isEmpty() || origin.getPath().equals("/"))) {
            throw new IllegalArgumentException("请检查网站地址配置。");
        }
        return origin;
    }
}
