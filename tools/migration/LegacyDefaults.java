import java.util.*;
final class LegacyDefaults {
    private final Map<String, Map<String, String>> defaults = new TreeMap<>();

    public LegacyDefaults() {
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

}
