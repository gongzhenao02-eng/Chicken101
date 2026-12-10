import campus.Geometry;

import java.util.*;

/** Shares the actual desktop scene and collision models with the content publisher. */
public class GameGeometry implements Geometry {
    @Override
    public List<Map<String, Object>> readDesktopArchive(String raw) throws java.io.IOException {
        var properties = new Properties();
        properties.load(new java.io.StringReader(raw));
        var snapshot = CampusCommunityRepository.decode(properties);
        var records = new ArrayList<Map<String, Object>>();
        for (var schedule : snapshot.schedules()) {
            records.add(
                    Map.of(
                            "id",
                            schedule.id(),
                            "kind",
                            "SCHEDULE",
                            "title",
                            schedule.title(),
                            "body",
                            schedule.description(),
                            "date",
                            schedule.date(),
                            "start",
                            schedule.start(),
                            "end",
                            schedule.end(),
                            "location",
                            schedule.location(),
                            "category",
                            schedule.category()));
        }
        for (var post : snapshot.posts()) {
            var record = new LinkedHashMap<String, Object>();
            record.put("id", post.id());
            record.put("kind", "POST");
            record.put("title", post.title());
            record.put("body", post.body());
            record.put("author", post.nickname());
            record.put("created", post.publishedAt());
            record.put("comments", post.comments());
            record.put("favorite", post.favorite());
            record.put("scheduleId", post.scheduleId());
            record.put("section", post.section());
            records.add(record);
        }
        for (var id : snapshot.favoriteIds())
            records.add(Map.of("id", id, "kind", "FAVORITE", "title", "旧版收藏"));
        return records;
    }

    private final Map<String, Map<String, String>> defaults = new TreeMap<>();

    public GameGeometry() {
        var world = new CampusWorld();
        for (var npc : world.npcs) addNpc(npc, CampusContent.OUTDOOR);
        for (var rep : world.clubRepresentatives)
            addActor(
                    "club:" + rep.profile.id(),
                    rep.profile.label(),
                    rep.profile.summary(),
                    rep.homePosition(),
                    CampusContent.OUTDOOR);
        var seen = new HashSet<CampusWorld.Building>();
        for (var door : world.doors)
            if (seen.add(door.building())) {
                var interior = new BuildingInterior(door, world.doors);
                for (var npc : interior.people) addNpc(npc, door.building().name);
            }
        var targets = new CampusTargets(world, new CampusContent());
        for (var place : world.places) {
            var guide = CampusGuide.entry(place);
            defaults.put(
                    targets.place(place.name).id(),
                    Map.of(
                            "name",
                            place.displayTitle,
                            "summary",
                            guide == null ? "" : guide.summary(),
                            "description",
                            place.description));
        }
        for (var r : SchoolResources.all())
            defaults.put(
                    "resource:" + r.id(),
                    Map.of(
                            "name",
                            r.title(),
                            "summary",
                            r.summary(),
                            "link",
                            r.website() == null ? "" : r.website().toString()));
        for (var q : CampusQuests.DEFAULTS)
            defaults.put(
                    "quest:" + q.id(), Map.of("name", q.title(), "description", q.description()));
        defaults.put("notice:campus", Map.of("title", "校园公告", "body", "", "state", "DRAFT"));
        defaults.put("label:ask", Map.of("zh", "问这里的人", "en", "Ask here"));
        defaults.put("hint:organizer", Map.of("zh", "问组织者", "en", "Ask the organizer"));
    }

    private void addNpc(NPC npc, String scene) {
        addActor(
                "npc:" + npc.id,
                npc.originalName(),
                npc.originalGreeting,
                npc.homePosition(),
                scene);
    }

    private void addActor(
            String id, String name, String text, CampusContent.Position p, String scene) {
        defaults.put(
                id,
                Map.of(
                        "name",
                        name,
                        "text",
                        text,
                        "scene",
                        scene,
                        "x",
                        Double.toString(p.x()),
                        "y",
                        Double.toString(p.y()),
                        "link",
                        ""));
    }

    public Map<String, Map<String, String>> defaults() {
        return defaults;
    }

    public void validate(Map<String, Map<String, String>> actors) {
        var draft = new CampusContent();
        for (var a : actors.entrySet()) {
            var f = a.getValue();
            var original = defaults.get(a.getKey());
            double x = Double.parseDouble(f.get("x")), y = Double.parseDouble(f.get("y"));
            if (x != Double.parseDouble(original.get("x"))
                    || y != Double.parseDouble(original.get("y")))
                draft.setEdit(
                        a.getKey(), new CampusContent.Edit(null, new CampusContent.Position(x, y)));
        }
        var world = new CampusWorld();
        var blocked = world.applyContent(draft);
        var seen = new HashSet<CampusWorld.Building>();
        for (var door : world.doors)
            if (seen.add(door.building()))
                blocked.addAll(new BuildingInterior(door, world.doors).applyContent(draft));
        if (!blocked.isEmpty())
            throw new IllegalArgumentException("站位被占用、超出场景或挡住入口：" + blocked.get(0));
    }
}
