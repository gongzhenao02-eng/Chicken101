import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Source-checked location notes for the map markers. */
final class CampusGuide {
    record Entry(String name, String caption, String summary, String sourceLabel, URI source) {
        String introduction() {
            return "**校园指南**\n" + summary + "\n[" + sourceLabel + "](" + source + ")";
        }
    }

    private static final Map<String, Entry> PLACES = load();

    private CampusGuide() { }

    static Entry entry(CampusWorld.Place place) {
        return place.promotionalImages ? null : PLACES.get(place.name);
    }

    private static Map<String, Entry> load() {
        Map<String, Entry> result = new LinkedHashMap<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                GameAssets.open("data/campus-places.tsv"), StandardCharsets.UTF_8))) {
            reader.readLine();
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank()) continue;
                String[] cells = line.split("\t", -1);
                if (cells.length != 5) throw new IOException("Invalid campus guide row");
                Entry entry = new Entry(cells[0], cells[1], cells[2], cells[3], SchoolResources.officialLink(cells[4]));
                if (result.putIfAbsent(entry.name, entry) != null) throw new IOException("Duplicate campus guide: " + entry.name);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load campus guide", e);
        }
        return Map.copyOf(result);
    }
}
