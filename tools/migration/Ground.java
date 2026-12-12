import java.awt.geom.*;
import java.nio.file.*;
public class Ground{
 public static void main(String[] args)throws Exception{
    Export.out=Path.of(args[0]);var w=new CampusWorld();
    var map=Export.image(4380,2820);var g=Export.brush(map);g.scale(2,2);w.streetGround(g);g.dispose();Export.png(map,"terrain");
    var paving=Export.image(3072,2560);g=Export.brush(paving);g.scale(8,8);g.translate(-880,-650);
    w.libraryPaving.paint(g,new Rectangle2D.Double(880,650,384,320));g.dispose();Export.png(paving,"paving");
    for(var a:new int[]{0,1}){
     var im=Export.image(440,340);g=Export.brush(im);g.translate(180,240);g.scale(20,20);SouthGateArt.booth(g,a);g.dispose();Export.png(im,"booth-"+a);
    }
 }
}
