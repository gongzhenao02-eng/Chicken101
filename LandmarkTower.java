import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/** The two fluted metal shells share a fixed origin with the measured feet and forecourt. */
final class LandmarkTower {
    private record Layer(BufferedImage image, Shape metal) {}
    private static final Map<CampusDepthMode,Layer> LAYERS = new ConcurrentHashMap<>();
    private static final AffineTransform PIXELS = transform();
    private static final Point2D CENTER = ModelCoordinateMapper.point(166.111,-144.992);
    private static AffineTransform transform() {
        var at=ModelCoordinateMapper.modelToWorld();
        at.translate(166.111-18,-135+26);
        at.scale(1./18,-1./18);
        return at;
    }

    private static Layer layer(CampusDepthMode mode) {
        if (mode==CampusDepthMode.OBLIQUE) return layer(CampusDepthMode.ENHANCED);
        return LAYERS.computeIfAbsent(mode, key -> {
            String name="data/campus-model/tower-"+key.name().toLowerCase(Locale.ROOT)+".png";
            try (var stream=GameAssets.open(name)) {
                BufferedImage img=ImageIO.read(stream);
                var runs=new Path2D.Double();
                for (int y=0; y<img.getHeight(); y++) {
                    int start=-1;
                    for (int x=0; x<=img.getWidth(); x++) {
                        boolean metal=x<img.getWidth() && (img.getRGB(x,y)>>>24)>=128;
                        if (metal && start<0) start=x;
                        else if (!metal && start>=0) {
                            runs.append(new Rectangle2D.Double(start,y,x-start,1),false);
                            start=-1;
                        }
                    }
                }
                return new Layer(img,PIXELS.createTransformedShape(new Area(runs)));
            } catch(IOException ex) { throw new ExceptionInInitializerError(ex); }
        });
    }

    static Shape metal(CampusDepthMode mode) { return layer(mode).metal; }

    static void draw(Graphics2D graphics, Rectangle2D view, CampusDepthMode mode) {
        if (!view.intersects(CENTER.getX()-26,CENTER.getY()-60,60,90)) return;
        var layer=layer(mode);
        var g=(Graphics2D)graphics.create();
        if (mode!=CampusDepthMode.FLAT) {
            var shadow=AffineTransform.getTranslateInstance(CENTER.getX(),CENTER.getY());
            shadow.concatenate(new AffineTransform(1,0,-.35,-.25,0,0));
            shadow.translate(-CENTER.getX(),-CENTER.getY());
            g.setColor(new Color(54,71,70,56));
            g.fill(shadow.createTransformedShape(layer.metal));
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(layer.image,PIXELS,null);
        g.dispose();
    }
}
