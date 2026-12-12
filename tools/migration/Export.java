import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Read only the packaged baseline. No PlayerSession, profiles or mutable live world updates. */
public class Export {
    static Path out;
    static final String campus="campus";
    static Map<String,Object> obj(Object... args){
        var r=new TreeMap<String,Object>();
        for(int i=0;i<args.length;i+=2) r.put((String)args[i],args[i+1]);
        return r;
    }
    static String json(Object x) throws Exception {
        if(x==null||x instanceof Number||x instanceof Boolean)return String.valueOf(x);
        if(x instanceof Map<?,?> m){
            var j=new StringJoiner(",","{","}");
            for(var e:new TreeMap<>(m).entrySet())j.add(json(e.getKey())+":"+json(e.getValue()));
            return j.toString();
        }
        if(x instanceof Iterable<?> it){
            var j=new StringJoiner(",","[","]");for(Object i:it)j.add(json(i));return j.toString();
        }
        if(x.getClass().isRecord()){
            var m=obj();for(var c:x.getClass().getRecordComponents())m.put(c.getName(),c.getAccessor().invoke(x));return json(m);
        }
        return "\""+x.toString().replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")+"\"";
    }
    static void png(BufferedImage img,String key)throws Exception{ImageIO.write(img,"png",out.resolve(key+".png").toFile());}
    static BufferedImage image(int w,int h){return new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);}
    static Graphics2D brush(BufferedImage i){
        var g=i.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);return g;
    }
    static String art(String name,CharacterDesign look,boolean atlas)throws Exception{
        String key=name.replace(':','-').replaceAll("[^a-zA-Z0-9_-]","_");
        var i=image(atlas?17*120:120,atlas?576:144);
        for(int row=0;row<(atlas?4:1);row++)for(int col=0;col<(atlas?17:1);col++){
            var g=brush(i);g.translate(col*120+60,row*144+120);g.scale(12,12);
            CharacterArt.draw(g,look,new double[]{0,-1,1,0}[row],new double[]{1,0,0,-1}[row],(col-1)*Math.PI/4,col>0,col>8,false);g.dispose();
        }
        png(i,key);png(CharacterArt.portrait(look,160),key+"-face");return key;
    }
    static Map<String,Object> point(double x,double y,boolean outside){
        var p=outside?ModelCoordinateMapper.metres(x,y):new Point2D.Double(x/ModelCoordinateMapper.SCALE,-y/ModelCoordinateMapper.SCALE);
        return obj("x",x,"y",y,"east",p.x,"north",p.y);
    }
    static List<Object> paths(Shape shape){
        var result=new ArrayList<Object>();var part=new ArrayList<Object>();var v=new double[6];
        for(var it=shape.getPathIterator(null,.25);!it.isDone();it.next()){
            int t=it.currentSegment(v);
            if(t==PathIterator.SEG_MOVETO){part=new ArrayList<>();result.add(part);}
            if(t!=PathIterator.SEG_CLOSE)part.add(List.of(v[0],v[1]));
        }return result;
    }
    static Map<String,Object> grid(String key,int w,int h,Player.Collision collision)throws Exception{
        // One bit per Java unit, least significant bit first. Includes player foot radius.
        byte[] mask=new byte[(w*h+7)/8],standing=new byte[mask.length];
        java.util.stream.IntStream.range(0,h).parallel().forEach(y->{
            for(int x=0;x<w;x++){
                int n=y*w+x;
                if(!collision.blocked(x,y,Player.RADIUS))mask[n/8]|=(byte)(1<<(n%8));
                if(!collision.blocked(x,y,key.equals(campus)?2.4:2.55))standing[n/8]|=(byte)(1<<(n%8));
            }
        });
        Files.write(out.resolve(key+".bin"),mask);Files.write(out.resolve(key+".stand"),standing);
        return obj("id",key,"w",w,"h",h);
    }
    static void actor(Map<String,Object> t,NPC npc)throws Exception{
        var nodes=new ArrayList<Object>();
        for(var n:npc.dialogue){
            var options=new ArrayList<Object>();
            for(var o:n.options)options.add(obj("text",o.text,"next",o.nextNodeId,"navigationOnly",o.navigationOnly));
            nodes.add(obj("id",n.id,"text",n.text,"options",options));
        }
        t.putAll(obj("legacyId","npc:"+npc.id,"dialogue",nodes,"role",npc.role,"art",art((String)t.get("id"),npc.design,false)));
    }
    public static void main(String[] args)throws Exception{
        out=Files.createDirectories(Path.of(args[0]));
        var world=new CampusWorld();var index=new CampusTargets(world,new CampusContent());
        var targets=new TreeMap<String,Map<String,Object>>();var scenes=new TreeMap<String,Object>();
        var doors=new ArrayList<Object>();var avatars=new ArrayList<Object>();var props=new ArrayList<Object>();var buildings=new ArrayList<Object>();
        for(var t:index.all()){
            var a=obj("id",t.id(),"scene",t.scene(),"title",t.title(),"kind",t.kind().name(),"keywords",t.keywords(),
                "doors",t.doors().stream().map(d->"door:"+CampusTargets.doorId(d)).toList());
            if(t.point()!=null)a.putAll(point(t.point().x(),t.point().y(),t.scene().equals(campus)));
            if(t.kind()==CampusTargets.Kind.RESOURCE)a.put("locations",index.locations(CampusTargets.resource(t.id())).stream().map(CampusTargets.Target::id).toList());
            targets.put(t.id(),a);
        }
        for(var p:world.places)targets.get(index.place(p.name).id()).putAll(obj("description",p.description,"photos",p.imagePaths,"label",p.displayTitle));
        for(var b:world.buildings)buildings.add(obj("name",b.name,"paths",paths(b.shape)));
        for(var a:PlayableAvatar.values())avatars.add(obj("id",a.id,"label",a.label,"description",a.description,"art",art(a.id,a.design,true)));
        art("agnes",CharacterDesign.AGNES,true);
        for(var p:BotanicalArt.Plant.values()){
            var i=image(480,480);var g=brush(i);BotanicalArt.draw(g,p,8,8,464,464);g.dispose();png(i,"plant-"+p.name());
        }
        for(var n:world.npcs)actor(targets.get(index.person(n).id()),n);
        var design=ClubRepresentative.class.getDeclaredField("design");design.setAccessible(true);
        for(var r:world.clubRepresentatives){
            String id="club:"+r.profile.id();targets.get(id).putAll(obj("profile",r.profile,"description",r.information.description,
                "photos",r.profile.posters(),"art",art(id,(CharacterDesign)design.get(r),false)));
        }
        int k=0;
        for(var c:world.cats){
            var i=image(180,130);var g=brush(i);g.translate(90,100);g.scale(65,65);g.translate(-c.x,-c.y);c.draw(g);g.dispose();
            String key="cat-"+k++;png(i,key);var t=point(c.x,c.y,true);
            t.putAll(obj("id",key,"art",key,"title",c.name,"kind","CAT","scene",campus,"doors",List.of()));targets.put(key,t);
        }
        var sprites=new IdentityHashMap<GardenObjects.Sprite,String>();
        for(var f:world.facilities){
            var p=point(f.x,f.y,true);p.putAll(obj("type",f.type,"angle",f.angle));
            if(f instanceof CampusGardens.Prop prop){
                var sprite=prop.sprite;var key=sprites.computeIfAbsent(sprite,s->"garden-"+sprites.size());png(sprite.body,key);
                p.putAll(obj("art",key,"kind",prop.kind.name(),"w",prop.bounds.getWidth(),"h",prop.bounds.getHeight(),"top",sprite.bounds.getMinY(),"left",sprite.bounds.getMinX()));
            }props.add(p);
        }
        System.out.println("Targets "+targets.size()+" facilities "+props.size()+" garden sprites "+sprites.size());
        for(var d:world.doors){
            String id=CampusTargets.sceneId(d.building());var room=index.sample(id);var pad=room.landing(d);
            var inner=room.doorways.stream().filter(v->v.door().equals(d)).findFirst().orElseThrow();
            doors.add(obj("id","door:"+CampusTargets.doorId(d),"title",d.label(),"scene",id,"building",d.building().name,
                "dx",d.side().dx,"dy",d.side().dy,"outside",point(d.outsideX(),d.outsideY(),true),"sill",point(d.x(),d.y(),true),
                "inside",point(pad.getX(),pad.getY(),false),"inner",point(inner.x(),inner.y(),false),
                "javaClear",!world.blocked(d.outsideX(),d.outsideY(),Player.RADIUS)&&!room.blocked(pad.getX(),pad.getY(),Player.RADIUS)));
            if(scenes.containsKey(id))continue;
            var b=room.floor.getBounds2D();int w=((int)Math.ceil(b.getMaxX())+15)/8*8,h=(int)Math.ceil(b.getMaxY())+8;
            var i=image(w*4,h*4);var g=brush(i);g.scale(4,4);room.drawLayout(g);g.dispose();png(i,id);
            var s=grid(id,w,h,room::blocked);
            s.putAll(obj("building",d.building().name,"floor",paths(room.floor),"activities",room.activities,
                "rooms",room.rooms.stream().map(v->obj("name",v.name(),"bounds",paths(v.bounds()),"approach",paths(v.approach()),"enclosed",v.enclosed())).toList()));
            scenes.put(id,s);for(var n:room.people)actor(targets.get(index.person(n).id()),n);
        }
        System.out.println("Indoor scenes "+scenes.size()+" doors "+doors.size());
        scenes.put(campus,grid(campus,2192,1411,world.navigationCollision()));
        var origin=ModelCoordinateMapper.point(0,0);
        Files.writeString(out.resolve("campus.json"),json(obj("schemaVersion",1,"sourceCommit",args[1],"modelHash",args[2],
            "scale",ModelCoordinateMapper.SCALE,"origin",List.of(origin.x,origin.y),"spawn",point(Player.SPAWN_X,Player.SPAWN_Y,true),
            "movement",obj("walk",90,"run",135,"radius",Player.RADIUS,"interact",20,"cat",16,"sensor",16,"hold",18,"depth",3,"halfWidth",3.1,"floorScale",BuildingInterior.FLOOR_SCALE),
            "scenes",scenes,"doors",doors,"targets",targets,"buildings",buildings,"props",props,"avatars",avatars,
            "quests",CampusQuests.DEFAULTS,"stamps",CampusQuests.STAMPS,"study",StudySpaces.find("",null),"ems",StudySpaces.EMS,"guide",StudySpaces.GUIDE,
            "gates",CampusPerimeter.GATES.stream().map(v->point(v.x(),v.y(),true)).toList())));
        Files.writeString(out.resolve("defaults.json"),json(new LegacyDefaults().defaults()));
    }
}
