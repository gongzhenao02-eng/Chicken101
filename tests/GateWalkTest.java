import java.awt.geom.Point2D;

/** Exercise the actual foot collision and the portal sensor around its painted rim from three approaches. */
public class GateWalkTest {
    public static void main(String[] args) {
        CampusWorld world = new CampusWorld();
        OrbitPortal portal = new OrbitPortal();
        CampusPerimeter.Gate gate = CampusPerimeter.SOUTH;
        for (double y=gate.y()+22; y>=CampusMapDetails.TOWER_Y-2; y-=.4) {
            check(!world.blocked(gate.x(),y,Player.RADIUS),"Obstruction on the central walk at "+y);
            check(!portal.entered(gate.x(),y),"Through traffic launches Space");
        }
        for (CampusPerimeter.Gate entry : CampusPerimeter.GATES) {
            for (var base : CampusPerimeter.postBases(entry)) {
                var b=base.getBounds2D();
                check(world.blocked(b.getCenterX(),b.getCenterY(),Player.RADIUS),"Walked through "+entry.name()+" post");
            }
            check(!world.blocked(entry.pinX(),entry.pinY(),Player.RADIUS),"Unreachable gate marker");
        }
        for (int side : new int[]{-1,1})
            check(world.blocked(CampusMapDetails.TOWER_X+8*side,CampusMapDetails.TOWER_Y,Player.RADIUS),
                    "Tower foot has no collision");
        for (var from : new Point2D.Double[]{new Point2D.Double(-7,0),new Point2D.Double(7,0),new Point2D.Double(0,6)}) {
            int entries=0;
            for (int i=0;i<=30;i++) {
                double t=1-i/30.0;
                double x=OrbitPortal.X+from.x*t,y=OrbitPortal.Y+from.y*t;
                check(!world.blocked(x,y,Player.RADIUS),"Side bay inaccessible");
                if (portal.entered(x,y)) {
                    check(!OrbitPortal.threshold().contains(x,y),"Should sense the player touching the rim");
                    entries++;
                }
            }
            for (int i=0;i<120;i++)
                check(!portal.entered(OrbitPortal.X+.4*Math.sin(i),OrbitPortal.Y),"Repeated launch while inside");
            check(entries==1,"Expected one crossing per approach: "+entries);
            portal.entered(OrbitPortal.X,OrbitPortal.Y+9);
        }
        portal.settleAt(OrbitPortal.X,OrbitPortal.Y+3);
        check(!portal.entered(OrbitPortal.X,OrbitPortal.Y+3),"Restoring a save opens the browser");
        System.out.println("PASS: through walk, three gate pairs, tower feet, three orbital approaches and rearm");
    }

    private static void check(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
    }
}
