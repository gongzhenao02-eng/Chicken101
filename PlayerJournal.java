import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

/** Personal profile, independent of developer-published campus content and legacy exploration. */
final class PlayerJournal {
    static final int SCHEMA = 1;
    record Stamp(String id, Instant earned, String place, String note, boolean test) { }
    record Favorite(String target, String note) { }
    record Plan(String id, String title, LocalDate date, LocalTime start, LocalTime end, ZoneId zone,
                String location, String resource, String note, boolean done, int minutes,
                Instant created, Instant updated, boolean notified, String studySpace) {
        Plan(String id, String title, LocalDate date, LocalTime start, LocalTime end, ZoneId zone,
             String location, String resource, String note, boolean done, int minutes,
             Instant created, Instant updated, boolean notified) {
            this(id, title, date, start, end, zone, location, resource, note, done, minutes, created, updated, notified, "");
        }

        Plan {
            title = title.strip();
            if (title.isEmpty() || title.codePointCount(0,title.length()) > 80) throw new IllegalArgumentException("标题须为 1–80 个字符。");
            if ((start != null || end != null) && date == null) throw new IllegalArgumentException("填写时间时也要填写日期。");
            if (end != null && (start == null || end.isBefore(start))) throw new IllegalArgumentException("结束时间须等于或晚于开始时间。");
            if (note.length() > 1000) throw new IllegalArgumentException("备注最多 1000 个字符。");
            if (minutes != 0 && minutes != 5 && minutes != 15 && minutes != 30) throw new IllegalArgumentException("提醒可选提前 5、15 或 30 分钟。");
            if (minutes != 0 && start == null) throw new IllegalArgumentException("设置提醒需要开始日期和时间。");
            if (!studySpace.isEmpty() && (date == null || start == null || end == null || !end.isAfter(start))) {
                throw new IllegalArgumentException("预约记录需要有效的日期和起止时间。");
            }
        }
        Plan updateStatus(boolean done, boolean notified) {
            return new Plan(id,title,date,start,end,zone,location,resource,note,done,minutes,created,Instant.now(),notified,studySpace);
        }
        Plan rezone(ZoneId zone) {
            if (!studySpace.isEmpty()) return this;
            return new Plan(id,title,date,start,end,zone,location,resource,note,done,minutes,created,Instant.now(),notified);
        }
        Instant startInstant() { return date == null || start == null ? null : date.atTime(start).atZone(zone).toInstant(); }
        @Override public String toString() { return (done ? "✓ " : "○ ") + title + (date == null ? " · 无日期" : " · " + date); }
        static String newId() { return UUID.randomUUID().toString(); }
    }

    static final class Progress {
        Instant accepted;
        Instant completed;
        final Map<Integer, Instant> steps = new LinkedHashMap<>();
        final LinkedHashSet<String> clubs = new LinkedHashSet<>();
        final LinkedHashSet<String> flags = new LinkedHashSet<>();
        String club = "";
        String study = "";
        boolean test;
        int step() { return steps.size(); }
    }

    final String role;
    final Map<String, Progress> quests = new LinkedHashMap<>();
    final Map<String, Favorite> favorites = new LinkedHashMap<>();
    final Map<String, Stamp> stamps = new LinkedHashMap<>();
    final Map<String, Plan> plans = new LinkedHashMap<>();
    final LinkedHashSet<String> stampedClubs = new LinkedHashSet<>();
    String stampedInterest = "";
    ZoneId zone = ZoneId.of("Asia/Shanghai");
    int ui = 100;
    boolean reduceMotion;
    CampusDepthMode depthMode = CampusDepthMode.OBLIQUE;
    boolean welcomed;
    String tracking = "";
    String destination = "";
    String door = "";
    double x, y;
    boolean readOnly;
    String warning = "";

    PlayerJournal(String role) { this.role = role; }

    boolean award(String id, String place, boolean test) {
        Stamp existing = stamps.get(id);
        if (existing != null && (!existing.test || test)) return false;
        stamps.put(id, new Stamp(id, Instant.now(), place, "", test));
        return true;
    }

    Properties snapshot() {
        var p = new Properties();
        put(p,"schemaVersion",SCHEMA); put(p,"role",role); put(p,"zone",zone); put(p,"ui",ui);
        put(p,"reduceMotion",reduceMotion); put(p,"welcomed",welcomed); put(p,"tracking",tracking);
        put(p,"depthMode",depthMode.name());
        put(p,"stampedClubs",String.join(",",stampedClubs)); put(p,"stampedInterest",stampedInterest);
        put(p,"destination",destination); put(p,"door",door); put(p,"x",x); put(p,"y",y);
        favorites.forEach((id,f) -> put(p,"favorite."+id,f.note));
        stamps.forEach((id,s) -> {
            String key = "stamp."+id+".";
            put(p,key+"earned",s.earned); put(p,key+"place",s.place); put(p,key+"note",s.note); put(p,key+"test",s.test);
        });
        quests.forEach((id,q) -> {
            String key = "quest."+id+".";
            put(p,key+"accepted",q.accepted); put(p,key+"completed",q.completed);
            put(p,key+"clubs",String.join(",",q.clubs)); put(p,key+"flags",String.join(",",q.flags)); put(p,key+"club",q.club); put(p,key+"study",q.study); put(p,key+"test",q.test);
            q.steps.forEach((index, time) -> put(p,key+"step."+index,time));
        });
        plans.forEach((id,plan) -> {
            String key = "plan."+id+".";
            put(p,key+"title",plan.title); put(p,key+"date",plan.date); put(p,key+"start",plan.start);
            put(p,key+"end",plan.end); put(p,key+"zone",plan.zone); put(p,key+"location",plan.location);
            put(p,key+"resource",plan.resource); put(p,key+"note",plan.note); put(p,key+"done",plan.done);
            put(p,key+"minutes",plan.minutes); put(p,key+"created",plan.created); put(p,key+"updated",plan.updated);
            put(p,key+"notified",plan.notified);
            if (!plan.studySpace.isEmpty()) put(p,key+"studySpace",plan.studySpace);
        });
        return p;
    }

    static PlayerJournal restore(String role, Properties p) {
        var journal = new PlayerJournal(role);
        int version = Integer.parseInt(p.getProperty("schemaVersion","1"));
        if (version > SCHEMA) {
            journal.readOnly = true;
            journal.warning = "个人档案来自更新的游戏版本，原文件已保留。";
            return journal;
        }
        if (!p.getProperty("role", role).equals(role)) throw new IllegalArgumentException("档案身份不符。");
        safe(journal, () -> journal.zone = ZoneId.of(p.getProperty("zone","Asia/Shanghai")));
        safe(journal, () -> {
            int scale = Integer.parseInt(p.getProperty("ui","100"));
            if (scale == 100 || scale == 125 || scale == 150) journal.ui = scale;
        });
        journal.reduceMotion = bool(p,"reduceMotion");
        safe(journal, () -> journal.depthMode = CampusDepthMode.valueOf(p.getProperty("depthMode",journal.depthMode.name())));
        journal.welcomed = bool(p,"welcomed");
        journal.tracking = get(p,"tracking");
        journal.destination = get(p,"destination");
        for (String club : get(p,"stampedClubs").split(",")) if (!club.isBlank()) journal.stampedClubs.add(club);
        journal.stampedInterest = get(p,"stampedInterest");
        journal.door = get(p,"door");
        safe(journal, () -> {
            journal.x = Double.parseDouble(p.getProperty("x","0"));
            journal.y = Double.parseDouble(p.getProperty("y","0"));
        });
        for (String key : p.stringPropertyNames().stream().sorted().toList()) {
            if (key.startsWith("favorite.")) {
                String id = key.substring(9);
                journal.favorites.put(id,new Favorite(id, get(p,key)));
            } else if (key.startsWith("stamp.") && key.endsWith(".earned")) {
                safe(journal, () -> {
                    String id = key.substring(6,key.length()-7), prefix = "stamp."+id+".";
                    journal.stamps.put(id, new Stamp(id, Instant.parse(get(p,key)), get(p,prefix+"place"),
                            get(p,prefix+"note"), bool(p,prefix+"test")));
                });
            } else if (key.startsWith("quest.") && key.endsWith(".accepted")) {
                safe(journal, () -> {
                    String id = key.substring(6,key.length()-9), prefix = "quest."+id+".";
                    var q = new Progress();
                    q.accepted = Instant.parse(get(p,key));
                    q.completed = optional(get(p,prefix+"completed"),Instant::parse);
                    for (int i = 0; p.containsKey(prefix+"step."+i); i++) {
                        int step = i;
                        safe(journal, () -> q.steps.put(step, Instant.parse(get(p,prefix+"step."+step))));
                        if (!q.steps.containsKey(i)) break;
                    }
                    for (String club : get(p,prefix+"clubs").split(",")) if (!club.isBlank()) q.clubs.add(club);
                    for (String flag : get(p,prefix+"flags").split(",")) if (!flag.isBlank()) q.flags.add(flag);
                    q.club = get(p,prefix+"club"); q.study = get(p,prefix+"study"); q.test = bool(p,prefix+"test");
                    journal.quests.put(id,q);
                });
            } else if (key.startsWith("plan.") && key.endsWith(".title")) {
                safe(journal, () -> {
                    String id = key.substring(5,key.length()-6), k = "plan."+id+".";
                    var plan = new Plan(id,get(p,key),optional(get(p,k+"date"),LocalDate::parse),
                            optional(get(p,k+"start"),LocalTime::parse),optional(get(p,k+"end"),LocalTime::parse),
                            ZoneId.of(p.getProperty(k+"zone",journal.zone.toString())),get(p,k+"location"),get(p,k+"resource"),
                            get(p,k+"note"),bool(p,k+"done"),Integer.parseInt(p.getProperty(k+"minutes","0")),
                            Instant.parse(get(p,k+"created")),Instant.parse(get(p,k+"updated")),bool(p,k+"notified"),get(p,k+"studySpace"));
                    journal.plans.put(id,plan);
                });
            }
        }
        return journal;
    }

    private static void safe(PlayerJournal journal, Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException | java.time.DateTimeException error) { journal.warning = "个人档案的个别字段无法读取，已保留其余内容。"; }
    }

    private static <T> T optional(String value, java.util.function.Function<String,T> read) {
        return value.isEmpty() ? null : read.apply(value);
    }

    private static String get(Properties p, String key) { return p.getProperty(key,""); }
    private static boolean bool(Properties p, String key) { return Boolean.parseBoolean(get(p,key)); }
    private static void put(Properties p, String key, Object value) { if (value != null) p.setProperty(key,value.toString()); }
}
