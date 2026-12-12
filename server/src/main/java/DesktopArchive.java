import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Collectors;

final class DesktopArchive {
    record Snapshot(List<CampusCommunityData.Schedule> schedules, List<CampusCommunityData.Post> posts,
                    List<UUID> favoriteIds) {
        static final Snapshot EMPTY = new Snapshot(List.of(), List.of());

        Snapshot(List<CampusCommunityData.Schedule> schedules, List<CampusCommunityData.Post> posts) {
            this(schedules, posts, List.of());
        }

        Snapshot {
            schedules = List.copyOf(schedules);
            posts = List.copyOf(posts);
            favoriteIds = List.copyOf(favoriteIds);
        }
    }

    static Snapshot decode(Properties properties) {
        if (!take(properties, "version").equals("1")) throw new IllegalArgumentException("Unsupported version");
        var scheduleIds = ids(take(properties, "schedules"));
        var knownSchedules = new HashSet<>(scheduleIds);
        var schedules = new ArrayList<CampusCommunityData.Schedule>();
        for (var id : scheduleIds) {
            String key = "schedule." + id + ".";
            schedules.add(new CampusCommunityData.Schedule(id, take(properties, key + "title"),
                    take(properties, key + "description"), LocalDate.parse(take(properties, key + "date")),
                    LocalTime.parse(take(properties, key + "start")), LocalTime.parse(take(properties, key + "end")),
                    take(properties, key + "location"),
                    CampusCommunityData.Category.valueOf(take(properties, key + "category"))));
        }
        var posts = new ArrayList<CampusCommunityData.Post>();
        var knownComments = new HashSet<UUID>();
        for (var id : ids(take(properties, "posts"))) {
            String key = "post." + id + ".";
            String link = take(properties, key + "scheduleId");
            UUID schedule = link.isEmpty() ? null : uuid(link);
            if (schedule != null && !knownSchedules.contains(schedule)) {
                throw new IllegalArgumentException("Missing linked schedule");
            }
            String favorite = take(properties, key + "favorite");
            if (!favorite.equals("true") && !favorite.equals("false")) {
                throw new IllegalArgumentException("Invalid favorite value");
            }
            var comments = new ArrayList<CampusCommunityData.Comment>();
            for (var commentId : ids(take(properties, key + "comments"))) {
                if (!knownComments.add(commentId)) throw new IllegalArgumentException("Duplicate comment ID");
                String commentKey = key + "comment." + commentId + ".";
                comments.add(new CampusCommunityData.Comment(commentId, take(properties, commentKey + "nickname"),
                        take(properties, commentKey + "body"), Instant.parse(take(properties, commentKey + "publishedAt"))));
            }
            posts.add(new CampusCommunityData.Post(id, take(properties, key + "title"),
                    take(properties, key + "body"), CampusCommunityData.Section.valueOf(take(properties, key + "section")),
                    take(properties, key + "nickname"), Instant.parse(take(properties, key + "publishedAt")),
                    schedule, Boolean.parseBoolean(favorite), comments));
        }
        var favoriteIds = properties.containsKey("personalFavorites")
                ? ids(take(properties, "personalFavorites")) : List.<UUID>of();
        if (!properties.isEmpty()) throw new IllegalArgumentException("Unexpected data fields");
        return new Snapshot(schedules, posts, favoriteIds);
    }

    private static String take(Properties properties, String key) {
        var value = (String) properties.remove(key);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        return value;
    }

    private static List<UUID> ids(String value) {
        if (value.isEmpty()) return List.of();
        var result = new ArrayList<UUID>();
        var seen = new HashSet<UUID>();
        for (String item : value.split(",", -1)) {
            UUID id = uuid(item);
            if (!seen.add(id)) throw new IllegalArgumentException("Duplicate ID");
            result.add(id);
        }
        return result;
    }

    private static UUID uuid(String value) {
        UUID id = UUID.fromString(value);
        if (!id.toString().equals(value)) throw new IllegalArgumentException("Invalid UUID");
        return id;
    }

}
