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
        check(stone(image,50,-79.8) != 0,"South paving is missing");
        int eastDark = stone(image,126.7,-65), eastLight = stone(image,126.7,-35);
        check(eastDark != 0 && eastLight != 0,"East paving is incomplete");
        check(brightness(eastDark) < brightness(eastLight),"East dark and light paving are reversed");
        check(stone(image,80,-25.8) != 0,"North paving is missing");
        check(stone(image,36.2,-50) != 0,"West paving is missing");
        check(stone(image,80,-50) == 0,"Paving has covered the library interior");
        System.out.println("PASS: library paving follows south, east, north and west with separate east tones");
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
