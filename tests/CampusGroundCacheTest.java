import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Screenshot checks at device-aligned origins, including the join between reused and redrawn strips. */
public class CampusGroundCacheTest {
    public static void main(String[] args) {
        var world=new CampusWorld();
        var cache=new CampusGroundCache(world);
        for(int device : new int[]{1,2}) {
            for(boolean sunset : new boolean[]{true,false}) {
                checkWorld(world,cache,device,sunset,1499,680);
                checkWorld(world,cache,device,sunset,1499,680);
                checkWorld(world,cache,device,sunset,1501,681);
                checkWorld(world,cache,device,sunset,1497,679);
            }
        }
        System.out.println("PASS: full native terrain at 1×/2×, light changes and both scroll directions");
    }

    private static void checkWorld(CampusWorld world,CampusGroundCache cache,int device,boolean sunset,int x,int y) {
        final int w=540,h=360;
        var camera=new CampusProjection(w/2-x*6,h/2-y*6,6);
        var view=camera.view(new java.awt.Rectangle(w,h));
        var regular=new BufferedImage(w*device,h*device,BufferedImage.TYPE_INT_RGB);
        var reused=new BufferedImage(w*device,h*device,BufferedImage.TYPE_INT_RGB);
        var a=graphics(regular,device);
        camera.apply(a);
        world.drawTerrain(a,view,0,new Point2D.Double(x,y),camera.scale(),sunset);
        a.dispose();
        var b=graphics(reused,device);
        cache.draw(b,camera,view,w,h,0,sunset);
        b.dispose();
        long sum=0; int large=0;
        // Ignore only the outermost pixels; the dirty-strip joins are tested.
        for(int i=2;i<regular.getHeight()-2;i++)for(int j=2;j<regular.getWidth()-2;j++){
            int aa=regular.getRGB(j,i),bb=reused.getRGB(j,i),delta=0;
            for(int shift=0;shift<=16;shift+=8)delta+=Math.abs((aa>>shift&255)-(bb>>shift&255));
            sum+=delta;
            if(delta>18)large++;
        }
        long n=(regular.getHeight()-4L)*(regular.getWidth()-4L);
        if(sum/(double)n>.4||large>n*.002)
            throw new AssertionError("Terrain changed at "+x+","+y+"/"+device+"x: "+sum/(double)n+" / "+large);
    }

    private static Graphics2D graphics(BufferedImage image,int scale) {
        var out=image.createGraphics();
        out.scale(scale,scale);
        out.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        out.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        return out;
    }
}
