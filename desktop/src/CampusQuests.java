import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class CampusQuests {
    static final String FIRST = "first-day";
    static final String STUDY = "study-corner";
    static final String BEYOND = "beyond-classroom";

    enum EventType { NAVIGATION_STARTED, ENTER_SCENE, DIALOGUE_TOPIC_FINISHED, RESOURCE_VIEWED, FAVORITE_ADDED,
        SEAT_USED, STAMP_COLLECTED, PLAN_ITEM_CREATED, OBSERVATION }
    enum Status { AVAILABLE, ACTIVE, COMPLETED }
    record Event(EventType type, String id) { }
    record Step(String id, String instructions, String target, EventType event, String match) { }
    record Quest(String id, String title, String description, String reward, List<Step> steps) {
        @Override public String toString() { return title; }
    }
    record Stamp(String id, String title, String hint, String location) {
        @Override public String toString() { return title; }
    }

    static final List<Quest> DEFAULTS = List.of(
        new Quest(FIRST, "第一天的校园脚步 · First Footsteps", "沿一条走得通的路认识校园。", "first-footsteps", List.of(
            new Step("welcome", "与南门保安谈谈「第一次来校园」", CampusTargets.SOUTH_GUARD, EventType.DIALOGUE_TOPIC_FINISHED, CampusTargets.SOUTH_GUARD),
            new Step("library-route", "打开全图搜索 Library，开始导航", CampusTargets.LIBRARY, EventType.NAVIGATION_STARTED, CampusTargets.LIBRARY),
            new Step("library-entry", "走过图书馆入口的自动门", CampusTargets.LIBRARY, EventType.ENTER_SCENE, "library"),
            new Step("it-guide", "与图书馆 IT 服务台对话，再读 IT 指南", CampusTargets.IT, EventType.RESOURCE_VIEWED, "resource:it-help"),
            new Step("library-favorite", "收藏一项图书馆或学习支持资源", "resource:library", EventType.FAVORITE_ADDED, "library"),
            new Step("tower", "回到室外，在地标塔观察点领取印章", CampusTargets.TOWER, EventType.OBSERVATION, "first-footsteps"))),
        new Quest(STUDY, "找到你的学习角落 · Find Your Study Corner", "在安静阅读和热烈讨论之间选一处自己的角落。", "study-explorer", List.of(
            new Step("ask-librarian", "与馆员聊聊独立学习和小组讨论", CampusTargets.LIBRARIAN, EventType.DIALOGUE_TOPIC_FINISHED, CampusTargets.LIBRARIAN),
            new Step("sit", "在图书馆的一个座位选择「坐下看看」", CampusTargets.STUDY, EventType.SEAT_USED, "seat:library-"),
            new Step("room-guide", "在小组学习区阅读空间预约资源", CampusTargets.GROUP, EventType.RESOURCE_VIEWED, "resource:room-booking"),
            new Step("project", "与创新楼的项目学生谈论协作", CampusTargets.PROJECT, EventType.DIALOGUE_TOPIC_FINISHED, CampusTargets.PROJECT),
            new Step("my-corner", "选择一个学习角落，创建「下次来这里学习」的计划", CampusTargets.STUDY, EventType.PLAN_ITEM_CREATED, "study"))),
        new Quest(BEYOND, "课堂之外 · Beyond the Classroom", "把一小时留给社团、生活服务和湖边。", "beyond-classroom", List.of(
            new Step("ask-reception", "与 CCTE 的接待志愿者聊校园活动", CampusTargets.RECEPTION, EventType.DIALOGUE_TOPIC_FINISHED, CampusTargets.RECEPTION),
            new Step("meet-clubs", "阅读三个不同社团代表的介绍", CampusTargets.CLUBS, EventType.DIALOGUE_TOPIC_FINISHED, "club:"),
            new Step("club-interest", "将其中一个社团标为感兴趣", CampusTargets.CLUBS, EventType.FAVORITE_ADDED, "club:"),
            new Step("west-services", "与 CCTW 工作人员谈生活服务，再阅读餐饮或邮件指南", CampusTargets.DINING, EventType.RESOURCE_VIEWED, "resource:mail-center"),
            new Step("lakeside", "到湖边观察点记录「课外的一小时」", CampusTargets.LAKE, EventType.OBSERVATION, "beyond-classroom"))));

    static final List<Stamp> STAMPS = List.of(
        new Stamp("first-footsteps", "初见昆杜", "第一天最后一步，在地标塔观察点领取。", CampusTargets.TOWER),
        new Stamp("study-explorer", "学习角落", "完成「找到你的学习角落」。", CampusTargets.STUDY),
        new Stamp("beyond-classroom", "课外的一小时", "完成「课堂之外」，在湖边记录。", CampusTargets.LAKE),
        new Stamp("library-visitor", "书页之间", "进入图书馆并在馆内完成一次人物对话。", CampusTargets.LIBRARY),
        new Stamp("lake-observer", "湖边停一会儿", "在湖边选择「记录风景」。", CampusTargets.LAKE),
        new Stamp("night-walk", "夜色校园", "按 N 切到游戏夜景，在湖边选择「记录夜色」。", CampusTargets.LAKE));

    private final PlayerJournal journal;
    private final Consumer<String> notice;
    private final Runnable changed;
    private final CampusTargets targets;
    List<Quest> quests = DEFAULTS;
    List<Stamp> stamps = STAMPS;
    private Set<String> disabled = Set.of();

    CampusQuests(PlayerJournal journal, CampusTargets targets, Runnable changed, Consumer<String> notice) {
        this.journal = journal; this.targets = targets; this.changed = changed; this.notice = notice;
    }

    Quest quest(String id) { return quests.stream().filter(q -> q.id.equals(id)).findFirst().orElse(null); }
    boolean enabled(Quest quest) { return !disabled.contains(quest.id()); }
    void configure(List<Quest> quests, List<Stamp> stamps, Set<String> disabled) {
        this.quests = quests; this.stamps = stamps; this.disabled = disabled;
    }

    Status status(Quest quest) {
        var q = journal.quests.get(quest.id);
        return q == null ? Status.AVAILABLE : q.completed == null ? Status.ACTIVE : Status.COMPLETED;
    }

    Step current(Quest quest) {
        var state = journal.quests.get(quest.id);
        if (state == null || state.completed != null || state.step() >= quest.steps.size()) return null;
        return quest.steps.get(state.step());
    }

    void accept(Quest quest, boolean replay) {
        if (journal.readOnly || !enabled(quest)) return;
        if (status(quest) == Status.AVAILABLE || replay && status(quest) == Status.COMPLETED) {
            var q = new PlayerJournal.Progress();
            q.accepted = Instant.now();
            journal.quests.put(quest.id,q);
        }
        if (status(quest) == Status.ACTIVE) journal.tracking = quest.id;
        changed.run();
    }

    boolean isCurrent(String questId, String step) {
        Quest quest = quest(questId);
        return quest != null && enabled(quest) && current(quest) != null && current(quest).id.equals(step);
    }

    void record(EventType type, String id) { record(new Event(type,id), false); }

    void record(Event event, boolean test) {
        if (journal.readOnly) return;
        boolean update = false;
        for (Quest quest : quests) {
            var step = enabled(quest) ? current(quest) : null;
            if (step == null) continue;
            var progress = journal.quests.get(quest.id);
            int count = progress.clubs.size(), flags = progress.flags.size();
            boolean matches = match(step, progress, event);
            if (matches || count != progress.clubs.size() || flags != progress.flags.size()) {
                update = true;
                progress.test |= test;
            }
            if (matches) {
                advance(quest, progress);
                satisfyHeld(quest, progress);
            }
        }
        if (update) changed.run();
    }

    private boolean match(Step step, PlayerJournal.Progress progress, Event event) {
        if (event.type == EventType.DIALOGUE_TOPIC_FINISHED
                && (step.id.equals("it-guide") || step.id.equals("west-services")) && event.id.equals(step.target)) {
            progress.flags.add(step.id + "-dialogue");
        }
        if (step.event != event.type) return false;
        return switch (step.id) {
            case "it-guide" -> event.id.equals(step.match) && progress.flags.contains("it-guide-dialogue");
            case "west-services" -> (event.id.equals(step.match) || event.id.equals("resource:dining"))
                    && progress.flags.contains("west-services-dialogue");
            case "room-guide" -> event.id.equals(step.match) && progress.flags.contains("room-guide-location");
            case "library-favorite" -> libraryFavorite(event.id);
            case "sit" -> event.id.startsWith(step.match);
            case "meet-clubs" -> event.id.startsWith(step.match) && progress.clubs.add(event.id) && progress.clubs.size() >= 3;
            case "club-interest" -> {
                if (!progress.clubs.contains(event.id)) yield false;
                progress.club = event.id;
                yield true;
            }
            case "my-corner" -> {
                if (!Set.of(CampusTargets.STUDY, CampusTargets.GROUP, CampusTargets.PROJECT).contains(event.id)) yield false;
                progress.study = event.id;
                yield true;
            }
            default -> event.id.equals(step.match);
        };
    }

    void reachedFacility(String id) {
        if (!isCurrent(STUDY,"room-guide") || !CampusTargets.GROUP.equals(id)) return;
        var state = journal.quests.get(STUDY);
        if (state.flags.add("room-guide-location")) changed.run();
    }

    private void satisfyHeld(Quest quest, PlayerJournal.Progress progress) {
        var step = current(quest);
        if (step == null) return;
        if (step.id.equals("library-favorite") && journal.favorites.keySet().stream().anyMatch(this::libraryFavorite)) {
            advance(quest,progress);
        } else if (step.id.equals("club-interest")) {
            for (String club : progress.clubs) {
                if (journal.favorites.containsKey(club)) {
                    progress.club = club;
                    advance(quest,progress);
                    break;
                }
            }
        } else if (step.event == EventType.OBSERVATION && journal.stamps.containsKey(step.match)) {
            advance(quest,progress);
        }
    }

    private boolean libraryFavorite(String id) {
        var resource = CampusTargets.resource(id);
        return resource != null && (resource.places().contains("Library") ||
                resource.category().equals("学习与教务"));
    }

    private void advance(Quest quest, PlayerJournal.Progress progress) {
        progress.steps.put(progress.step(),Instant.now());
        if (progress.step() != quest.steps.size()) return;
        progress.completed = Instant.now();
        Stamp stamp = stamps.stream().filter(s -> s.id.equals(quest.reward)).findFirst().orElse(null);
        if (stamp != null && journal.award(stamp.id, progress.study.isEmpty() ? stamp.location : progress.study, progress.test)
                && quest.id.equals(BEYOND)) {
            journal.stampedClubs.clear();
            journal.stampedClubs.addAll(progress.clubs);
            journal.stampedInterest = progress.club;
        }
        notice.accept("任务完成 · " + quest.title);
    }

    String topicKey(CampusTargets.Target target) {
        if (target == null) return "";
        for (Quest quest : quests) {
            if (!enabled(quest)) continue;
            for (Step step : quest.steps) {
                if (!step.target.equals(target.id())) continue;
                String key = switch (step.id) {
                    case "welcome" -> CampusTargets.SOUTH_GUARD;
                    case "it-guide" -> CampusTargets.IT;
                    case "ask-librarian" -> CampusTargets.LIBRARIAN;
                    case "project" -> CampusTargets.PROJECT;
                    case "ask-reception" -> CampusTargets.RECEPTION;
                    case "west-services" -> CampusTargets.DINING;
                    default -> "";
                };
                if (!key.isEmpty()) return key;
            }
        }
        return "";
    }

    String topic(CampusTargets.Target target) {
        return switch (topicKey(target)) {
            case CampusTargets.SOUTH_GUARD -> "第一次来校园";
            case CampusTargets.IT -> "读一读 IT 指南";
            case CampusTargets.LIBRARIAN -> "聊聊两种学习角落";
            case CampusTargets.PROJECT -> "聊聊项目协作";
            case CampusTargets.RECEPTION -> "探索课堂之外";
            case CampusTargets.DINING -> "餐饮与邮件领取";
            default -> "";
        };
    }

    String dialogue(CampusTargets.Target target) {
        String key = topicKey(target);
        String questId = switch (key) {
            case CampusTargets.SOUTH_GUARD, CampusTargets.IT -> FIRST;
            case CampusTargets.LIBRARIAN, CampusTargets.PROJECT -> STUDY;
            default -> BEYOND;
        };
        Quest quest = quest(questId);
        if (status(quest) == Status.COMPLETED) return "又见面了。已经走过的那几处地方，会留在你的校园护照里。想重走时，打开任务面板即可。";
        String introduction = switch (key) {
            case CampusTargets.SOUTH_GUARD -> "第一次来？先认一条你真正走得通的路，比记整张地图轻松。WASD 移动，Q 交谈，走过门槛就能进出；打开地图看看图书馆吧。";
            case CampusTargets.IT -> "遇到设备或校园网络问题，可以先准备设备型号和错误信息。坐在这里可以先读官方 IT 指南，线下位置和联系渠道也在里面。";
            case CampusTargets.LIBRARIAN -> "讨论用的房间和安静读书的位置各有用处。先找一个座位坐坐，再去看看游戏里的小组学习区，你就知道哪种更适合自己。";
            case CampusTargets.PROJECT -> "先把你要验证的想法写成一个问题。和伙伴交换草图，会比直接给彼此答案更容易推进。";
            case CampusTargets.RECEPTION -> "没课的一小时，也可以认识几个人。去步道边读三份社团介绍，感兴趣的那一份可以留在收藏里。";
            case CampusTargets.DINING -> "你可以先看自己的取件通知，再对照两份指南。餐饮与邮件是两项不同的服务，最新安排看学校页面。";
            default -> "";
        };
        if (status(quest) == Status.ACTIVE) {
            Step step = current(quest);
            if (step != null && !step.target.equals(target.id())) return "欢迎回来。你已经开始这段校园故事了。任务卡上的下一步是「"
                    + step.instructions + "」。";
        }
        return introduction;
    }

    String stampLocation(String id) {
        return stamps.stream().filter(s -> s.id.equals(id)).map(Stamp::location).findFirst().orElse("");
    }

    String observationHint(String point) {
        return stamps.stream().filter(stamp -> CompanionConfig.observed(stamp.id) && stamp.location.equals(point))
                .map(Stamp::title).findFirst().orElse("");
    }
}
