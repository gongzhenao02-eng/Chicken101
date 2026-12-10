import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Verify that all four counted sides survive packaging and keep the two east tones. */
public final class LibraryPavingTest {
    public static void main(String[] args) {
        var image = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.translate(-950, -700);
        new LibraryPaving().paint(g,new Rectangle2D.Double(950,700,300,200));
        g.dispose();
        // The shipped survey sets the four inner edges back 3 m. The six-square
        // spur starts at south tile 52, just east of x=67.7 in model metres.
        check(stone(image,50,-87.6) != 0,"South paving is missing");
        check(stone(image,50,-86.1) != 0,"South stop platform is missing");
        check(stone(image,68.6,-85.2) != 0,"Path from the 52nd south stone is missing");
        check(stone(image,71.0,-85.2) == 0,"South path seam was paved over");
        int eastDark = stone(image,131.2,-66), eastLight = stone(image,131.2,-36);
        check(eastDark != 0 && eastLight != 0,"East paving is incomplete");
        check(brightness(eastDark) < brightness(eastLight),"East dark and light paving are reversed");
        check(stone(image,80,-19.8) != 0,"North paving is missing");
        check(stone(image,32.9,-50) != 0,"West paving is missing");
        check(stone(image,80,-50) == 0,"Paving has covered the library interior");
        System.out.println("PASS: four library sides, east tones, south stop and the small path seam");
    }

    private static int stone(BufferedImage image,double x,double y) {
        Point2D point=LibraryPaving.assemblyTransform().transform(ModelCoordinateMapper.point(x,y),null);
        return image.getRGB((int)Math.round(point.getX()-950),(int)Math.round(point.getY()-700));
    }
    private static int brightness(int argb) {
        return ((argb>>16)&255)+((argb>>8)&255)+(argb&255);
    }
    private static void check(boolean yes,String message) { if(!yes)throw new AssertionError(message); }
}
