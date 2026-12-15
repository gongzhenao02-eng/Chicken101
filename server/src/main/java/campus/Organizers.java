package campus;

import static campus.Store.*;
import java.util.*;
import java.time.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;

@RestController
@RequestMapping("/api/organizations")
class Organizers {
    final Store s;
    final Landmarks catalog;
    Organizers(Store s,Landmarks c){this.s=s;catalog=c;}

    @GetMapping
    Map<String,Object> list(Authentication auth){
        var p=s.who(auth);
        var clubs=s.db.queryForList("""
            select d.club,d.closed,d.about_zh,d.about_en,d.reviewed_at,d.revision,
            d.manager=? as managing,d.successor=? as offered,
            case when c.public_read or ? or exists(select 1 from member m where m.channel_id=c.id and m.account_id=? and not m.removed)
                then c.id else null end as channel_id
            from club_desk d join channel c on c.id=d.channel_id order by d.club
            """,p.id(),p.id(),p.dev(),p.id());
        var requests=s.db.queryForList("select * from club_request where (applicant=? or ?) and stage='PENDING' order by id",p.id(),p.dev());
        return Map.of("clubs",clubs,"requests",requests);
    }
    @PostMapping("/claim") @Transactional
    Map<String,Object> claim(Authentication auth,@RequestBody Map<String,Object>b){
        var p=s.who(auth);s.login(p);
        var club=field(b,"club",100,true);catalog.require(club,"CLUB");
        long channel=number(b,"channel");
        var a=s.channel(channel,p,true);s.active(a);
        if(a.owner()!=p.id())throw error(403,"需由现任频道负责人提出申请");
        if(s.db.queryForObject("select count(*) from club_desk where club=? or channel_id=?",Integer.class,club,channel)>0)throw error(409,"已关联");
        if(s.db.queryForObject("select count(*) from club_request where stage='PENDING' and channel_id=? and club=?",Integer.class,channel,club)>0)throw error(409,"审核中");
        return Map.of("id",s.insert("insert into club_request(club,channel_id,applicant,evidence) values(?,?,?,?)",club,channel,p.id(),field(b,"evidence",400,true)));
    }
    @PostMapping("/review") @Transactional
    void review(Authentication auth,@RequestBody Map<String,Object>b){
        var p=s.who(auth);s.developer(p);
        var r=s.one("select * from club_request where id=? for update",number(b,"id"));
        if(!"PENDING".equals(r.get("stage"))||id(r,"applicant")==p.id())throw error(409,"需由其他审核人处理待办");
        long channel=id(r,"channel_id");
        var a=s.channel(channel,p,true);s.active(a);
        boolean accept=Boolean.TRUE.equals(b.get("approve"));
        if(accept){
            if(a.owner()!=id(r,"applicant"))throw error(409,"负责人已变更");
            var topic=s.one("select r.id from room r join shelf g on r.shelf_id=g.id where g.channel_id=? and r.kind='TOPIC' and not r.archived order by r.ordering,r.id",channel);
            s.db.update("insert into club_desk(club,channel_id,manager) values(?,?,?)",r.get("club"),channel,a.owner());
            if(s.db.queryForObject("select count(*) from binding where target=?",Integer.class,r.get("club"))==0)
                s.db.update("insert into binding(target,room_id) values(?,?)",r.get("club"),topic.get("id"));
        }
        s.db.update("update club_request set stage=? where id=?",accept?"APPROVED":"DECLINED",r.get("id"));
        s.log(p,channel,"CLUB_REVIEW",r.get("club").toString(),field(b,"reason",300,true));
    }
    @PostMapping("/{club}/manage") @Transactional
    void manage(Authentication auth,@PathVariable String club,@RequestBody Map<String,Object>b){
        var p=s.who(auth);s.login(p);
        var d=s.one("select * from club_desk where club=? for update",club);
        long channel=id(d,"channel_id");
        var a=s.channel(channel,p,true);s.active(a);
        String action=field(b,"action",16,true);
        if(!p.dev()&&!(action.equals("accept")?Objects.equals(d.get("successor"),p.id()):id(d,"manager")==p.id()))throw error(403,"未授权");
        if((boolean)d.get("closed")||id(d,"revision")!=number(b,"revision"))throw error(409,"请刷新资料");
        switch(action){
            case "offer","accept","recover" -> {
                if(action.equals("recover"))s.developer(p);
                long next=action.equals("accept")?p.id():number(b,"account");
                if(next==id(d,"manager"))throw error(409,"请选择其他成员");
                s.one("select account_id from member where channel_id=? and account_id=? and not removed and (muted_until is null or muted_until<=current_timestamp)",channel,next);
                if(action.equals("offer"))s.db.update("update club_desk set successor=? where club=?",next,club);
                else{
                    if(action.equals("accept")&&!Objects.equals(d.get("successor"),next))throw error(403,"未收到交接邀请");
                    s.db.update("update channel set owner_id=? where id=?",next,channel);
                    s.db.update("update club_desk set manager=?,successor=null where club=?",next,club);
                }
            }
            case "revoke" -> s.db.update("update club_desk set successor=null where club=?",club);
            case "edit" -> s.db.update("update club_desk set about_zh=?,about_en=? where club=?",field(b,"zh",700,true),field(b,"en",700,true),club);
            case "archive" -> {
                s.db.update("update club_desk set closed=true,successor=null where club=?",club);
                s.db.update("update channel set archived=true where id=?",channel);
                s.db.update("update subscription set muted=true where target=?", "channel:"+channel);
                s.db.update("update event_host set consent=false where club_id=?",club);
                s.db.update("delete from personal_alarm where target in (select concat('e:',id) from campus_event where channel_id=?)",channel);
            }
            case "album" -> {
                var expires=Landmarks.time(b,"expires",true);
                if(!expires.isAfter(OffsetDateTime.now())||!(b.get("photos") instanceof List<?> photos)||photos.isEmpty()||photos.size()>4)throw error(400,"检查日期与图片数");
                for(var raw:photos){
                    if(!(raw instanceof String data)||data.isEmpty()||data.length()>4200000)throw error(400,"图片不合规");
                    var img=Images.read(data);
                    s.insert("insert into club_picture(club,caption,license_note,expires_at,media_type,content) values(?,?,?,?,?,?)",
                        club,field(b,"caption",200,true),field(b,"license",200,true),expires,img.type(),img.bytes());
                }
            }
            default -> throw error(400,"无效操作");
        }
        s.db.update("update club_desk set revision=revision+1 where club=?",club);
        s.log(p,channel,"CLUB_"+action,club,field(b,"reason",300,true));
    }
    @GetMapping("/{club}/album")
    List<Map<String,Object>> album(@PathVariable String club){
        return s.db.queryForList("select id,caption,license_note,expires_at from club_picture where club=? and expires_at>current_timestamp order by id desc limit 24",club);
    }
    @GetMapping("/picture/{id}")
    ResponseEntity<byte[]> picture(@PathVariable long id){
        return Registration.image(s.one("select * from club_picture where id=? and expires_at>current_timestamp",id));
    }
}
