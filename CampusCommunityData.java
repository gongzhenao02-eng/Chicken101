import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

final class CampusCommunityData {
    private CampusCommunityData() { }

    enum Category {
        STUDY("学习"), CAMPUS("校园活动"), PERSONAL("个人事务");

        private final String label;

        Category(String label) { this.label = label; }

        @Override public String toString() { return label; }
    }

    enum Section {
        DISCUSSION("校园讨论"), STUDY("课程与学习"), EVENTS("活动发布"),
        TEAM("组队互助"), LIFE("生活交流");

        private final String label;

        Section(String label) { this.label = label; }

        @Override public String toString() { return label; }
    }

    record Schedule(UUID id, String title, String description, LocalDate date,
                    LocalTime start, LocalTime end, String location, Category category) {
        Schedule {
            Objects.requireNonNull(id);
            title = required(title, "日程标题");
            Objects.requireNonNull(description);
            Objects.requireNonNull(date);
            Objects.requireNonNull(start);
            Objects.requireNonNull(end);
            Objects.requireNonNull(location);
            Objects.requireNonNull(category);
            if (!end.isAfter(start)) throw new IllegalArgumentException("结束时间必须晚于开始时间。");
        }

        String timeRange() { return start + "–" + end; }
    }

    record Comment(UUID id, String nickname, String body, Instant publishedAt) {
        Comment {
            Objects.requireNonNull(id);
            nickname = required(nickname, "昵称");
            body = required(body, "评论内容");
            Objects.requireNonNull(publishedAt);
        }
    }

    record Post(UUID id, String title, String body, Section section, String nickname,
                Instant publishedAt, UUID scheduleId, boolean favorite, List<Comment> comments) {
        Post {
            Objects.requireNonNull(id);
            title = required(title, "帖子标题");
            body = required(body, "帖子正文");
            Objects.requireNonNull(section);
            nickname = required(nickname, "昵称");
            Objects.requireNonNull(publishedAt);
            comments = List.copyOf(comments);
            if (scheduleId != null && section != Section.EVENTS) {
                throw new IllegalArgumentException("只有「活动发布」分区可以关联日程。");
            }
        }

        Post withSchedule(UUID scheduleId) {
            return new Post(id, title, body, section, nickname, publishedAt, scheduleId, favorite, comments);
        }

        Post withComments(List<Comment> comments) {
            return new Post(id, title, body, section, nickname, publishedAt, scheduleId, favorite, comments);
        }

        Post withFavorite(boolean favorite) {
            return new Post(id, title, body, section, nickname, publishedAt, scheduleId, favorite, comments);
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + "不能为空。");
        return value.strip();
    }
}
