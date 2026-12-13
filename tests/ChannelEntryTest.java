import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;

/** Exercise the same loopback handler the Swing client opens, from the packaged resources. */
public class ChannelEntryTest {
    private static final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--serve")) {
            System.out.println(OrbitPortal.address());
            System.in.read();
            stopPortal();
            return;
        }
        System.setProperty("user.home", Files.createTempDirectory("dku-channel-entry-").toString());
        URI portal = OrbitPortal.address();
        try {
            var page = get(portal);
            check(portal.getPath().equals("/social.html") && page.statusCode() == 200
                    && page.body().contains("id=\"starfield\"") && page.body().contains("id=\"post-editor\"")
                    && page.body().contains("问组织者"), "South Gate opens Space and Posts with online shortcuts");
            URI planet = portal.resolve("/campus/go/" + CampusTargets.SPACE);
            var empty = get(planet);
            check(empty.statusCode() == 404 && empty.body().contains("返回南门"), "Unbound entry and return");
            var config = CampusChannelLinks.path();
            Files.createDirectories(config.getParent());
            String links = "origin=https://campus.example\npoint.south-gate-space=/topics/23\nclub.heart=/topics/23\n";
            Files.writeString(config, links);
            var destination = get(planet);
            var club = get(portal.resolve("/campus/go/club:heart"));
            check(destination.statusCode() == 302 && club.statusCode() == 302
                    && destination.headers().firstValue("Location").orElseThrow().equals("https://campus.example/topics/23")
                    && destination.headers().firstValue("Location").equals(club.headers().firstValue("Location")),
                    "Planet and club share one permalink");
            Files.writeString(config, links + "place.library=//outside.example/\n");
            check(get(portal.resolve("/campus/go/place:library")).statusCode() == 503, "Invalid mapping rejected");
            check(get(portal.resolve("/campus-space.html")).body().contains("social.html?campus=1"),
                    "Earlier links return to the star map");
            System.out.println("PASS: packaged portal, empty state, same topic from two entrances, rejected invalid mapping, legacy URL");
        } finally {
            stopPortal();
        }
    }

    private static void stopPortal() throws Exception {
        var server = OrbitPortal.class.getDeclaredField("server");
        server.setAccessible(true);
        ((HttpServer) server.get(null)).stop(0);
    }

    private static HttpResponse<String> get(URI uri) throws Exception {
        return client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
