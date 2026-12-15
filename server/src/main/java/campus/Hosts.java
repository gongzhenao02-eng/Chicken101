package campus;

import static campus.Store.error;
import java.time.*;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/hosts")
class Hosts {
    private final Store store;
    private final Landmarks catalog;
    Hosts(Store s,Landmarks l){store=s;catalog=l;}
    record Choice(long event,long revision,String club,boolean consent){}
    @PutMapping
    @Transactional
    void consent(Authentication auth,@RequestBody Choice c){
        var user=store.who(auth);
        store.developer(user);
        catalog.require(c.club(),"CLUB");
        var event=store.one("select * from campus_event where not members_only and id=? for update",c.event());
        if(c.consent()&&store.db.queryForObject("select count(*) from club_desk where club=? and (closed or channel_id is distinct from ?)",Integer.class,c.club(),event.get("channel_id"))>0)throw error(409,"请检查组织授权");
        if(((Number)event.get("revision")).longValue()!=c.revision())throw error(409,"Changed event");
        store.db.update("delete from event_host where event_id=?",c.event());
        store.db.update("insert into event_host(event_id,event_revision,club_id,consent,editor) values(?,?,?,?,?)",
            c.event(),c.revision(),c.club(),c.consent(),user.id());
    }
    @GetMapping
    Map<String,Object> current(){
        var now=OffsetDateTime.now(ZoneId.of("Asia/Shanghai"));
        var start=now.toLocalDate().atStartOfDay().atOffset(now.getOffset());
        // Public event columns only. Editing the event invalidates the previous placement.
        var events=store.db.queryForList("""
          select e.id,e.revision,e.title,e.place_id,e.gate_id,e.starts_at,e.ends_at,e.organizer,e.participation,h.club_id,
            (select count(distinct cast(p.starts_at as date)) from event_host v join campus_event p on v.event_id=p.id
              where v.club_id=h.club_id and v.consent and not p.cancelled and p.starts_at>=? and p.starts_at<?) as recent
          from campus_event e left join event_host h on e.id=h.event_id and h.consent and h.event_revision=e.revision
          where not e.members_only and not exists(select 1 from channel c where c.id=e.channel_id and c.archived) and not e.cancelled and e.starts_at<? and coalesce(e.ends_at,e.starts_at)>?
          order by e.starts_at,e.place_id,recent,e.id
          """,start.minusDays(14),start,start.plusDays(8),now);
        return Map.of("today",start.plusDays(1),"now",now,"events",events,"hosts",select(events,now));
    }
    static List<Map<String,Object>> select(List<Map<String,Object>> rows,OffsetDateTime now){
        var clubs=new HashSet<Object>();
        var places=new HashMap<Object,Integer>();
        var selected=new ArrayList<Map<String,Object>>();
        for(var r:rows){
            Object club=r.get("club_id"),gate=r.get("gate_id");
            if(club==null||gate==null||r.get("place_id")==null||r.get("ends_at")==null)continue;
            var start=OffsetDateTime.parse(r.get("starts_at").toString());
            if(start.isAfter(now)||!OffsetDateTime.parse(r.get("ends_at").toString()).isAfter(now))continue;
            int slot=places.getOrDefault(gate,0);
            if(slot>=2||!clubs.add(club))continue;
            places.put(gate,slot+1);
            selected.add(Map.of("club",club,"gate",gate,"slot",slot,"event",r.get("id")));
            if(selected.size()==4)break;
        }
        return selected;
    }
}
