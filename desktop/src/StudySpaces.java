import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Offline catalog. Reservation availability and changes are handled by DKU EMS. */
final class StudySpaces {
    static final String RESOURCE_ID = "study-spaces";
    static final ZoneId CAMPUS_ZONE = ZoneId.of("Asia/Shanghai");
    static final LocalDate REVIEWED = LocalDate.of(2026, 11, 29);
    static final String PERSONAL = "个人记录 · 用户自行确认";
    static final String MANAGE_ONLINE = "学校端预约请在官方 EMS 中管理。";
    static final URI RULES = SchoolResources.officialLink("https://library.dukekunshan.edu.cn/library-spaces/");
    static final URI GUIDE = SchoolResources.officialLink("https://it.dukekunshan.edu.cn/book-rooms-and-workshops-via-ems-web-app/");
    static final URI OPEN_SEATS_SOURCE = SchoolResources.officialLink("https://library.dukekunshan.edu.cn/blog/study-spaces-in-dku-library/");
    // DKU IT publishes this external vendor URL in the official reservation guide.
    static final URI EMS = URI.create("https://dukekunshan.emscloudservice.com/web/BrowseForSpace.aspx");

    enum Use {
        QUIET("安静自习"), GROUP("小组讨论");
        private final String label;
        Use(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    enum Access {
        EMS("需预约"), OPEN("开放座位"), GUIDE("预约说明"), UNVERIFIED("预约规则待核实");
        private final String label;
        Access(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    record Space(String id, String title, String english, String location, Use use, Access access,
                 String description, URI source) {
        boolean matches(String query) {
            String terms = String.join(" ", title, english, location, use.toString(), access.toString(),
                    "图书馆 Library 自习空间 Study Space").toLowerCase(Locale.ROOT);
            return Arrays.stream(query.strip().toLowerCase(Locale.ROOT).split("\\s+")).allMatch(terms::contains);
        }

        String detail() {
            return location + "\n用途　" + use + "\n使用方式　" + access + "\n\n" + description;
        }
    }

    private static final List<Space> SPACES = List.of(
            new Space("lib-1124", "图书馆 1124 研讨室", "Library Study Room LIB 1124 · 1F", "图书馆一楼 · LIB 1124",
                    Use.GROUP, Access.EMS, "适合 2–4 人进行小组讨论。", RULES),
            new Space("lib-2008", "图书馆 2008 研讨室", "Library Study Room LIB 2008 · 2F", "图书馆二楼 · LIB 2008",
                    Use.GROUP, Access.EMS, "适合 4–6 人进行小组讨论。", RULES),
            new Space("lib-open-tables", "图书馆开放长桌", "Library Open Long Tables · 3F / 4F", "图书馆三、四楼 · 开放长桌",
                    Use.QUIET, Access.OPEN, "适合安静阅读和独立学习。未标记需预约且未配公共工作站的普通座位先到先用，请以现场标识为准。", OPEN_SEATS_SOURCE));

    private StudySpaces() { }

    static List<Space> find(String query, Use use) {
        return SPACES.stream().filter(space -> (use == null || space.use() == use) && space.matches(query)).toList();
    }

    static Space get(String id) {
        return SPACES.stream().filter(space -> space.id().equals(id)).findFirst().orElse(null);
    }

    static void validateTime(LocalTime start, LocalTime end) {
        if (!end.isAfter(start)) throw new IllegalArgumentException("结束时间必须晚于开始时间。");
    }

    static PlayerJournal.Plan duplicate(PlayerJournal journal, PlayerJournal.Plan candidate) {
        return journal.plans.values().stream().filter(plan -> !plan.id().equals(candidate.id())
                && plan.studySpace().equals(candidate.studySpace()) && candidate.date().equals(plan.date())
                && candidate.start().equals(plan.start()) && candidate.end().equals(plan.end())).findFirst().orElse(null);
    }

    static List<PlayerJournal.Plan> conflicts(PlayerJournal journal, PlayerJournal.Plan candidate) {
        var beginning = candidate.startInstant();
        var ending = candidate.date().atTime(candidate.end()).atZone(candidate.zone()).toInstant();
        return journal.plans.values().stream().filter(plan -> !plan.id().equals(candidate.id()) && !plan.done()
                        && plan.end() != null && plan.end().isAfter(plan.start()))
                .filter(plan -> CampusCommunityService.overlaps(beginning, ending, plan.startInstant(),
                        plan.date().atTime(plan.end()).atZone(plan.zone()).toInstant())).toList();
    }
}
