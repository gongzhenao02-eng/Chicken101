package campus;

import static campus.Store.error;
import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/entrance-review")
class EntranceReview {
    private final Store store;
    private final ObjectMapper mapper;
    private final JsonNode registry, scenes;
    private final Map<String, JsonNode> known = new LinkedHashMap<>();
    private final Map<String, byte[]> masks = new HashMap<>();

    EntranceReview(Store store, ObjectMapper mapper) throws IOException {
        this.store=store;
        this.mapper=mapper;
        try (var in=getClass().getResourceAsStream("/entrances06.json");
             var idx=getClass().getResourceAsStream("/geometry/index.json")) {
            registry=mapper.readTree(in);
            var geometry=mapper.readTree(idx);
            if (!registry.path("modelHash").equals(geometry.path("modelHash"))
                || !registry.path("base").equals(geometry.path("sourceCommit"))) throw new IOException("Stale door data");
            scenes=geometry.required("scenes");
            for (String group : List.of("doors","candidates"))
                for (var door : registry.get(group)) known.put(door.get("id").asText(),door);
            for (var it=scenes.fieldNames();it.hasNext();) {
                var id=it.next();
                try(var bin=getClass().getResourceAsStream("/geometry/"+id+".stand")) {
                    masks.put(id,bin.readAllBytes());
                }
            }
        }
    }
    private Store.Person authorize(Authentication auth) {
        var p=store.who(auth);
        store.developer(p);
        return p;
    }
    private boolean clear(String scene,double x,double y) {
        int w=scenes.get(scene).get("w").asInt(),h=scenes.get(scene).get("h").asInt();
        if(!Double.isFinite(x+y)||x<0||y<0||x>w-1||y>h-1)return false;
        int i=(int)Math.round(y)*w+(int)Math.round(x);
        return (masks.get(scene)[i>>3] & 1<<(i&7))!=0;
    }
    @GetMapping
    Map<String,Object> read(Authentication auth) {
        authorize(auth);
        var grids=new HashMap<String,Object>();
        masks.forEach((id,mask)->grids.put(id,Map.of("bits",mask,"w",scenes.get(id).get("w"),"h",scenes.get(id).get("h"))));
        return Map.of("registry",registry,"grids",grids,"history",
          store.db.queryForList("select seq, entrance_id, state, payload from entrance_review order by seq desc limit 500"),
          "heads",store.db.queryForList("select entrance_id,max(seq) as seq from entrance_review group by entrance_id"));
    }
    record Change(String requestId,String id,int revision,long prior,String scene,double x,double y,double angle,String source,String observedOn){}
    @PostMapping("/draft")
    @Transactional
    Map<String,Object> draft(Authentication auth,@RequestBody Change req) throws IOException {
        var person=authorize(auth);
        if(req.requestId()==null||!req.requestId().matches("[0-9a-fA-F-]{36}")||req.id()==null||!known.containsKey(req.id())
          ||req.prior()<0||req.source()==null||req.source().length()>600||req.observedOn()==null
          ||!req.observedOn().matches("(|[0-9]{4}-[0-9]{2}-[0-9]{2})"))throw error(400,"Invalid review");
        if(!req.observedOn().isEmpty())try { java.time.LocalDate.parse(req.observedOn()); }
        catch(java.time.DateTimeException e){throw error(400,"Invalid date");}
        var door=known.get(req.id());
        if(!door.has("sill")||!door.get("scene").asText().equals(req.scene())
          ||!Double.isFinite(req.angle())||Math.abs(req.angle())>360
          ||!(Math.hypot(req.x()-door.at("/sill/x").asDouble(),req.y()-door.at("/sill/y").asDouble())<=110))
            throw error(400,"Unlocated entrance or conflicting scene");
        // The immutable release is shared. Serialize writes across reviewers and retain both proposals.
        store.db.queryForObject("select id from entrance_review_lock where id=1 for update", Integer.class);
        var payload=mapper.writeValueAsString(req);
        var old=store.db.queryForList("select seq,state,payload from entrance_review where author=? and request_id=?",person.id(),req.requestId());
        if(!old.isEmpty()){
            if(!old.get(0).get("payload").equals(payload))throw error(409,"Review request already used");
            return old.get(0);
        }
        long prior=store.db.queryForObject("select coalesce(max(seq),0) from entrance_review where entrance_id=?",Long.class,req.id());
        double angle=Math.toRadians(req.angle());
        boolean ok=door.has("inside") && clear(req.scene(),door.at("/inside/x").asDouble(),door.at("/inside/y").asDouble());
        for(double r=3;r<=7;r+=.25)ok &= clear("campus",req.x()+r*Math.cos(angle),req.y()+r*Math.sin(angle));
        String state=prior!=req.prior() || req.revision()!=registry.get("revision").asInt()?"CONFLICT":
           !ok||req.source().isBlank()||!door.path("active").asBoolean()?"HOLD":"DRAFT";
        store.db.update("insert into entrance_review(author,entrance_id,base_revision,request_id,state,payload) values(?,?,?,?,?,?)",
            person.id(),req.id(),req.revision(),req.requestId(),state,payload);
        return store.db.queryForMap("select seq,state,payload from entrance_review where author=? and request_id=?",person.id(),req.requestId());
    }
    @PostMapping("/publish")
    void release(Authentication auth) {
        authorize(auth);
        throw error(409,"Draft only. Publication requires a reviewed registry build and replay checks.");
    }
}
