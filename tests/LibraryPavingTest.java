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
        check(stone(image,50,-84.5) != 0,"South paving is missing");
        check(stone(image,50,-83.15) != 0,"South stop platform is missing");
        check(stone(image,69.4,-82.4) != 0,"Path from the 52nd south stone is missing");
        check(stone(image,70.7,-84.5) == 0,"South path seam was paved over");
        int eastDark = stone(image,127.8,-66), eastLight = stone(image,127.8,-36);
        check(eastDark != 0 && eastLight != 0,"East paving is incomplete");
        check(brightness(eastDark) < brightness(eastLight),"East dark and light paving are reversed");
        check(stone(image,80,-22.9) != 0,"North paving is missing");
        check(stone(image,36,-50) != 0,"West paving is missing");
        check(stone(image,80,-50) == 0,"Paving has covered the library interior");
        System.out.println("PASS: four library sides, east tones, south stop and the small path seam");
    }

    private static int stone(BufferedImage image,double x,double y) {
        Point2D point=ModelCoordinateMapper.point(x,y);
        return image.getRGB((int)Math.round(point.getX()-950),(int)Math.round(point.getY()-700));
    }
    private static int brightness(int argb) {
        return ((argb>>16)&255)+((argb>>8)&255)+(argb&255);
    }
    private static void check(boolean yes,String message) { if(!yes)throw new AssertionError(message); }
}
