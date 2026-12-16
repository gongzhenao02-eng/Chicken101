package campus;
import com.fasterxml.jackson.databind.*;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.*;
import jakarta.websocket.*;
import jakarta.websocket.server.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static campus.Store.*;

/** Volatile invitation rooms. One process, no position table, no user supplied coordinates. */
@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/pond")
class Pond implements ApplicationRunner {
    private final Store store;
    private final ServletContext servlet;
    private final ObjectMapper mapper;
    @Value("${campus.pond.enabled:true}") boolean enabled;
    final Map<String,Permit> grants=new HashMap<>();
    final Map<String,Long> rooms=new HashMap<>();
    final Map<Long,Peer> live=new HashMap<>();
    final Map<String,byte[]> grids=new HashMap<>();
    final Map<String,JsonNode> doors=new HashMap<>();
    // In-game social spaces only. Restrict new scenes by default regardless of physical access.
    static final Set<String> VISIBLE=Set.of("campus","library","community-center-e","community-center-w",
        "academic-building","innovation-building","sports-complex","visitor-center","water-pavilion");
    final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    JsonNode world;
    String revision;
    long tick;
    Pond(Store s,ServletContext ctx,ObjectMapper m){store=s;servlet=ctx;mapper=m;}
    public void run(ApplicationArguments args)throws Exception{
        var container=(ServerContainer)servlet.getAttribute(ServerContainer.class.getName());
        try(var in=getClass().getResourceAsStream("/geometry/pond.json")){
            if(!enabled||container==null||in==null){enabled=false;return;}
            world=mapper.readTree(in);
        }
        revision=world.path("contentRevision").asText();
        for(var d:world.path("doors"))doors.put(d.path("id").asText(),d);
        for(var scene:world.path("scenes").properties()){
            try(var in=getClass().getResourceAsStream("/geometry/"+scene.getKey()+".stand")){
                grids.put(scene.getKey(),in.readAllBytes());
            }
        }
        container.addEndpoint(ServerEndpointConfig.Builder.create(Wire.class,"/api/pond/ws")
          .configurator(new ServerEndpointConfig.Configurator(){
            public <T>T getEndpointInstance(Class<T> type){return type.cast(new Wire(Pond.this));}
          }).build());
        timer.scheduleAtFixedRate(this::pulse,50,50,TimeUnit.MILLISECONDS);
    }
    @jakarta.annotation.PreDestroy void shutdown(){timer.shutdownNow();}
    record Permit(long uid,String user,String alias,String room,long channel,HttpSession session,long until){}
    static String random(){return UUID.randomUUID().toString().replace("-","");}
    @PostMapping("/ticket")
    synchronized Map<String,Object> ticket(Authentication auth,HttpServletRequest req,@RequestBody Map<String,Object>b){
        if(!enabled)throw error(503,"Unavailable");
        var p=store.who(auth);store.login(p);
        if(!revision.equals(b.get("worldRevision"))||number(b,"protocolVersion")!=1)throw error(409,"Version");
        String code=field(b,"invite",32,false);
        long channel=code.isEmpty()?number(b,"channel"):rooms.getOrDefault(code,-1L);
        var a=store.channel(channel,p,false);
        store.active(a);
        if(!a.member()||a.removed()||a.muted())throw error(403,"Members only");
        if(code.isEmpty())code=random().substring(0,12);
        long uid=p.id();
        grants.values().removeIf(x->x.uid==uid);
        String key=random(),name=(String)store.one("select nickname from account where id=?",uid).get("nickname");
        if(name.codePointCount(0,name.length())>12)name=name.substring(0,name.offsetByCodePoints(0,12));
        grants.put(key,new Permit(uid,auth.getName(),name,code,channel,req.getSession(),System.currentTimeMillis()+15000));
        rooms.put(code,channel);
        return Map.of("ticket",key,"roomId",code,"protocolVersion",1,"worldRevision",revision);
    }
    public static class Wire extends Endpoint {
        final Pond pond;
        Peer peer;
        Wire(Pond p){pond=p;}
        public void onOpen(Session ws,EndpointConfig config){
            ws.setMaxIdleTimeout(5000);ws.setMaxTextMessageBufferSize(640);
            ws.getAsyncRemote().setSendTimeout(1200);
            ws.addMessageHandler(String.class,(MessageHandler.Whole<String>)msg->{
                synchronized(pond){
                    try{
                        var b=pond.mapper.readTree(msg);
                        if(peer==null)peer=pond.consume(ws,b.path("ticket").asText());
                        else peer.input(b);
                    }catch(Exception ex){close(ws);}
                }
            });
        }
        public void onClose(Session ws,CloseReason why){synchronized(pond){if(peer!=null)pond.live.remove(peer.p.uid,peer);}}
        public void onError(Session ws,Throwable t){close(ws);}
    }
    static void close(Session ws){try{if(ws.isOpen())ws.close();}catch(Exception ignored){}}
    Peer consume(Session ws,String key){
        Permit p=grants.remove(key);
        if(p==null||p.until<System.currentTimeMillis()||live.values().stream().filter(x->x.p.room.equals(p.room)&&x.p.uid!=p.uid).count()>=30)throw new IllegalArgumentException();
        var peer=new Peer(p,ws);
        peer.permissions();
        var old=live.put(p.uid,peer);
        if(old!=null)close(old.ws);
        return peer;
    }
    boolean clear(String scene,double x,double y){
        var m=world.path("scenes").path(scene);
        int w=m.path("w").asInt(),h=m.path("h").asInt();
        if(x<0||y<0||x>w-1||y>h-1)return false;
        if(scene.equals("campus")&&(x>world.path("bounds").get(0).asDouble()||y>world.path("bounds").get(1).asDouble()))return false;
        int i=(int)Math.round(y)*w+(int)Math.round(x);
        return (grids.get(scene)[i>>3]&(1<<(i&7)))!=0;
    }
    record Frame(long seq,double dx,double dy,boolean run,boolean stroll,int action){}
    class Peer {
        final Permit p;
        final Session ws;
        final String epoch=random(),id=random().substring(0,12);
        final Queue<Frame> queue=new ArrayDeque<>();
        Set<Long> blocked=Set.of();
        Map<String,Object> sent=new HashMap<>();
        String scene="campus",lock="",lastDoor="",point="";
        long ack,seq,last=tick,wave=-100,share=-100,version;
        int burst;
        final Travel travel=new Travel(world);
        volatile boolean busy;
        double x=world.path("spawn").path("x").asDouble(),y=world.path("spawn").path("y").asDouble();
        Peer(Permit grant,Session s){p=grant;ws=s;}
        void permissions(){
            if(!Security.current(store.db,p.session,p.user)||store.db.queryForObject("""
              select count(*) from member m join channel c on c.id=m.channel_id where m.channel_id=? and m.account_id=?
              and not c.archived and not m.removed and (m.muted_until is null or m.muted_until<=current_timestamp)
              """,Integer.class,p.channel,p.uid)!=1)throw new IllegalStateException();
            blocked=new HashSet<>(store.db.queryForList("select other_id from blocked where account_id=?",Long.class,p.uid));
        }
        void input(JsonNode b){
            if(!epoch.equals(b.path("epoch").asText()))return;
            if(++burst>40||!b.path("seq").canConvertToLong()||b.size()>9)throw new IllegalArgumentException();
            long n=b.path("seq").asLong();
            if(n<=seq)return;
            if(n!=seq+1)throw new IllegalArgumentException();
            // Never accelerate to repay old input. The next snapshot acknowledges skipped frames.
            if(queue.size()>=12)while(queue.size()>2)ack=queue.remove().seq;
            double u=b.path("x").asDouble(),v=b.path("y").asDouble(),len=Math.max(1,Math.hypot(u,v));
            if(!Double.isFinite(len)||Math.abs(u)>1||Math.abs(v)>1)throw new IllegalArgumentException();
            last=tick;seq=n;
            if(b.path("wave").asBoolean()&&tick-wave>=45)wave=tick;
            String k=b.path("point").asText("");
            if(tick-share>=50&&world.path("targets").has(k)){point=k;share=tick;}
            var action=b.path("act");
            if(!action.isMissingNode()&&(!action.isIntegralNumber()||!action.canConvertToInt()||
                action.intValue()<0||action.intValue()>7))throw new IllegalArgumentException();
            queue.add(new Frame(n,u/len,v/len,b.path("run").asBoolean(),b.path("stroll").asBoolean(),action.asInt()));
        }
        void step(){
            Frame f=queue.poll();if(f==null)return;
            ack=f.seq;
            for(int frame=0;frame<3;frame++){
                travel.advance(f.dx,f.dy,f.run,frame==0?f.action:0,f.stroll);
                double startX=x,startY=y;
                if(move()){travel.reset();break;}
                travel.resolve(x-startX,y-startY,x,y,scene);
            }
        }
        private boolean move(){
            if(travel.vx==0&&travel.vz==0)return false;
            var m=world.path("motion");
            double scale=travel.scale/travel.hz;
            int sub=(int)Math.ceil(Math.hypot(travel.vx,travel.vz)*scale/m.path("substep").asDouble());
            double dx=travel.vx*scale/sub,dy=travel.vz*scale/sub;
            boolean outer=scene.equals("campus");
            for(int i=0;i<sub;i++){
                for(var ref:world.path("scenes").path(scene).path("doors")){
                    String k=ref.asText();var d=doors.get(k);var pos=d.path(outer?"trigger":"inside");
                    double u=x-pos.path("x").asDouble(),v=y-pos.path("y").asDouble();
                    if(k.equals(lock)){if(Math.hypot(u,v)<m.path("release").asDouble())continue;lock="";}
                    if(Math.abs(u)>5||Math.abs(v)>5)continue;
                    double a=d.path("dx").asDouble(),b=d.path("dy").asDouble(),sign=outer?1:-1;
                    double start=(u*a+v*b)*sign,delta=(dx*a+dy*b)*sign,plane=-m.path("plane").asDouble();
                    if(start<=plane||start+delta>plane||delta>=0)continue;
                    double t=(plane-start)/delta;
                    if(Math.abs((u+dx*t)*b-(v+dy*t)*a)>d.path("width").asDouble()/2||!clear(scene,x+t*dx,y+t*dy))continue;
                    var dest=d.path(outer?"inside":"outside");String to=outer?d.path("scene").asText():"campus";
                    double tx=dest.path("x").asDouble(),ty=dest.path("y").asDouble();
                    if(clear(to,tx,ty)){scene=to;x=tx;y=ty;lastDoor=lock=k;return true;}
                }
                if(clear(scene,x+dx,y)&&travel.canStep(x+dx,y,scene))x+=dx;
                if(clear(scene,x,y+dy)&&travel.canStep(x,y+dy,scene))y+=dy;
            }
            return false;
        }
        Map<String,Object> state(){
            return Map.of("id",id,"x",x,"y",y,"sceneId",scene,"lock",lock,"lastDoor",lastDoor,"name",p.alias,"wave",tick-wave<22,"point",tick-share<160?point:"","travel",travel.state());
        }
        void send()throws IOException{
            if(busy)return;
            var next=new HashMap<String,Object>();var diff=new ArrayList<Object>();
            for(var other:live.values()){
                if(!VISIBLE.contains(scene)||other==this||!other.p.room.equals(p.room)||!scene.equals(other.scene)||Math.hypot(x-other.x,y-other.y)>220||
                   blocked.contains(other.p.uid)||other.blocked.contains(p.uid)||tick-other.last>36)continue;
                var state=other.state();next.put(other.id,state);
                if(!state.equals(sent.get(other.id)))diff.add(state);
            }
            Set<String> gone=new HashSet<>(sent.keySet());gone.removeAll(next.keySet());
            var packet=new HashMap<String,Object>();
            if(version++==0){packet.put("roomId",p.room);packet.put("worldRevision",revision);packet.put("protocolVersion",1);}
            packet.put("epoch",epoch);packet.put("serverTick",tick);packet.put("seq",ack);packet.put("self",state());
            packet.put("upsert",diff);packet.put("gone",gone);
            String text=mapper.writeValueAsString(packet);
            sent=next;busy=true;
            ws.getAsyncRemote().sendText(text,result->{busy=false;if(!result.isOK())close(ws);});
        }
    }
    synchronized void pulse(){
        tick++;
        grants.values().removeIf(p->p.until<System.currentTimeMillis());
        for(var peer:List.copyOf(live.values())){
            try{
                if(!peer.ws.isOpen()||tick-peer.last>70)throw new IllegalStateException();
                if(tick%20==0)peer.burst=0;
                if(tick%5==0)peer.permissions();
                peer.step();
            }catch(Exception e){live.remove(peer.p.uid,peer);close(peer.ws);}
        }
        if(tick%2==0)for(var peer:List.copyOf(live.values()))try{peer.send();}catch(Exception e){close(peer.ws);}
        if(tick%20==0)rooms.keySet().removeIf(k->live.values().stream().noneMatch(a->a.p.room.equals(k))&&grants.values().stream().noneMatch(a->a.room.equals(k)));
    }
}
