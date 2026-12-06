import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import javax.swing.JPanel;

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
        verifyWallSliding();
        System.out.println("PASS: wall sliding, through walk, three gate pairs, tower feet, three orbital approaches and rearm");
    }

    private static void verifyWallSliding() {
        var panel = new JPanel();
        var input = new Input(panel);
        var player = new Player();
        var actions = panel.getActionMap();
        actions.get(KeyEvent.VK_D + "_pressed").actionPerformed(null);
        player.x = player.y = 0;
        player.update(.1, input, (x, y, radius) -> x + y > .000001);
        check(player.x > 3 && player.y < -3, "Slide along an angled obstacle with one movement key");
        check(player.x + player.y <= .000001, "Crossed the angled obstacle");

        player.x = player.y = 0;
        player.update(.1, input, (x, y, radius) -> x > 0);
        check(player.x == 0 && player.y == 0, "A head-on wall should stop the player");

        actions.get(KeyEvent.VK_S + "_pressed").actionPerformed(null);
        player.update(.1, input, (x, y, radius) -> x > .000001);
        check(Math.abs(player.x) < .000001 && player.y > 5, "Keep sliding along a straight wall");
    }

    private static void check(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
    }
}
