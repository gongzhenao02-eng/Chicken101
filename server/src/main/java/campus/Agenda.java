package campus;
import static campus.Store.*;
import static campus.Landmarks.*;
import java.util.*;
import java.time.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/agenda")
class Agenda {
    final Store s;
    final Landmarks catalog;
    Agenda(Store s,Landmarks catalog){this.s=s;this.catalog=catalog;}
    Person actor(Authentication a){var p=s.who(a);s.login(p);return p;}
    @GetMapping
    Map<String,Object> agenda(Authentication auth,@RequestParam LocalDate from,@RequestParam LocalDate to){
        var p=actor(auth);long uid=p.id();
        if(!to.isAfter(from)||to.isAfter(from.plusDays(93)))throw error(400,"请选择不超过 93 天");
        var start=from.atStartOfDay(ZONE).toOffsetDateTime();
        var end=to.atStartOfDay(ZONE).toOffsetDateTime();
        var plans=s.db.queryForList("""
            select *,concat('p:',id) as target_key from private_plan where account_id=? and not removed
            and starts_at<? and ends_at>? order by starts_at,id
            """,uid,end,start);
        var events=s.db.queryForList("""
            select e.id,e.title,e.starts_at,e.ends_at,e.cancelled,e.revision,e.gate,e.gate_id,e.place,e.place_id,
            v.note,v.account_id is not null as saved,n.state,n.confirmed_revision,h.reason,concat('e:',e.id) as target_key
            from campus_event e left join event_save v on v.event_id=e.id and v.account_id=?
            left join enrolment n on n.event_id=e.id and n.account_id=?
            left join event_change h on h.event_id=e.id and h.version=e.revision
            where (v.account_id is not null or n.state in ('WAIT','IN','CANCELLED'))
            and e.starts_at<? and (e.starts_at>=? or e.ends_at>?) and
            """+Registration.visible(p)+" order by e.starts_at,e.id",uid,uid,end,start,start);
        var changes=s.db.queryForList("""
            select e.title,e.gate,x.*,h.reason from alert x join campus_event e on e.id=x.event_id
            left join event_change h on h.event_id=e.id and h.version=x.version
            where x.account_id=? and not x.seen and e.revision=x.version and
            """+Registration.visible(p)+" order by e.starts_at",uid);
        var settings=s.one("select quiet_start,quiet_end from account where id=?",uid);
        int hour=ZonedDateTime.now(ZONE).getHour();
        long a=id(settings,"quiet_start"),b=id(settings,"quiet_end");
        boolean quiet=a<b?hour>=a&&hour<b:hour>=a||hour<b && b!=a;
        var alarms=s.db.queryForList("""
            select x.*,coalesce(e.title,t.title) as title from personal_alarm x
            left join campus_event e on concat('e:',e.id)=x.target
            left join private_plan t on concat('p:',t.id)=x.target and t.account_id=x.account_id
            where x.account_id=? and not x.acknowledged and ((not t.removed and t.ends_at>current_timestamp)
            or (not e.cancelled and coalesce(e.ends_at,e.starts_at)>current_timestamp and
            """+Registration.visible(p)+")) order by fire_at",uid);
        return Map.of("plans",plans,"events",events,"changes",changes,"alarms",alarms,"settings",settings,"quiet",a!=b&&quiet,"now",now());
    }
    @PostMapping("/plan") @Transactional
    Map<String,Object> plan(Authentication auth,@RequestBody Map<String,Object> b){
        var p=actor(auth);
        field(b,"clientId",36,true);
        long key=b.get("id")==null?0:number(b,"id");
        String op="plan:"+key;
        var prev=catalog.previous(p,b,op);
        if(prev!=null)return Map.of("id",Long.valueOf(prev),"replayed",true);
        var f=time(b,"starts_at",true);var t=time(b,"ends_at",true);
        boolean day=Boolean.TRUE.equals(b.get("all_day"));
        if(!f.isBefore(t)||day&&(!f.toLocalTime().equals(LocalTime.MIDNIGHT)||!t.toLocalTime().equals(LocalTime.MIDNIGHT)))throw error(400,"请检查时段");
        String title=field(b,"title",200,true),note=field(b,"note",500,false),target=field(b,"target",120,false);
        if(!target.isEmpty())catalog.require(target);
        if(key==0)key=s.insert("insert into private_plan(account_id,title,starts_at,ends_at,all_day,note,target) values(?,?,?,?,?,?,?)",p.id(),title,f,t,day,note,target);
        else{
            boolean remove=Boolean.TRUE.equals(b.get("removed"));
            if(s.db.update("""
               update private_plan set title=?,starts_at=?,ends_at=?,all_day=?,note=?,target=?,removed=?,revision=revision+1
               where id=? and account_id=? and revision=? and not removed
               """,title,f,t,day,note,target,remove,key,p.id(),number(b,"revision"))!=1)throw error(409,"计划已更新");
            if(remove)s.db.update("delete from personal_alarm where account_id=? and target=?",p.id(),"p:"+key);
            else s.db.update("update personal_alarm set rev=next value for queue_order,seen=false,acknowledged=false,fire_at=dateadd(minute,-lead_min,cast(? as timestamp with time zone)) where account_id=? and target=?",f,p.id(),"p:"+key);
        }
        catalog.remember(p,b,op,key);
        return Map.of("id",key);
    }
    @PostMapping("/alarm") @Transactional
    void alarm(Authentication auth,@RequestBody Map<String,Object>b){
        var p=actor(auth);long uid=p.id();
        String op=field(b,"action",15,true);
        if(op.equals("quiet")){
            long a=number(b,"start"),c=number(b,"end");
            if(a<0||a>23||c<0||c>23)throw error(400,"请检查小时");
            s.db.update("update account set quiet_start=?,quiet_end=? where id=?",a,c,uid);return;
        }
        if(op.equals("read")){
            s.db.update("update alert set seen=true where account_id=? and event_id=? and version=?",uid,number(b,"event"),number(b,"revision"));return;
        }
        String key=field(b,"target",60,true);
        if(!key.matches("[ep]:[0-9]{1,16}"))throw error(400,"无效目标");
        long id=Long.parseLong(key.substring(2));
        var row=key.startsWith("p:")?s.one("select * from private_plan where id=? and account_id=? and not removed for update",id,uid):
            s.one("select * from campus_event e where not cancelled and not exists(select 1 from channel c where c.id=e.channel_id and c.archived) and id=? and "+Registration.visible(p)+" for update",id);
        if(Registration.ended(row))throw error(409,"已结束");
        if(op.equals("set")){
            if(number(b,"revision")!=id(row,"revision"))throw error(409,"请刷新");
            long lead=number(b,"minutes");
            if(lead<0||lead>10080)throw error(400,"提醒最多提前一周");
            var time=((OffsetDateTime)row.get("starts_at")).minusMinutes(lead);
            s.db.update("""
             merge into personal_alarm key(account_id,target) values(?,?,next value for queue_order,?,?,false,false)
             """,uid,key,lead,time);
        }else{
            String sql=switch(op){
                case "cancel"->"delete from personal_alarm";
                case "seen"->"update personal_alarm set seen=true";
                case "ack"->"update personal_alarm set seen=true,acknowledged=true";
                case "later"->"update personal_alarm set rev=next value for queue_order,fire_at=dateadd(minute,10,current_timestamp),seen=false";
                default->throw error(400,"无效操作");
            };
            if(s.db.update(sql+" where account_id=? and target=? and rev=?",uid,key,number(b,"rev"))!=1)throw error(409,"请刷新提醒");
        }
    }
}
