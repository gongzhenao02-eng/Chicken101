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

final class CampusCommunityRepository {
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

    private final Path file;

    CampusCommunityRepository(Path file) { this.file = file.toAbsolutePath(); }

    Path file() { return file; }

    Snapshot load() throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        } catch (NoSuchFileException missing) {
            if (Files.notExists(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return Snapshot.EMPTY;
            throw missing;
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Invalid properties data", malformed);
        }
        try {
            return decode(properties);
        } catch (IllegalArgumentException | java.time.DateTimeException malformed) {
            throw new IOException("Invalid calendar or forum data", malformed);
        }
    }

    void save(Snapshot expected, Snapshot updated) throws IOException {
        Files.createDirectories(file.getParent());
        Path lockFile = file.resolveSibling(file.getFileName() + ".lock");
        // The separate lock survives replacement of the data file.
        try (var channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Another instance is saving");
            if (!load().equals(expected)) throw new IOException("Data changed since loading");
            write(updated);
        } catch (OverlappingFileLockException busy) {
            throw new IOException("Another instance is saving", busy);
        }
    }

    private void write(Snapshot snapshot) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), "campus-community-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                encode(snapshot).store(writer, "DKU Online - Calendar and Local Forum");
            }
            try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            JournalStore.replace(temporary, file);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Snapshot decode(Properties properties) {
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

    private static Properties encode(Snapshot snapshot) {
        var properties = new Properties();
        properties.setProperty("version", "1");
        properties.setProperty("schedules", joinIds(snapshot.schedules().stream().map(CampusCommunityData.Schedule::id)));
        properties.setProperty("posts", joinIds(snapshot.posts().stream().map(CampusCommunityData.Post::id)));
        if (!snapshot.favoriteIds().isEmpty()) properties.setProperty("personalFavorites", joinIds(snapshot.favoriteIds().stream()));
        for (var schedule : snapshot.schedules()) {
            String key = "schedule." + schedule.id() + ".";
            properties.setProperty(key + "title", schedule.title());
            properties.setProperty(key + "description", schedule.description());
            properties.setProperty(key + "date", schedule.date().toString());
            properties.setProperty(key + "start", schedule.start().toString());
            properties.setProperty(key + "end", schedule.end().toString());
            properties.setProperty(key + "location", schedule.location());
            properties.setProperty(key + "category", schedule.category().name());
        }
        for (var post : snapshot.posts()) {
            String key = "post." + post.id() + ".";
            properties.setProperty(key + "title", post.title());
            properties.setProperty(key + "body", post.body());
            properties.setProperty(key + "section", post.section().name());
            properties.setProperty(key + "nickname", post.nickname());
            properties.setProperty(key + "publishedAt", post.publishedAt().toString());
            properties.setProperty(key + "scheduleId", post.scheduleId() == null ? "" : post.scheduleId().toString());
            properties.setProperty(key + "favorite", Boolean.toString(post.favorite()));
            properties.setProperty(key + "comments", joinIds(post.comments().stream().map(CampusCommunityData.Comment::id)));
            for (var comment : post.comments()) {
                String commentKey = key + "comment." + comment.id() + ".";
                properties.setProperty(commentKey + "nickname", comment.nickname());
                properties.setProperty(commentKey + "body", comment.body());
                properties.setProperty(commentKey + "publishedAt", comment.publishedAt().toString());
            }
        }
        return properties;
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

    private static String joinIds(java.util.stream.Stream<UUID> ids) {
        return ids.map(UUID::toString).collect(Collectors.joining(","));
    }
}
