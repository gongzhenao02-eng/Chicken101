import java.awt.geom.Point2D;

/** Routes are in measured Blender metres; assertions use the same radius as a walking player. */
public class DistrictCalibrationTest {
    public static void main(String[] args) {
        var world = new CampusWorld();
        // The north tennis court has a south gate offset towards the east sideline.
        walk(world,263.3,184.8,263.3,190.0);
        walk(world,263.0,190.0,257.7,195.0);
        walk(world,257.7,195.0,257.7,202.6);
        blocked(world,250.52,197.8,"north tennis sideline");
        blocked(world,257.48,204.09,"north net");
        // Both ends of the south court have a central, aligned gate.
        walk(world,258.53,62.8,258.53,77.8);
        walk(world,258.53,96.0,258.53,81.0);
        blocked(world,266.06,81.8,"south tennis sideline");
        blocked(world,258.53,79.43,"south net");
        // Walk a complete lap in the measured stadium envelope, including both bends.
        double cx=317.1, radius=38;
        walk(world,cx+radius,98,cx+radius,182);
        for(int i=0;i<24;i++) {
            double a=Math.PI*i/24, b=Math.PI*(i+1)/24;
            walk(world,cx+radius*Math.cos(a),182+radius*Math.sin(a),
                    cx+radius*Math.cos(b),182+radius*Math.sin(b));
            walk(world,cx-radius*Math.cos(a),98-radius*Math.sin(a),
                    cx-radius*Math.cos(b),98-radius*Math.sin(b));
        }
        walk(world,cx-radius,182,cx-radius,98);

        // Walk up the slot cut into the surveyed north basin and onto its limestone step terrace.
        walk(world,-211.45,25.5,-211.45,80.4);
        walk(world,-211.45,54.0,-202.0,54.0);
        // Both timber landings are accessible from the bank; water prevents walking beyond their edge.
        walk(world,-260.9,85.5,-260.9,81.1);
        walk(world,-260.9,81.1,-249.5,81.1);
        walk(world,-176.5,85.6,-176.5,81.5);
        walk(world,-176.5,81.5,-167,81.5);
        blocked(world,-252.5,79.3,"west overlook timber rail");
        blocked(world,-168.0,80.0,"east overlook timber rail");
        blocked(world,-252.5,77.2,"pond below west timber landing");
        blocked(world,-168,76.0,"pond below east timber landing");
        for (var door : world.doors) {
            if (LobbyArt.kind(door)==null && !door.building().name.equals("Water Pavilion")) continue;
            if (world.blocked(door.outsideX(),door.outsideY(),Player.RADIUS))
                throw new AssertionError("Blocked lobby or pavilion threshold "+door.label());
        }
        for (String id : new String[]{"community_west_1","wdr_1","field_1"}) {
            var npc=world.npcs.stream().filter(n->n.id.equals(id)).findFirst().orElseThrow();
            double distance=0;
            int lastMoved=0;
            for(int tick=0;tick<4800;tick++) {
                double x=npc.x,y=npc.y;
                npc.update(.05,world,-500,-500,false);
                double step=Point2D.distance(x,y,npc.x,npc.y);
                if(step>0.001) lastMoved=tick;
                distance+=step;
            }
            if(distance<1200 || lastMoved<4700)
                throw new AssertionError("Patrol stopped before completing its route: "+npc.name);
        }
        System.out.println("PASS measured courts, gates, nets, lake crossings, timber overlooks and exterior landings");
    }

    static void walk(CampusWorld world,double x,double y,double ex,double ey) {
        Point2D a=ModelCoordinateMapper.point(x,y), b=ModelCoordinateMapper.point(ex,ey);
        int steps=Math.max(1,(int)Math.ceil(a.distance(b)*2));
        for(int i=0;i<=steps;i++) {
            double t=i/(double)steps, px=a.getX()+t*(b.getX()-a.getX()), py=a.getY()+t*(b.getY()-a.getY());
            if(world.blocked(px,py,Player.RADIUS))
                throw new AssertionError("Walk blocked at model "+ModelCoordinateMapper.metres(px,py));
        }
    }

    static void blocked(CampusWorld world,double x,double y,String feature) {
        var p=ModelCoordinateMapper.point(x,y);
        if(!world.blocked(p.x,p.y,Player.RADIUS)) throw new AssertionError("Walked through "+feature);
    }
}
