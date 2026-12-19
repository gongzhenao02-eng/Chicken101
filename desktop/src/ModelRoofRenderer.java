import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/** Orthographic campus roofs. All elevations and roof boundaries come from the supplied model. */
final class ModelRoofRenderer {
    private static final BufferedImage ATLAS = image("data/model-roofs.png");
    private static final AffineTransform PIXELS_TO_WORLD = atlasTransform(ATLAS);
    private static final Map<CampusDepthMode, Detail> DETAILS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final BasicStroke SEAM = new BasicStroke(.19f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke EDGE = new BasicStroke(.36f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private final Map<CampusGeometryData.Entry, EnumMap<CampusDepthMode, View>> cache = new IdentityHashMap<>();
    private final Map<SpriteKey, Sprite> recent = new LinkedHashMap<>(32,.75f,true);
    private long cachedBytes;

    private record Face(Shape shape, Color color) {}
    private record Surface(CampusGeometryData.RoofPart source, Shape roof, List<Face> faces,
                           double dx, double dy, double size, Color color) {}
    private record View(List<Surface> surfaces, Area silhouette) {}
    private record SpriteKey(String building, CampusDepthMode mode, boolean close, boolean night) {}
    private record Sprite(BufferedImage image, AffineTransform placement) {}
    private record Detail(BufferedImage surfaces, BufferedImage windows, AffineTransform placement) {}

    private static BufferedImage image(String resource) {
        try (var input = GameAssets.open(resource)) {
            return ImageIO.read(input);
        } catch (IOException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    private static AffineTransform atlasTransform(BufferedImage image) {
        var transform = ModelCoordinateMapper.modelToWorld();
        transform.translate(-405, 318);
        transform.scale(810. / image.getWidth(), -636. / image.getHeight());
        return transform;
    }

    private View view(CampusGeometryData.Entry building, CampusDepthMode mode) {
        return cache.computeIfAbsent(building, ignored -> new EnumMap<>(CampusDepthMode.class))
                .computeIfAbsent(mode, ignored -> construct(building, mode));
    }

    Shape silhouette(CampusGeometryData.Entry building, CampusDepthMode mode) {
        return view(building, mode).silhouette;
    }

    private static View construct(CampusGeometryData.Entry building, CampusDepthMode mode) {
        List<Surface> surfaces = new ArrayList<>();
        var silhouette = new Area(building.outline());
        var parts = new ArrayList<>(building.parts());
        parts.sort(Comparator.comparingDouble(CampusGeometryData.RoofPart::height));
        for (var part : parts) {
            var shape = part.shape();
            var bounds = shape.getBounds2D();
            double dy = -part.height() * mode.elevation;
            double dx = dy * .28;
            var shift = AffineTransform.getTranslateInstance(dx, dy);
            Shape roof = shift.createTransformedShape(shape);
            String material = (part.material() + " " + part.object()).toLowerCase(Locale.ROOT);
            Color base = roofColor(material);
            List<Face> faces = new ArrayList<>();
            if (mode != CampusDepthMode.FLAT) {
                // A penthouse starts at the roof beneath it. A freestanding wing starts at grade.
                double support = 0;
                for (var lower : surfaces) {
                    if (lower.source.height() < part.height() - .4
                            && lower.source.shape().contains(bounds.getCenterX(), bounds.getCenterY()))
                        support = lower.source.height();
                }
                double lowY = -support * mode.elevation;
                faces = walls(shape, dx, dy, lowY * .28, lowY, material);
                silhouette.add(new Area(roof));
                for (var face : faces) silhouette.add(new Area(face.shape));
            }
            surfaces.add(new Surface(part, roof, faces, dx, dy,
                    Math.min(bounds.getWidth(), bounds.getHeight()), base));
        }
        return new View(surfaces, silhouette);
    }

    private static List<Face> walls(Shape shape, double dx, double dy, double bx, double by, String material) {
        List<Face> faces = new ArrayList<>();
        var iterator = shape.getPathIterator(null, .32);
        double[] p = new double[6];
        double x = 0, y = 0, firstX = 0, firstY = 0;
        Color facade = wallColor(material);
        while (!iterator.isDone()) {
            int kind = iterator.currentSegment(p);
            if (kind == PathIterator.SEG_MOVETO) {
                x = firstX = p[0]; y = firstY = p[1];
            } else if (kind == PathIterator.SEG_LINETO || kind == PathIterator.SEG_CLOSE) {
                double endX = kind == PathIterator.SEG_CLOSE ? firstX : p[0];
                double endY = kind == PathIterator.SEG_CLOSE ? firstY : p[1];
                double length = Point2D.distance(x, y, endX, endY);
                if (length > .02) {
                    var side = new Path2D.Double();
                    side.moveTo(x+bx,y+by); side.lineTo(endX+bx,endY+by);
                    side.lineTo(endX+dx,endY+dy); side.lineTo(x+dx,y+dy); side.closePath();
                    double shade = .76 + .24 * Math.abs(endX-x) / length;
                    faces.add(new Face(side, mix(facade, Color.BLACK, 1-shade)));
                }
                x=endX; y=endY;
            }
            iterator.next();
        }
        return faces;
    }

    private static Color mix(Color from, Color to, double t) {
        return new Color((int)(from.getRed()*(1-t)+to.getRed()*t),
                (int)(from.getGreen()*(1-t)+to.getGreen()*t),(int)(from.getBlue()*(1-t)+to.getBlue()*t));
    }

    private static Color roofColor(String material) {
        if (material.contains("scarlet")) return new Color(169, 78, 62);
        if (material.contains("zinc")) return new Color(185, 193, 185);
        if (material.contains("glass") || material.contains("lantern") || material.contains("skylight")) return new Color(129, 159, 165);
        if (material.contains("wood")) return new Color(184, 151, 114);
        if (material.contains("basalt")) return new Color(125, 136, 135);
        if (material.contains("white") || material.contains("porcelain")) return new Color(221, 222, 211);
        if (material.contains("metal") || material.contains("membrane")) return new Color(141, 154, 154);
        if (material.contains("limestone") || material.contains("paving")) return new Color(196, 193, 173);
        return new Color(177, 185, 180);
    }

    private static Color wallColor(String material) {
        if (material.contains("glaz") || material.contains("glass") || material.contains("atrium")) return new Color(97, 123, 129);
        if (material.contains("scarlet") || material.contains("wood")) return roofColor(material);
        if (material.contains("white") || material.contains("limestone")) return new Color(194, 193, 177);
        return new Color(153, 158, 150);
    }

    void draw(Graphics2D graphics, CampusGeometryData.Entry building, CampusDepthMode mode, double scale, boolean night) {
        draw(graphics,building,mode,scale,night,null);
    }

    void draw(Graphics2D graphics, CampusGeometryData.Entry building, CampusDepthMode mode, double scale,
              boolean night, Shape occupiedPassage) {
        View drawing = view(building, mode);
        boolean close = scale >= 2.25;
        var key = new SpriteKey(building.id(),mode,close,night);
        Sprite buffered = recent.get(key);
        if (buffered == null) {
            buffered = sprite(building,mode,drawing,close,night);
            recent.put(key,buffered);
            cachedBytes += bytes(buffered);
            var oldest = recent.values().iterator();
            while (cachedBytes > 48L*1024*1024 && recent.size() > 1) {
                cachedBytes -= bytes(oldest.next());
                oldest.remove();
            }
        }
        if (occupiedPassage==null) {
            graphics.drawImage(buffered.image, buffered.placement, null);
            return;
        }
        // A section is opened only while the player is under this roof. The rest
        // of the wing and the overhead plan remain intact.
        var clip = new Area(buffered.placement.createTransformedShape(
                new Rectangle2D.Double(0,0,buffered.image.getWidth(),buffered.image.getHeight())));
        clip.subtract(new Area(occupiedPassage));
        var outside=(Graphics2D)graphics.create();
        outside.clip(clip);
        outside.drawImage(buffered.image,buffered.placement,null);
        outside.dispose();
        var crossing=(Graphics2D)graphics.create();
        crossing.clip(occupiedPassage);
        crossing.setPaint(CampusSurfaces.GRANITE);
        crossing.fill(occupiedPassage);
        crossing.setComposite(AlphaComposite.SrcOver.derive(.55f));
        crossing.drawImage(buffered.image,buffered.placement,null);
        crossing.dispose();
    }

    private static long bytes(Sprite sprite) {
        return (long)sprite.image.getWidth()*sprite.image.getHeight()*4;
    }

    private static Sprite sprite(CampusGeometryData.Entry building, CampusDepthMode mode, View drawing,
                                 boolean close, boolean night) {
        double density = close ? 3 : 1.25;
        Rectangle2D bounds = drawing.silhouette.getBounds2D();
        double pad = 4 + mode.elevation*building.height();
        double left=Math.floor(bounds.getMinX()-pad), top=Math.floor(bounds.getMinY()-pad);
        int width=(int)Math.ceil((bounds.getMaxX()+pad-left)*density);
        int height=(int)Math.ceil((bounds.getMaxY()+pad-top)*density);
        var buffer = new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
        var g = buffer.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.scale(density,density);
        g.translate(-left,-top);
        double shadow = mode.elevation * building.height();
        if (shadow > 0) {
            g.translate(shadow*.55, shadow*.58);
            g.setColor(new Color(56, 63, 61, night ? 29 : 43));
            g.fill(building.outline());
            g.translate(-shadow*.30,-shadow*.31);
            g.setColor(new Color(60, 67, 65, 33));
            g.fill(building.outline());
            g.translate(-shadow*.25,-shadow*.27);
        }
        g.setColor(new Color(161, 167, 155));
        g.fill(building.footprint());
        double level = Double.NaN;
        int start = 0;
        var surfaces = drawing.surfaces;
        for (int i=0; i<=surfaces.size(); i++) {
            double next = i==surfaces.size() ? Double.POSITIVE_INFINITY : surfaces.get(i).source.height();
            if (i>0 && Math.abs(next-level) > .02) {
                for (int j=start; j<i; j++) {
                    for (Face face : surfaces.get(j).faces) { g.setColor(face.color); g.fill(face.shape); }
                }
                for (int j=start; j<i; j++) top(g,surfaces.get(j),close);
                start=i;
            }
            level=next;
        }
        // The Blender pass contains only visible mesh surfaces. Aerial roof faces
        // were used as a depth matte, so fins also disappear correctly behind a roof.
        Detail detail = DETAILS.computeIfAbsent(mode, key -> {
            String suffix = key.name().toLowerCase(Locale.ROOT) + ".png";
            BufferedImage model = image("data/campus-model/detail-" + suffix);
            BufferedImage windows = image("data/campus-model/windows-" + suffix);
            return new Detail(model,windows,atlasTransform(model));
        });
        var mask = new Area(drawing.silhouette);
        mask.add(new Area(new BasicStroke(3.6f).createStrokedShape(drawing.silhouette)));
        g.clip(mask);
        g.drawImage(detail.surfaces, detail.placement, null);
        if (night) g.drawImage(detail.windows, detail.placement, null);
        g.dispose();
        var position = AffineTransform.getTranslateInstance(left,top);
        position.scale(1/density,1/density);
        return new Sprite(buffer,position);
    }

    private static void top(Graphics2D g, Surface surface, boolean close) {
        Shape roof = surface.roof;
        Rectangle2D bounds = roof.getBounds2D();
        g.setColor(surface.color);
        g.fill(roof);
        var detail = (Graphics2D) g.create();
        detail.clip(roof);
        boolean aerial = surface.source.material().equalsIgnoreCase("Aerial");
        if (aerial) {
            detail.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            detail.translate(surface.dx, surface.dy);
            detail.drawImage(ATLAS, PIXELS_TO_WORLD, null);
            detail.translate(-surface.dx, -surface.dy);
        }
        if (surface.size > 1.5) {
            detail.translate(.34,.50);
            detail.setStroke(close ? EDGE : SEAM);
            detail.setColor(new Color(255,252,230,153)); detail.draw(roof);
        }
        detail.dispose();
        g.setStroke(close ? EDGE : SEAM);
        g.setColor(new Color(66,85,87, close ? 140 : 105)); g.draw(roof);
    }
}
