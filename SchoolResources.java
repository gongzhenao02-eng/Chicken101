import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Offline resource directory; data and official source links are kept separately from the UI. */
public final class SchoolResources {
    private SchoolResources() { }
    public record Entry(String id, String category, String title, String summary, URI website,
                        String email, List<String> places, List<String> npcs, URI source,
                        String reviewed, String keywords) {
        public boolean matches(String query) {
            String haystack = String.join(" ", category, title, summary, email, String.join(" ",places), keywords)
                    .toLowerCase(Locale.ROOT);
            return Arrays.stream(query.strip().toLowerCase(Locale.ROOT).split("\\s+"))
                    .allMatch(haystack::contains);
        }
    }
    private static final List<Entry> ENTRIES = load();
    public static List<Entry> all() { return ENTRIES; }
    public static List<String> categories() { return ENTRIES.stream().map(Entry::category).distinct().toList(); }
    public static List<Entry> search(String query, String category, String place, String npc) {
        return ENTRIES.stream().filter(e -> category.isEmpty() || e.category().equals(category))
                .filter(e -> place.isEmpty() || e.places().contains(place))
                .filter(e -> npc.isEmpty() || e.npcs().contains(npc))
                .filter(e -> e.matches(query)).toList();
    }
    public static boolean hasPlace(String place) { return ENTRIES.stream().anyMatch(e -> e.places().contains(place)); }
    public static boolean hasNPC(String npc) { return ENTRIES.stream().anyMatch(e -> e.npcs().contains(npc)); }
    private static List<String> items(String value) {
        return value.isEmpty() ? List.of() : List.of(value.split("\\|"));
    }
    static URI officialLink(String address) {
        URI uri = URI.create(address);
        String host = uri.getHost();
        if (!"https".equals(uri.getScheme()) || host == null || !(host.endsWith(".dukekunshan.edu.cn")
                || host.equals("dukekunshan.edu.cn") || host.endsWith(".duke.edu") || host.endsWith(".dku.edu.cn"))) {
            throw new IllegalArgumentException("Invalid official resource link: " + address);
        }
        return uri;
    }
    private static List<Entry> load() {
        List<Entry> entries = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                GameAssets.open("data/campus-resources.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank() || line.startsWith("#") || line.startsWith("id\t")) continue;
                String[] columns = line.split("\t", -1);
                if (columns.length != 11) throw new IllegalArgumentException("Invalid resource row");
                entries.add(new Entry(columns[0],columns[1],columns[2],columns[3],officialLink(columns[4]),
                        columns[5],items(columns[6]),items(columns[7]),officialLink(columns[8]),columns[9],columns[10]));
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load campus resources",exception);
        }
        if (entries.isEmpty()) throw new IllegalStateException("Campus resource catalog is empty");
        return List.copyOf(entries);
    }
}
