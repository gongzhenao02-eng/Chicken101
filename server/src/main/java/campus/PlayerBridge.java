package campus;

import static campus.Store.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/player")
class PlayerBridge {
    private final Store s;
    private final Landmarks catalog;
    private final ObjectMapper mapper;
    private final BCryptPasswordEncoder hash;
    PlayerBridge(Store s,Landmarks catalog,ObjectMapper mapper,BCryptPasswordEncoder hash){
        this.s=s;this.catalog=catalog;this.mapper=mapper;this.hash=hash;
    }
    // Independent display labels. A session ID or login cookie never leaves its transport.
    static final Map<String,Visit> visits=new ConcurrentHashMap<>();
    record Visit(String label,String username,long epoch,long time,String kind) implements HttpSessionBindingListener {
        public void valueUnbound(HttpSessionBindingEvent event){visits.remove(label);}
    }
    static void register(HttpSession session,String username,long epoch,String kind){
        var v=new Visit(UUID.randomUUID().toString(),username,epoch,System.currentTimeMillis(),kind);
        session.setAttribute("campusVisit",v);
        visits.put(v.label(),v);
    }
    private long user(Authentication a){
        var p=s.who(a);s.login(p);return p.id();
    }
    private long revision(long uid){
        return s.db.queryForObject("select import_revision from account where id=? for update",Long.class,uid);
    }
    static long bump(Store s,long uid){
        s.db.update("update account set import_revision=import_revision+1 where id=?",uid);
        return s.db.queryForObject("select import_revision from account where id=?",Long.class,uid);
    }
    static void put(Store s,long uid,String key,String value,long rev,boolean removed){
        s.db.update("merge into player_item(account_id,item_key,item_value,revision,removed) key(account_id,item_key) values(?,?,?,?,?)",
            uid,key,value,rev,removed);
    }
    @GetMapping
    Map<String,Object> state(Authentication a,HttpSession session){
        long uid=user(a);
        var v=(Visit)session.getAttribute("campusVisit");
        var devices=visits.values().stream().filter(x->x.username().equals(a.getName())&&Objects.equals(x.epoch(),session.getAttribute("session_epoch")))
          .map(x->Map.of("current",x.equals(v),"kind",x.kind(),"since",x.time())).toList();
        return Map.of("account",uid,"revision",s.db.queryForObject("select import_revision from account where id=?",Long.class,uid),
          "sessions",devices,"bindings",s.db.queryForList("select player from player_binding where account_id=? and active",uid),
          "items",s.db.queryForList("select item_key,item_value,revision from player_item where account_id=? and not removed",uid),
          "batches",s.db.queryForList("select batch,player,revision,source_version,created_at,undone from player_batch where account_id=? order by revision desc",uid));
    }
    @PostMapping("/other-sessions")
    @Transactional
    void others(Authentication a,HttpSession session){
        long uid=user(a);
        s.db.update("update account set session_epoch=session_epoch+1 where id=?",uid);
        long epoch=s.db.queryForObject("select session_epoch from account where id=?",Long.class,uid);
        session.setAttribute("session_epoch",epoch);
        register(session,a.getName(),epoch,"current");
    }
    @GetMapping("/export")
    Map<String,Object> export(Authentication a,HttpSession session){
        long uid=user(a);
        var out=new LinkedHashMap<>(state(a,session));
        out.put("profile",s.one("select nickname,bio,show_bio,ui_language,character_key,home from account where id=?",uid));
        for(String table:List.of("bookmark","subscription","event_save","engagement","notice_read"))
            out.put(table,s.db.queryForList("select * from "+table+" where account_id=?",uid));
        out.put("entries",s.db.queryForList("select id,body from entry where author_id=?",uid));
        return out;
    }
    record Link(long target,String player,String proof){}
    private void owner(long uid,long target,String player,String proof,boolean bind){
        if(uid!=target)throw error(403,"Account changed");
        if(player==null||!player.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")||proof==null||!proof.matches("[a-f0-9]{64}"))
            throw error(400,"Invalid player");
        var rows=s.db.queryForList("select * from player_binding where player=? for update",player);
        if(rows.isEmpty()&&bind){
            s.db.update("insert into player_binding values(?,?,?,true)",player,uid,hash.encode(proof));
            return;
        }
        if(rows.isEmpty()||id(rows.get(0),"account_id")!=uid||!hash.matches(proof,(String)rows.get(0).get("proof_hash")))
            throw error(403,"Profile unavailable");
        if(bind)s.db.update("update player_binding set active=true where player=?",player);
        else if(!Boolean.TRUE.equals(rows.get(0).get("active")))throw error(403,"Unlinked");
    }
    @PostMapping("/bind") @Transactional
    void bind(Authentication a,@RequestBody Link l){
        long uid=user(a);revision(uid);owner(uid,l.target(),l.player(),l.proof(),true);
    }
    @PostMapping("/unlink") @Transactional
    void unlink(Authentication a,@RequestBody Link l){
        long uid=user(a);
        if(l.target()!=uid)throw error(403,"Account changed");
        if(s.db.update("update player_binding set active=false where player=? and account_id=? and active",l.player(),uid)!=1)
            throw error(404,"Not linked");
        bump(s,uid);
    }
    record Item(String key,String value,String choice){}
    record Batch(long target,String player,String proof,int sourceVersion,long revision,String batch,List<Item> items){}
    record Change(String key,String before,boolean absent,boolean wasRemoved,String after){}
    record Edit(long target,long revision,String key,String value,boolean remove){}
    static String digest(String input) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
    }
    private Map<String,Object> read(long uid,String k){
        var rows=s.db.queryForList("select * from player_item where account_id=? and item_key=?",uid,k);
        if(!rows.isEmpty())return rows.get(0);
        if(k.startsWith("mark:")&&s.db.queryForObject("select count(*) from bookmark where account_id=? and target=?",Integer.class,uid,k.substring(5))!=0)
            return Map.of("item_value","","removed",false,"revision",0L);
        return Map.of();
    }
    private void write(long uid,String key,String value,long rev,boolean remove){
        put(s,uid,key,value,rev,remove);
        if(key.startsWith("mark:")){
            if(remove)s.db.update("delete from bookmark where account_id=? and target=?",uid,key.substring(5));
            else s.db.update("merge into bookmark(account_id,target) key(account_id,target) values(?,?)",uid,key.substring(5));
        }
    }
    @PutMapping("/item") @Transactional
    void edit(Authentication a,@RequestBody Edit e){
        long uid=user(a);
        if(uid!=e.target()||revision(uid)!=e.revision())throw error(409,"Refresh first");
        if(e.key()==null||read(uid,e.key()).isEmpty()||e.value()==null||e.value().length()>240||
            (!e.remove()&&(!e.key().startsWith("plan:")||e.value().isBlank())))throw error(400,"Invalid item");
        write(uid,e.key(),e.remove()?"":e.value(),bump(s,uid),e.remove());
    }
    @PostMapping({"/preview","/apply"}) @Transactional
    Map<String,Object> transfer(Authentication a,HttpServletRequest request,@RequestBody Batch b)throws Exception{
        boolean apply=request.getServletPath().endsWith("/apply");
        long uid=user(a),rev=revision(uid);
        owner(uid,b.target(),b.player(),b.proof(),false);
        if(b.sourceVersion()!=2||b.items()==null||b.items().size()>500||b.items().isEmpty()||
           b.batch()==null||!b.batch().matches("[a-f0-9-]{36}"))throw error(400,"Invalid batch");
        String fingerprint=digest(mapper.writeValueAsString(List.of(b.player(),b.sourceVersion(),b.revision(),b.items())));
        var old=s.db.queryForList("select fingerprint,revision,undone from player_batch where account_id=? and batch=?",uid,b.batch());
        if(!old.isEmpty()){
            if(!fingerprint.equals(old.get(0).get("fingerprint")))throw error(409,"Key reused");
            return Map.of("replayed",true,"revision",old.get(0).get("revision"),"undone",old.get(0).get("undone"));
        }
        if(rev!=b.revision())throw error(409,"Refresh preview");
        var seen=new HashSet<String>();
        var preview=new ArrayList<Object>();
        var changes=new ArrayList<Change>();
        for(var i:b.items()){
            if(i==null||i.key()==null||!seen.add(i.key())||i.key().length()>155||i.value()==null||i.value().length()>240||
                i.choice()==null||!Set.of("keep","replace","both").contains(i.choice()))throw error(400,"Invalid choice");
            String k=i.key(),value=i.value();
            boolean plan=k.matches("plan:[a-f0-9-]{36}");
            if(plan){if(value.isBlank())throw error(400,"Empty plan");}
            else if((k.startsWith("mark:")||k.startsWith("seen:"))&&value.isEmpty()){
                var dest=catalog.require(k.substring(5));
                if(!Set.of("RESOURCE","CLUB","NPC","PLACE","GATE","POINT").contains(dest.get("kind")))throw error(400,"Not importable");
            }else throw error(400,"Private or unsupported field");
            var r=read(uid,k);boolean gone=Boolean.TRUE.equals(r.get("removed"));
            String before=(String)r.getOrDefault("item_value","");
            String status=r.isEmpty()?"new":gone?"deleted":value.equals(before)?"same":"conflict";
            preview.add(Map.of("key",k,"status",status,"online",before));
            if(status.equals("same")||gone||(status.equals("conflict")&&i.choice().equals("keep")))continue;
            if(status.equals("conflict")&&i.choice().equals("both")){
                k="plan:"+UUID.nameUUIDFromBytes((b.batch()+k).getBytes(StandardCharsets.UTF_8));
                if(!read(uid,k).isEmpty())throw error(409,"Copy exists");
                before="";r=Map.of();
            }
            changes.add(new Change(k,before,r.isEmpty(),false,value));
        }
        if(apply){
            if(!changes.isEmpty())rev=bump(s,uid);
            for(var c:changes)write(uid,c.key(),c.after(),rev,false);
            s.db.update("insert into player_batch(account_id,batch,player,source_version,fingerprint,revision,changes) values(?,?,?,?,?,?,?)",
              uid,b.batch(),b.player(),b.sourceVersion(),fingerprint,rev,mapper.writeValueAsString(changes));
        }
        return Map.of("items",preview,"count",changes.size(),"revision",rev,"batch",b.batch());
    }
    record Undo(long target,String batch){}
    @PostMapping("/undo") @Transactional
    Map<String,Integer> undo(Authentication a,@RequestBody Undo u)throws Exception{
        long uid=user(a);
        if(uid!=u.target())throw error(403,"Account changed");
        revision(uid);
        var b=s.one("select revision,changes,undone from player_batch where account_id=? and batch=? for update",uid,u.batch());
        if(Boolean.TRUE.equals(b.get("undone")))return Map.of("restored",0,"preserved",0);
        var rows=mapper.readValue((String)b.get("changes"),Change[].class);
        long rev=bump(s,uid);
        int n=0;
        for(var c:rows){
            var r=read(uid,c.key());
            if(!Objects.equals(r.get("revision"),b.get("revision"))||!c.after().equals(r.get("item_value")))continue;
            if(c.absent()) {
                if(c.key().startsWith("mark:"))s.db.update("delete from bookmark where account_id=? and target=?",uid,c.key().substring(5));
                s.db.update("delete from player_item where account_id=? and item_key=?",uid,c.key());
            } else write(uid,c.key(),c.before(),rev,c.wasRemoved());
            n++;
        }
        s.db.update("update player_batch set undone=true where account_id=? and batch=?",uid,u.batch());
        return Map.of("restored",n,"preserved",rows.length-n);
    }
}
