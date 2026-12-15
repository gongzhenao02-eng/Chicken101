import campus.Geometry;

import java.util.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.core.type.TypeReference;
import java.security.MessageDigest;
import java.io.*;
/** Public defaults and placement masks from the isolated export, no client runtime. */
public class GameGeometry implements Geometry {
    @Override
    public List<Map<String, Object>> readDesktopArchive(String raw) throws java.io.IOException {
        var properties = new Properties();
        properties.load(new java.io.StringReader(raw));
        var snapshot = DesktopArchive.decode(properties);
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

    private final Map<String, Map<String,String>> defaults;
    private final Map<String,byte[]> masks=new HashMap<>();
    private final JsonNode data;
    private byte[] resource(String file) throws IOException {
        try (var in=GameGeometry.class.getResourceAsStream("/geometry/"+file)) {
            if(in==null)throw new IOException("Missing geometry "+file);
            return in.readAllBytes();
        }
    }
    public GameGeometry() {
        try {
            var json=new ObjectMapper();
            data=json.readTree(resource("index.json"));
            if(data.path("schemaVersion").asInt()!=1)throw new IOException("Unknown campus schema");
            try(var in=GameGeometry.class.getResourceAsStream("/entrances06.json")){
                var active=json.createArrayNode();
                for(var door:json.readTree(in).get("doors"))if(door.get("active").asBoolean())active.add(door);
                ((com.fasterxml.jackson.databind.node.ObjectNode)data).set("doors",active);
            }
            defaults=json.convertValue(data.required("defaults"),new TypeReference<>(){});
            var keys=data.required("scenes").fieldNames();
            while(keys.hasNext()){
                var id=keys.next();var scene=data.get("scenes").get(id);
                var mask=resource(id+".stand");
                if(!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(mask)).equals(scene.get("sha256").asText()))
                    throw new IOException("Invalid mask "+id);
                masks.put(id,mask);
            }
        }catch(Exception e){throw new IllegalStateException("Invalid public campus data",e);}
    }
    public Map<String,Map<String,String>> defaults(){return defaults;}
    private boolean near(JsonNode p,double x,double y,double r){
        return Math.hypot(p.path("x").asDouble()-x,p.path("y").asDouble()-y)<r;
    }
    private void invalid(String id){throw new IllegalArgumentException("站位被占用、超出场景或挡住入口："+id);}
    public void validate(Map<String,Map<String,String>> actors){
        for(var e:actors.entrySet()){
            String id=e.getKey();var v=e.getValue();var original=defaults.get(id);
            double x=Double.parseDouble(v.get("x")),y=Double.parseDouble(v.get("y"));
            if(x==Double.parseDouble(original.get("x"))&&y==Double.parseDouble(original.get("y")))continue;
            var key=data.path("actors").path(id).asText();var s=data.path("scenes").path(key);
            int w=s.path("w").asInt(),h=s.path("h").asInt();
            if(!Double.isFinite(x)||!Double.isFinite(y)||x<0||y<0||x>w-1||y>h-1)invalid(id);
            int i=(int)Math.round(y)*w+(int)Math.round(x);
            if((masks.get(key)[i/8] & 1<<(i%8))==0)invalid(id);
            if(key.equals("campus")){
                if(near(data.get("spawn"),x,y,5))invalid(id);
                for(var p:data.get("gates"))if(near(p,x,y,8))invalid(id);
            }else for(var room:s.path("rooms")){
                var a=room.path("approach").path(0);
                if(room.path("enclosed").asBoolean()&&a.size()>2&&x>=a.get(0).get(0).asDouble()&&x<=a.get(2).get(0).asDouble()
                    && y>=a.get(0).get(1).asDouble()&&y<=a.get(2).get(1).asDouble())invalid(id);
            }
            for(var d:data.get("doors")){
                if(key.equals("campus")&&near(d.get("outside"),x,y,7)
                    ||key.equals(d.get("scene").asText())&&near(d.get("inside"),x,y,7))invalid(id);
            }
            for(var a:actors.entrySet())if(!id.equals(a.getKey())&&key.equals(data.path("actors").path(a.getKey()).asText())
                    &&Math.hypot(x-Double.parseDouble(a.getValue().get("x")),y-Double.parseDouble(a.getValue().get("y")))<5.5)invalid(id);
        }
    }
}
