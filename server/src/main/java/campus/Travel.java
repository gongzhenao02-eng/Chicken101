package campus;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

/** Server-owned locomotion. Clients send bounded axes and edge-triggered actions only. */
final class Travel {
    static final int JUMP=1, DASH=2, HALT=4;
    final JsonNode config,world;
    final double scale,hz;
    double vx,vz,height,vertical,floor;
    int dash,cooldown,land,buffer;
    Travel(JsonNode world) {
        this.world=world;
        config=world.path("travel");
        scale=world.path("meterScale").asDouble();
        hz=world.path("motion").path("hz").asDouble();
    }
    // A value snapshot, never a mutable view. The server sends peer deltas.
    List<Number> state(){return List.of(vx,vz,height,vertical,dash,cooldown,land,buffer,floor);}
    void reset(){vx=vz=height=vertical=floor=0; dash=cooldown=land=buffer=0;}
    private double read(String key){return config.path(key).asDouble();}
    double platform(double x,double y,String scene) {
        if(!"campus".equals(scene))return 0;
        double a=(x-world.path("spawn").path("x").asDouble())/scale;
        double b=(y-world.path("spawn").path("y").asDouble())/scale;
        if(a>0||a< -5||b>0||b< -12)return 0;
        double top=0;
        for(var item:config.path("platforms")){
            if(Math.abs(a-item.get(0).asDouble())<=item.get(2).asDouble()*.5 &&
               Math.abs(b-item.get(1).asDouble())<=item.get(3).asDouble()*.5)
                top=Math.max(top,item.get(4).asDouble());
        }
        return top;
    }
    boolean canStep(double x,double y,String scene){
        return platform(x,y,scene)<=height+(vertical==0?read("step"):.001);
    }
    void advance(double x,double z,boolean run,int bits,boolean stroll) {
        if((bits&HALT)!=0){vx=vz=x=z=0;dash=buffer=bits=0;}
        if(cooldown>0)cooldown--;
        if(land>0)land--;
        if((bits&JUMP)!=0)buffer=(int)read("jumpBuffer");
        boolean grounded=vertical==0;
        if(grounded&&buffer>0){vertical=read("launch");land=buffer=0;}
        else if(buffer>0)buffer--;
        double len=Math.hypot(x,z);
        if((bits&DASH)!=0&&cooldown==0&&len>0){
            double burst=stroll?read("dashSpeed"):world.path("motion").path("run").asDouble()/scale;
            dash=(int)read("dashTicks");
            cooldown=(int)read("cooldown");
            vx=x*burst/len;vz=z*burst/len;
        }
        if(dash==0){
            double cap=world.path("gaits").path("run").asDouble()/scale,current=Math.hypot(vx,vz);
            if(stroll&&current>cap){vx*=cap/current;vz*=cap/current;}
            double speed=world.path(stroll?"gaits":"motion").path(run?"run":"walk").asDouble()/scale/Math.max(1,len);
            double dx=x*speed-vx,dz=z*speed-vz;
            double rate=read(!grounded?"airControl":len==0?"stop":vx*x+vz*z<0?"turn":"accel");
            double weight=stroll?Math.min(1,rate/hz/Math.max(1e-9,Math.hypot(dx,dz))):1;
            vx+=dx*weight;vz+=dz*weight;
        }
        if(vertical!=0){
            height+=(vertical-.5*read("gravity")/hz)/hz;
            vertical-=read("gravity")/hz;
        }
    }
    void resolve(double dx,double dy,double x,double y,String scene){
        if(dash>0)dash--;
        if(Math.abs(dx)<1e-9)vx=0;
        if(Math.abs(dy)<1e-9)vz=0;
        if(vx==0&&vz==0)dash=0;
        floor=platform(x,y,scene);
        if(height<=floor){
            if(vertical< -2.2)land=(int)read("landTicks");
            height=floor;vertical=0;
        }else if(vertical==0)vertical=-read("gravity")/hz;
    }
}
