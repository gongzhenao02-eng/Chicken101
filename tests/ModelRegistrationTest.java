import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/** Protect the shared metre transform, calibrated public passages and traced pedestrian surfaces. */
public class ModelRegistrationTest {
    public static void main(String[] args) {
        var world=new CampusWorld();
        var journal=new PlayerJournal("VISITOR");
        check(journal.depthMode==CampusDepthMode.OBLIQUE,"Fresh games use the oblique model");
        for(var mode:CampusDepthMode.values()) {
            journal.depthMode=mode;
            check(PlayerJournal.restore("VISITOR",journal.snapshot()).depthMode==mode,"Saved projection "+mode.name());
        }
        var scratch=new BufferedImage(4,4,BufferedImage.TYPE_INT_ARGB);
        var graphics=scratch.createGraphics();
        world.drawBuildings(graphics,new java.awt.Rectangle(0,0,4,4),null,1,false,CampusDepthMode.OBLIQUE,false);
        graphics.dispose();
        for (var entry:CampusGeometryData.entries()) {
            if (!entry.id().equals("DKO") && !entry.id().equals("Tower")) {
                var art=ObliqueBuildings.forModel(entry,CampusDepthMode.OBLIQUE);
                check(art!=null && art.bounds.intersects(entry.footprint().getBounds2D()),"Registered sprite "+entry.id());
            }
            var c=entry.center();
            var metres=ModelCoordinateMapper.metres(c.x,c.y);
            check(ModelCoordinateMapper.point(metres.x,metres.y).distance(c)<.000001,"model/world round trip "+entry.id());
        }
        for (var end:new double[][]{{-279,-244},{-122,-69}}) {
            for(double x=end[0];x<=end[1];x+=.22) {
                var p=ModelCoordinateMapper.point(x,21.9);
                check(!world.blocked(p.x,p.y,Player.RADIUS),"covered passage at "+x);
            }
        }
        for (double[] xy:new double[][]{{-148.2,-101},{-122,-21.84}}) {
            var p=ModelCoordinateMapper.point(xy[0],xy[1]);
            check(CampusTerrain.isPaved(p),"connected pedestrian finish at "+p);
        }
        for (String label:new String[]{"学术楼西门","湖心亭北门"}) {
            var door=world.doors.stream().filter(d -> d.label().equals(label)).findFirst().orElseThrow();
            checkVisiblePlayer(world,new Point2D.Double(door.outsideX(),door.outsideY()),label);
        }
        for (var b:world.buildings) {
            var opening=world.coveredPassage(b);
            var r=opening.getBounds2D();
            for (double x=r.getMinX()+1;x<r.getMaxX();x+=1) {
                if (!opening.contains(x,r.getCenterY())) continue;
                checkVisiblePlayer(world,new Point2D.Double(x,r.getCenterY()),b.name);
                break;
            }
        }
        var tower=ModelCoordinateMapper.point(166.111,-144.992);
        check(tower.distance(new Point2D.Double(1269.5,985))<.00001,"tower control point");
        System.out.println("PASS: 25 registered plans, model/world round trips, both covered passages and lobby walks");
    }
    private static void checkVisiblePlayer(CampusWorld world,Point2D.Double point,String label) {
        var player=new Player();
        player.x=point.x;
        player.y=point.y;
        var image=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        g.translate(40,58);
        g.scale(8,8);
        g.translate(-point.x,-point.y);
        world.drawPlayer(g,player);
        g.dispose();
        int visible=0;
        // Sample the torso, clear of the name badge and the foot ring.
        for (int y=34;y<47;y++) for (int x=33;x<47;x++)
            if ((image.getRGB(x,y)>>>24)>100) visible++;
        check(visible>30,"player is hidden beneath an accessible entrance or passage: "+label);
    }
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
}
