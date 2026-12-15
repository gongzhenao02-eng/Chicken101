package campus;
import static campus.Store.*;
import static campus.Landmarks.*;
import java.util.*;
import java.time.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;

@RestController
@RequestMapping("/api")
class Registration {
    final Store s;
    final Landmarks catalog;
    Registration(Store s,Landmarks c){this.s=s;catalog=c;}

    // Use the same predicate for lists, details, calendars and reminders.
    static String visible(Person p){
        return p.dev()?"true":"(not e.members_only or exists(select 1 from member m where m.channel_id=e.channel_id and not m.removed and m.account_id="+p.id()+"))";
    }
    static void check(Store s, Person p, long eid){
        s.one("select id from campus_event e where id=? and "+visible(p),eid);
    }
    static void configure(Store s,Person p,long eid,Map<String,Object> b,Map<String,Object> old,String url){
        var fields=new HashMap<String,Object>();
        if(old!=null)fields.putAll(old);
        fields.putAll(b);
        Long channel=Objects.toString(fields.get("channel_id"),"").isBlank()?null:number(fields,"channel_id");
        boolean members=Boolean.TRUE.equals(fields.get("members_only"));
        if(old!=null&&(!Objects.equals(old.get("channel_id"),channel)||!Objects.equals(old.get("members_only"),members)))
            throw error(409,"不能更换已发布的受众");
        if(channel!=null){
            var a=s.channel(channel,p,true);
            s.active(a);s.owner(a,p);
            if(!members&&!(boolean)s.one("select public_read from channel where id=?",channel).get("public_read"))
                throw error(403,"成员频道不能发布公开活动");
        }else if(members)throw error(400,"请选择频道");
        var mode=field(fields,"mode_name",12,false);
        if(mode.isBlank()||(!b.containsKey("mode_name")&&!"LIMITED".equals(mode)))mode=url.isEmpty()?"DROPIN":"EXTERNAL";
        boolean limited="LIMITED".equals(mode);
        if(!Set.of("LIMITED","DROPIN","EXTERNAL").contains(mode)||url.isEmpty()==mode.equals("EXTERNAL"))throw error(400,"请选择一种报名方式");
        int cap=0;
        if(limited){
            long n=number(fields,"capacity");
            if(n<1||n>10000)throw error(400,"名额须为 1–10000");
            cap=(int)n;
        }
        boolean wait=limited&&Boolean.TRUE.equals(fields.get("waitlist"));
        if(old!=null){
            if((boolean)old.get("cancelled"))throw error(409,"已取消");
            if(count(s,eid,"IN")>cap || (!wait&&count(s,eid,"WAIT")>0))
                throw error(409,"不能移除已确认名额或待补队列");
        }
        s.db.update("""
            update campus_event set channel_id=?,members_only=?,mode_name=?,capacity=?,waitlist=?,intro_zh=?,intro_en=?,
            contact=?,access_note=?,online_url=? where id=?
            """,channel,members,mode,limited?cap:null,wait,field(fields,"intro_zh",1600,false),field(fields,"intro_en",1600,false),
                field(fields,"contact",250,false),field(fields,"access_note",300,false),url(fields,"online_url"),eid);
        var photo=field(b,"cover",4200000,false);
        if(!photo.isEmpty()){
            var img=Images.read(photo);
            s.db.update("merge into event_art key(event_id) values(?,?,?,?,?)",eid,field(b,"caption",200,true),
                field(b,"license",200,true),img.type(),img.bytes());
        }
        if(Boolean.TRUE.equals(b.get("cancelled"))){
            s.db.update("update enrolment set state='CANCELLED' where event_id=? and state in ('IN','WAIT')",eid);
            s.db.update("delete from personal_alarm where target=?","e:"+eid);
        } else if(limited) promote(s,eid);
    }
    @GetMapping("/events/{id}/cover")
    ResponseEntity<byte[]> cover(Authentication auth,@PathVariable long id){
        check(s,s.who(auth),id);
        return image(s.one("select * from event_art where event_id=?",id));
    }
    static ResponseEntity<byte[]> image(Map<String,Object> r){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType((String)r.get("media_type"))).body((byte[])r.get("content"));
    }
    static int count(Store s,long eid,String state){
        return s.db.queryForObject("select count(*) from enrolment where event_id=? and state=?",Integer.class,eid,state);
    }
    static boolean ended(Map<String,Object> e){
        return !((OffsetDateTime)(e.get("ends_at")==null?e.get("starts_at"):e.get("ends_at"))).isAfter(OffsetDateTime.now());
    }
    // All callers hold the event row lock. Never promote after cancellation or a deadline.
    static void promote(Store s,long eid){
        var e=s.one("select * from campus_event where id=?",eid);
        if((boolean)e.get("cancelled")||ended(e)||e.get("deadline") instanceof OffsetDateTime t&&!t.isAfter(OffsetDateTime.now()))return;
        int available=(int)id(e,"capacity")-count(s,eid,"IN");
        if(available<=0)return;
        for(var row:s.db.queryForList("""
            select * from enrolment where event_id=? and state='WAIT' order by ticket,account_id
            """,eid)){
            long uid=id(row,"account_id");
            if((boolean)e.get("members_only")&&s.db.queryForObject("select count(*) from member where account_id=? and channel_id=? and not removed",Integer.class,uid,e.get("channel_id"))==0)continue;
            s.db.update("update enrolment set state='IN',confirmed_revision=? where event_id=? and account_id=?",e.get("revision"),eid,uid);
            s.db.update("merge into alert(account_id,event_id,version,kind,seen) key(account_id,event_id,version,kind) values(?,?,?,'PROMOTION',false)",uid,eid,e.get("revision"));
            if(--available==0)break;
        }
    }
    static void release(Store s,long channel,long uid,boolean removed){
        for(var e:s.db.queryForList("""
          select id from campus_event where channel_id=? and (members_only or ?) and not cancelled
          and coalesce(ends_at,starts_at)>current_timestamp order by id for update
          """,channel,removed)){
            long id=id(e,"id");
            if(s.db.update("update enrolment set state='LEFT' where account_id=? and event_id=? and state in ('IN','WAIT')",uid,id)>0)promote(s,id);
            s.db.update("delete from personal_alarm where account_id=? and target=?",uid,"e:"+id);
        }
    }
    static String state(Store s,Person p,long eid){
        return s.db.queryForObject("select coalesce(max(state),'NONE') from enrolment where event_id=? and account_id=?",String.class,eid,p.id());
    }
    @PostMapping("/events/{eid}/enrol")
    @Transactional
    Map<String,Object> enrol(Authentication auth,@PathVariable long eid,@RequestBody Map<String,Object>b){
        var p=s.who(auth);s.login(p);
        var action=field(b,"action",12,true);
        String op="seat:"+eid+":"+action;
        field(b,"clientId",36,true);
        var retry=catalog.previous(p,b,op);
        var e=s.one("select * from campus_event e where e.id=? and "+visible(p)+" for update",eid);
        if(retry!=null)return Map.of("state",state(s,p,eid),"replayed",true);
        if(number(b,"revision")!=id(e,"revision")||!"LIMITED".equals(e.get("mode_name"))||(boolean)e.get("cancelled")||ended(e))throw error(409,"请刷新活动");
        if(e.get("channel_id")!=null&&(boolean)s.one("select archived from channel where id=?",e.get("channel_id")).get("archived"))throw error(409,"已归档");
        if(e.get("channel_id")!=null&&s.db.queryForObject("select count(*) from member where channel_id=? and account_id=? and removed",Integer.class,e.get("channel_id"),p.id())>0)
            throw error(403,"请联系频道负责人");
        var state=state(s,p,eid);
        if(action.equals("leave")){
            s.db.update("update enrolment set state='LEFT' where event_id=? and account_id=?",eid,p.id());
            promote(s,eid);
        }else if(action.equals("confirm")&&Set.of("IN","WAIT").contains(state)){
            s.db.update("update enrolment set confirmed_revision=? where event_id=? and account_id=?",e.get("revision"),eid,p.id());
        }else if(action.equals("join")){
            if(e.get("deadline") instanceof OffsetDateTime t&&!t.isAfter(OffsetDateTime.now()))throw error(409,"报名截止");
            if(!Set.of("IN","WAIT").contains(state)){
                boolean full=count(s,eid,"IN")>=id(e,"capacity");
                if(full&&!(boolean)e.get("waitlist"))throw error(409,"名额已满");
                s.db.update("merge into enrolment key(event_id,account_id) values(?,?,?,next value for queue_order,?)",eid,p.id(),full?"WAIT":"IN",e.get("revision"));
            }
        }else throw error(400,"无效操作");
        catalog.remember(p,b,op,eid);
        return Map.of("state",state(s,p,eid));
    }
}
