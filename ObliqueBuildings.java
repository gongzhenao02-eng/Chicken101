import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Registered, north-up sprites from the campus GLB. One mask serves paint and actor occlusion. */
final class ObliqueBuildings {
    private static final String ROOT = "data/campus-model/oblique/";
    private static final Map<String, ObliqueBuildings> BUILDINGS = load();
    final Rectangle2D bounds;
    private final BufferedImage heights;
    private final double heightCell;
    private final double modelScale;
    private final AffineTransform placement;
    private final BufferedImage day;
    private final BufferedImage evening;
    private final ObliqueTiles tiles;

    static ObliqueBuildings forModel(CampusGeometryData.Entry model, CampusDepthMode mode) {
        return mode == CampusDepthMode.OBLIQUE && model != null ? BUILDINGS.get(model.id()) : null;
    }

    private static Map<String, ObliqueBuildings> load() {
        var result = new HashMap<String, ObliqueBuildings>();
        try (var input = new BufferedReader(new InputStreamReader(GameAssets.open(ROOT+"origins.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line=input.readLine()) != null;) {
                String[] row=line.split("\t");
                try (var png = GameAssets.open(ROOT+row[0]+".png");
                     var depth = GameAssets.open(ROOT+row[0]+"-height.png")) {
                    result.put(row[0],new ObliqueBuildings(ImageIO.read(png),ImageIO.read(depth), Double.parseDouble(row[1]),
                            Double.parseDouble(row[2]),Double.parseDouble(row[3]),row[0]));
                }
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return Map.copyOf(result);
    }

    private ObliqueBuildings(BufferedImage image,BufferedImage depth,double east,double south,double density,String id) {
        day=image;
        var origin=ModelCoordinateMapper.point(east,-south);
        placement = id.equals("11") ? LibraryPaving.assemblyTransform() : new AffineTransform();
        modelScale = placement.getScaleX();
        placement.translate(origin.x, origin.y);
        double unit=ModelCoordinateMapper.SCALE/density;
        tiles=modelScale == 1 ? ObliqueTiles.forId(id) : null;
        heights=tiles==null ? depth : tiles.heights();
        heightCell=(tiles==null ? 4*unit : unit) * modelScale;
        placement.scale(unit,unit);
        bounds=placement.createTransformedShape(new Rectangle2D.Double(0,0,image.getWidth(),image.getHeight())).getBounds2D();
        var palette=(IndexColorModel)image.getColorModel();
        int[] colors=new int[palette.getMapSize()];
        palette.getRGBs(colors);
        for(int i=0;i<colors.length;i++) {
            Color c=new Color(colors[i],true);
            if(c.getBlue()>c.getRed()+32 && c.getGreen()>c.getRed()+24)
                colors[i]=new Color(219,192,145,c.getAlpha()).getRGB();
        }
        var nightPalette=new IndexColorModel(palette.getPixelSize(),colors.length,colors,0,true,
                palette.getTransparentPixel(),palette.getTransferType());
        evening=new BufferedImage(nightPalette,image.getRaster(),false,null);
    }

    Shape inFrontOf(Rectangle2D region,double feetY) {
        Rectangle2D overlap=bounds.createIntersection(region);
        if(overlap.isEmpty()) return null;
        int left=Math.max(0,(int)Math.floor((overlap.getMinX()-bounds.getX())/heightCell));
        int right=Math.min(heights.getWidth(),(int)Math.ceil((overlap.getMaxX()-bounds.getX())/heightCell));
        int top=Math.max(0,(int)Math.floor((overlap.getMinY()-bounds.getY())/heightCell));
        int bottom=Math.min(heights.getHeight(),(int)Math.ceil((overlap.getMaxY()-bounds.getY())/heightCell));
        var runs=new Path2D.Double();
        for(int y=top;y<bottom;y++) {
            double rowY=bounds.getY()+y*heightCell;
            int first=-1;
            for(int x=left;x<=right;x++) {
                int sample=x<right?heights.getRaster().getSample(x,y,0):0;
                boolean solid=sample>0 && rowY+heightCell*.5+(sample-1)*.25*modelScale*CampusDepthMode.OBLIQUE.elevation>feetY;
                if(solid && first<0) first=x;
                if(!solid && first>=0) {
                    runs.append(new Rectangle2D.Double(bounds.getX()+first*heightCell,rowY,
                            (x-first)*heightCell,heightCell),false);
                    first=-1;
                }
            }
        }
        return runs.getCurrentPoint()==null ? null : runs;
    }

    void draw(Graphics2D target, CampusGeometryData.Entry model, boolean night, Shape passage,
              Rectangle2D view, boolean map, boolean sunset) {
        var g=(Graphics2D)target.create();
        try {
            if (!sunset) {
                double shadow=model.height()*.28;
                g.translate(shadow,shadow*.7);
                g.setColor(new Color(46,64,76,night?27:55));
                g.fill(model.outline());
                g.translate(-shadow,-shadow*.7);
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            if(passage==null) { paint(g,view,night,map,sunset); return; }
            var above=(Graphics2D)g.create();
            var outside=new Area(bounds);
            outside.subtract(new Area(passage));
            above.clip(outside);
            paint(above,view,night,map,sunset);
            above.dispose();
            g.clip(passage);
            g.setComposite(AlphaComposite.SrcOver.derive(.45f));
            paint(g,view,night,map,sunset);
        } finally { g.dispose(); }
    }

    private void paint(Graphics2D graphics, Rectangle2D view, boolean night, boolean map, boolean sunset) {
        if (tiles != null && !map && !night) tiles.draw(graphics, bounds, view, sunset, day, placement);
        else graphics.drawImage(night ? evening : day, placement, null);
    }
}
