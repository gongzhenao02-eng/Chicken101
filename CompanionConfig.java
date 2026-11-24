import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Portable local overrides. Structural doors and the order of story steps remain fixed. */
final class CompanionConfig {
    private static final String ENTRY = "companion.properties";
    private static final int LIMIT = 64 * 1024;
    private static final String VERSION = "schemaVersion";

    record PointEdit(CampusTargets.Target original, CampusTargets.Point point) { }
    record Content(List<CampusQuests.Quest> quests, List<CampusQuests.Stamp> stamps,
                   Set<String> disabled, List<PointEdit> points) { }

    static Content validate(Properties data, CampusTargets targets, boolean routes) {
        if (!"1".equals(data.getProperty(VERSION,"1"))) throw new IllegalArgumentException("不支持的配置版本。");
        var known = new HashSet<String>();
        known.add(VERSION);
        var quests = new ArrayList<CampusQuests.Quest>();
        var stamps = new ArrayList<CampusQuests.Stamp>();
        var points = new ArrayList<PointEdit>();
        Set<String> disabled = new HashSet<>();
        for (var quest : CampusQuests.DEFAULTS) {
            String key = "quest."+quest.id()+".";
            String title = text(data,known,key+"title",quest.title(),100);
            String summary = text(data,known,key+"description",quest.description(),400);
            String enabled = text(data,known,key+"enabled","true",5);
            if (!enabled.equals("true") && !enabled.equals("false")) throw new IllegalArgumentException(key+"enabled 必须是 true 或 false。");
            if (enabled.equals("false")) disabled.add(quest.id());
            // Reward identity is fixed so renaming or re-playing can never grant a duplicate.
            var steps = new ArrayList<CampusQuests.Step>();
            for (var step : quest.steps()) {
                String id = key+"step."+step.id()+".";
                String description = text(data,known,id+"instructions",step.instructions(),300);
                String target = text(data,known,id+"target",step.target(),130);
                var original = targets.get(step.target());
                var replacement = targets.get(target);
                if (replacement == null || original == null || replacement.kind()!=original.kind()) {
                    throw new IllegalArgumentException(step.id()+" 引用了缺失或类型不匹配的目标 "+target);
                }
                if (!target.equals(step.target()) && !compatible(step,original,replacement)) {
                    throw new IllegalArgumentException(step.id()+" 的目标与此步骤事件不兼容。");
                }
                String match = switch (step.event()) {
                    case NAVIGATION_STARTED, DIALOGUE_TOPIC_FINISHED -> step.match().endsWith(":") ? step.match() : target;
                    case ENTER_SCENE -> target.equals(step.target()) ? step.match()
                            : CampusTargets.sceneId(replacement.doors().get(0).building());
                    default -> step.match();
                };
                steps.add(new CampusQuests.Step(step.id(),description,target,step.event(),match));
            }
            quests.add(new CampusQuests.Quest(quest.id(),title,summary,quest.reward(),List.copyOf(steps)));
        }

        for (var stamp : CampusQuests.STAMPS) {
            String key="stamp."+stamp.id()+".";
            String name=text(data,known,key+"title",stamp.title(),80);
            String hint=text(data,known,key+"hint",stamp.hint(),220);
            String suggested = stamp.location();
            if (stamp.id().equals("first-footsteps") || stamp.id().equals("beyond-classroom")) {
                suggested = quests.stream().filter(q -> q.reward().equals(stamp.id())).flatMap(q -> q.steps().stream())
                        .filter(step -> step.event()==CampusQuests.EventType.OBSERVATION).map(CampusQuests.Step::target)
                        .findFirst().orElse(suggested);
            }
            String location=text(data,known,key+"location",suggested,130);
            var target=targets.get(location);
            if (target==null || target.point()==null) throw new IllegalArgumentException(stamp.id()+" 缺少可定位的地点。");
            if (!location.equals(stamp.location()) && (!observed(stamp.id())
                    || target.kind()!=CampusTargets.Kind.POINT || target.id().equals(CampusTargets.CLUBS))) {
                throw new IllegalArgumentException(stamp.id()+" 的领取方式与所选观察点不兼容。");
            }
            stamps.add(new CampusQuests.Stamp(stamp.id(),name,hint,location));
        }

        for (int i=0;i<quests.size();i++) {
            var quest=quests.get(i);
            var ending=stamps.stream().filter(stamp -> stamp.id().equals(quest.reward())).findFirst().orElseThrow();
            var steps=quest.steps().stream().map(step -> step.event()==CampusQuests.EventType.OBSERVATION
                    ? new CampusQuests.Step(step.id(),step.instructions(),ending.location(),step.event(),step.match()) : step).toList();
            quests.set(i,new CampusQuests.Quest(quest.id(),quest.title(),quest.description(),quest.reward(),steps));
        }

        var outdoor=targets.world.navigationCollision();
        try (var planner=new NavigationService(targets)) {
            for (var target : targets.all()) {
                if (!editablePoint(target)) continue;
                String key="point."+target.id()+".";
                known.add(key+"x"); known.add(key+"y");
                if (!data.containsKey(key+"x") && !data.containsKey(key+"y")) continue;
                if (!data.containsKey(key+"x") || !data.containsKey(key+"y")) throw new IllegalArgumentException(target.id()+" 需要同时填写 X 和 Y。");
                var at=new CampusTargets.Point(Double.parseDouble(data.getProperty(key+"x")),Double.parseDouble(data.getProperty(key+"y")));
                var room=targets.sample(target.scene());
                Player.Collision collision=room==null?outdoor:room::blocked;
                if (!Double.isFinite(at.x())||!Double.isFinite(at.y())||collision.blocked(at.x(),at.y(),Player.RADIUS)) {
                    throw new IllegalArgumentException(target.title()+" ("+target.id()+") 的坐标不可站立。");
                }
                if (routes) {
                    var proposed=new CampusTargets.Target(target.id(),target.kind(),target.title(),target.scene(),at,target.keywords());
                    var route=planner.plan(new CampusTargets.Point(Player.SPAWN_X,Player.SPAWN_Y),null,proposed,outdoor);
                    if(!route.problem().isEmpty()) throw new IllegalArgumentException(target.title()+" ("+target.id()+") 无可达路线。");
                }
                points.add(new PointEdit(target,at));
            }
        }
        for(String key:data.stringPropertyNames()) if(!known.contains(key)) throw new IllegalArgumentException("未知配置项 "+key);
        return new Content(List.copyOf(quests),List.copyOf(stamps),Set.copyOf(disabled),List.copyOf(points));
    }

    static boolean editablePoint(CampusTargets.Target target) {
        return target.kind()==CampusTargets.Kind.POINT || target.kind()==CampusTargets.Kind.FACILITY;
    }

    static boolean observed(String id) {
        return Set.of("first-footsteps","beyond-classroom","lake-observer","night-walk").contains(id);
    }

    private static boolean compatible(CampusQuests.Step step, CampusTargets.Target original, CampusTargets.Target replacement) {
        return switch (step.id()) {
            // These are alternate approach targets for the same logical step.
            case "sit" -> replacement.id().startsWith("seat:library-");
            case "meet-clubs", "club-interest" -> replacement.kind()==CampusTargets.Kind.POINT;
            case "tower", "lakeside" -> !replacement.id().equals(CampusTargets.CLUBS);
            case "library-route", "library-entry" -> !replacement.doors().isEmpty();
            // The named service conversation must stay in the modeled scene with its real guide.
            case "welcome", "ask-librarian", "project", "ask-reception", "it-guide", "west-services" ->
                    replacement.scene().equals(original.scene());
            case "library-favorite" -> replacement.kind()==CampusTargets.Kind.RESOURCE;
            default -> false;
        };
    }

    private static String text(Properties raw,Set<String> keys,String key,String fallback,int max) {
        keys.add(key);
        String value=raw.getProperty(key,fallback).strip();
        if(value.isEmpty()||value.length()>max) throw new IllegalArgumentException(key+" 需要 1–"+max+" 字符。");
        return value;
    }

    static Properties readZip(Path file) throws IOException {
        if(Files.size(file)>LIMIT) throw new IOException("配置包超过 64 KB。");
        var result=new Properties();
        try(var zip=new ZipInputStream(Files.newInputStream(file))){
            var entry=zip.getNextEntry();
            if(entry==null||entry.isDirectory()||!ENTRY.equals(entry.getName())) throw new IOException("配置包包含未知文件。");
            byte[] data=zip.readNBytes(LIMIT+1);
            if(data.length>LIMIT) throw new IOException("解压后的配置文件过大。");
            if(zip.getNextEntry()!=null) throw new IOException("配置包包含多个文件。");
            result.load(new java.io.ByteArrayInputStream(data));
        }
        if(!"1".equals(result.getProperty(VERSION))) throw new IOException("缺少或不支持的配置版本。");
        result.remove(VERSION);
        return result;
    }

    static void writeZip(Path file, Properties data) throws IOException {
        Path target=file.toAbsolutePath();
        Path temporary=Files.createTempFile(target.getParent(),".dku-config-",".zip");
        try {
            try (var zip=new ZipOutputStream(Files.newOutputStream(temporary))) {
                zip.putNextEntry(new ZipEntry(ENTRY));
                var copy=new Properties();
                copy.putAll(data);
                copy.setProperty(VERSION,"1");
                copy.store(zip,"DKU Campus Companion configuration");
                zip.closeEntry();
            }
            JournalStore.replace(temporary,target);
        } finally { Files.deleteIfExists(temporary); }
    }
}
