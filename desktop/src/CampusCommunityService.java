import java.io.IOException;
import java.time.LocalDate;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

final class CampusCommunityService {
    private static final Comparator<CampusCommunityData.Schedule> SCHEDULE_ORDER =
            Comparator.comparing(CampusCommunityData.Schedule::date)
                    .thenComparing(CampusCommunityData.Schedule::start)
                    .thenComparing(CampusCommunityData.Schedule::title);
    private static final Comparator<CampusCommunityData.Post> POST_ORDER =
            Comparator.comparing(CampusCommunityData.Post::publishedAt).reversed();

    static final class ScheduleConflict extends IllegalArgumentException {
        final List<CampusCommunityData.Schedule> schedules;

        ScheduleConflict(List<CampusCommunityData.Schedule> schedules) {
            super("该时间段与已有日程重叠。");
            this.schedules = schedules;
        }
    }

    private final CampusCommunityRepository repository;
    private final CampusCommunityRepository personal;
    private final String loadError;
    private volatile CampusCommunityRepository.Snapshot state;
    private volatile CampusCommunityRepository.Snapshot privateState;

    CampusCommunityService(CampusCommunityRepository repository) {
        this(repository, null);
    }

    CampusCommunityService(CampusCommunityRepository repository, CampusCommunityRepository personal) {
        this.repository = repository;
        this.personal = personal;
        String error = null;
        try {
            state = repository.load();
        } catch (IOException | SecurityException failure) {
            state = CampusCommunityRepository.Snapshot.EMPTY;
            error = "无法读取日历和论坛数据。已保留原文件，本次仅可查看。\n" + repository.file();
        }
        if (personal != null) {
            try {
                privateState = personal.load();
                if (!privateState.posts().isEmpty()) throw new IOException("Unexpected posts in private store");
            } catch (IOException | SecurityException failure) {
                privateState = CampusCommunityRepository.Snapshot.EMPTY;
                String warning = "无法读取个人日历或收藏。已保留原文件，本次仅可查看。\n" + personal.file();
                error = error == null ? warning : error + "\n" + warning;
            }
        }
        loadError = error;
    }

    boolean privateCalendar() { return personal != null; }

    private List<CampusCommunityData.Schedule> ownSchedules() {
        return (personal == null ? state : privateState).schedules();
    }

    String loadError() { return loadError; }

    boolean writable() { return loadError == null; }

    List<CampusCommunityData.Schedule> schedules() {
        return ownSchedules().stream().sorted(SCHEDULE_ORDER).toList();
    }

    List<CampusCommunityData.Schedule> schedulesOn(LocalDate date) {
        return ownSchedules().stream().filter(schedule -> schedule.date().equals(date))
                .sorted(SCHEDULE_ORDER).toList();
    }

    Map<LocalDate, Long> scheduleCounts(YearMonth month) {
        return ownSchedules().stream().filter(schedule -> YearMonth.from(schedule.date()).equals(month))
                .collect(Collectors.groupingBy(CampusCommunityData.Schedule::date, Collectors.counting()));
    }

    List<CampusCommunityData.Schedule> searchSchedules(String query) {
        String term = searchTerm(query);
        return ownSchedules().stream().filter(schedule -> matches(schedule.title(), term))
                .sorted(SCHEDULE_ORDER).toList();
    }

    CampusCommunityData.Schedule schedule(UUID id) {
        return ownSchedules().stream().filter(schedule -> schedule.id().equals(id)).findFirst().orElse(null);
    }

    CampusCommunityData.Schedule publishedSchedule(CampusCommunityData.Post post) {
        if (post.scheduleId() == null) return null;
        var shared = state;
        if (shared.posts().stream().noneMatch(p -> p.id().equals(post.id()) && post.scheduleId().equals(p.scheduleId()))) return null;
        return shared.schedules().stream().filter(s -> s.id().equals(post.scheduleId())).findFirst().orElse(null);
    }

    List<CampusCommunityData.Post> posts(CampusCommunityData.Section section, String query, boolean favoritesOnly) {
        String term = searchTerm(query);
        return state.posts().stream().map(this::withPersonalFavorite)
                .filter(post -> (section == null || post.section() == section) && (!favoritesOnly || post.favorite()))
                .filter(post -> matches(post.title(), term)).sorted(POST_ORDER).toList();
    }

    List<CampusCommunityData.Post> linkedPosts(UUID scheduleId) {
        if (personal != null) return List.of();
        return state.posts().stream().filter(post -> scheduleId.equals(post.scheduleId())).sorted(POST_ORDER).toList();
    }

    synchronized void saveSchedule(CampusCommunityData.Schedule schedule, boolean allowConflict) throws IOException {
        if (!allowConflict) {
            var conflicts = ownSchedules().stream()
                    .filter(other -> !other.id().equals(schedule.id()) && other.date().equals(schedule.date()))
                    .filter(other -> overlaps(schedule.start(), schedule.end(), other.start(), other.end()))
                    .sorted(SCHEDULE_ORDER).toList();
            if (!conflicts.isEmpty()) throw new ScheduleConflict(conflicts);
        }
        var schedules = new ArrayList<>(ownSchedules());
        schedules.removeIf(other -> other.id().equals(schedule.id()));
        schedules.add(schedule);
        saveSchedules(schedules);
    }

    synchronized void deleteSchedule(UUID id) throws IOException {
        var schedules = ownSchedules().stream().filter(schedule -> !schedule.id().equals(id)).toList();
        if (personal != null) {
            saveSchedules(schedules);
            return;
        }
        var posts = state.posts().stream().map(post -> id.equals(post.scheduleId()) ? post.withSchedule(null) : post).toList();
        commit(new CampusCommunityRepository.Snapshot(schedules, posts));
    }

    static <T extends Comparable<? super T>> boolean overlaps(T start, T end, T otherStart, T otherEnd) {
        return otherStart.compareTo(end) < 0 && start.compareTo(otherEnd) < 0;
    }

    synchronized CampusCommunityData.Post savePost(UUID id, String title, String body,
            CampusCommunityData.Section section, String nickname, UUID scheduleId) throws IOException {
        var previous = id == null ? null : requirePost(id);
        if (personal != null && scheduleId != null && (previous == null || !scheduleId.equals(previous.scheduleId()))) {
            throw new IllegalArgumentException("私人日程不能关联到共用论坛。");
        }
        if (personal == null && scheduleId != null && schedule(scheduleId) == null) {
            throw new IllegalArgumentException("关联日程已不存在，请重新选择。");
        }
        var post = new CampusCommunityData.Post(previous == null ? UUID.randomUUID() : id, title, body, section,
                nickname, previous == null ? Instant.now() : previous.publishedAt(), scheduleId,
                previous != null && previous.favorite(), previous == null ? List.of() : previous.comments());
        savePost(post);
        return withPersonalFavorite(post);
    }

    synchronized void deletePost(UUID id) throws IOException {
        var posts = state.posts().stream().filter(post -> !post.id().equals(id)).toList();
        commit(new CampusCommunityRepository.Snapshot(state.schedules(), posts));
    }

    synchronized void toggleFavorite(UUID id) throws IOException {
        var post = requirePost(id);
        if (personal != null) {
            var favorites = new ArrayList<>(privateState.favoriteIds());
            if (!favorites.remove(id)) favorites.add(id);
            commitPrivate(new CampusCommunityRepository.Snapshot(ownSchedules(), List.of(), favorites));
            return;
        }
        savePost(post.withFavorite(!post.favorite()));
    }

    synchronized void addComment(UUID postId, String nickname, String body) throws IOException {
        var post = requirePost(postId);
        var comments = new ArrayList<>(post.comments());
        comments.add(new CampusCommunityData.Comment(UUID.randomUUID(), nickname, body, Instant.now()));
        savePost(post.withComments(comments));
    }

    synchronized void deleteComment(UUID postId, UUID commentId) throws IOException {
        var post = requirePost(postId);
        var comments = post.comments().stream().filter(comment -> !comment.id().equals(commentId)).toList();
        savePost(post.withComments(comments));
    }

    private CampusCommunityData.Post requirePost(UUID id) {
        return state.posts().stream().filter(post -> post.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("帖子已不存在。"));
    }

    private void savePost(CampusCommunityData.Post post) throws IOException {
        var posts = new ArrayList<>(state.posts());
        posts.removeIf(other -> other.id().equals(post.id()));
        posts.add(0, post);
        commit(new CampusCommunityRepository.Snapshot(state.schedules(), posts));
    }

    private void commit(CampusCommunityRepository.Snapshot next) throws IOException {
        if (!writable()) throw new IOException(loadError);
        repository.save(state, next);
        state = next;
    }

    private CampusCommunityData.Post withPersonalFavorite(CampusCommunityData.Post post) {
        return personal == null ? post : post.withFavorite(privateState.favoriteIds().contains(post.id()));
    }

    private void saveSchedules(List<CampusCommunityData.Schedule> schedules) throws IOException {
        if (personal == null) commit(new CampusCommunityRepository.Snapshot(schedules, state.posts()));
        else commitPrivate(new CampusCommunityRepository.Snapshot(schedules, List.of(), privateState.favoriteIds()));
    }

    private void commitPrivate(CampusCommunityRepository.Snapshot next) throws IOException {
        if (!writable()) throw new IOException(loadError);
        personal.save(privateState, next);
        privateState = next;
    }

    private static String searchTerm(String query) { return query.strip().toLowerCase(Locale.ROOT); }

    private static boolean matches(String title, String normalizedTerm) {
        return title.toLowerCase(Locale.ROOT).contains(normalizedTerm);
    }
}
