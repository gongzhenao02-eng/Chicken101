import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;

/** North-up ground material and measured site fittings. All assets share the model's texture transform. */
final class CampusTerrain {
    private static final double U_SCALE = .001234506955370307, V_SCALE = .0015713040484115481;
    private static final double U_OFFSET = .5, V_OFFSET = .4999639391899109;
    private static final BufferedImage GROUND = image("ground.jpg");
    private static final BufferedImage COVER = image("landcover.png");
    private static final BufferedImage EDGES = image("road-edges.png");
    private static final BufferedImage POND_PLANTS = image("pond-plants.png");
    private static final TexturePaint TURF = turf();
    record Fixture(String type, Point2D.Double point) {}
    private record Piece(String type, Shape shape, Rectangle2D bounds) {}
    private static final List<Fixture> FIXTURES = new ArrayList<>();
    private static final List<Piece> PIECES = new ArrayList<>();
    private static final List<CampusRail> COURT_RAILS = new ArrayList<>();
    private static final List<Point2D.Double> DECK_LIGHTS = new ArrayList<>();

    static {
        try (var in = GameAssets.open("data/campus-model/furniture.tsv");
             var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.split("\t");
                String[] vertices = fields[1].split(" ");
                Path2D shape = new Path2D.Double();
                for (int i=0; i<vertices.length; i++) {
                    String[] pair = vertices[i].split(",");
                    var p = ModelCoordinateMapper.point(Double.parseDouble(pair[0]),Double.parseDouble(pair[1]));
                    if (vertices.length == 1) FIXTURES.add(new Fixture(fields[0],p));
                    if (i == 0) shape.moveTo(p.x,p.y);
                    else shape.lineTo(p.x,p.y);
                }
                if (vertices.length>1) {
                    shape.closePath();
                    var bounds=shape.getBounds2D();
                    if (fields[0].equals("deckLight")) {
                        DECK_LIGHTS.add(new Point2D.Double(bounds.getCenterX(),bounds.getCenterY()));
                    } else {
                        PIECES.add(new Piece(fields[0],shape,bounds));
                        if(fields[0].equals("fence") || fields[0].equals("net"))
                            COURT_RAILS.add(courtRail(fields[0],shape));
                    }
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        // The photographs show a timber rail on the water side. Use each measured
        // landing's outer edge, leaving the two independent bank approaches open.
        for (String name : List.of("West | timber landing and two linked approaches",
                "East | timber landing and two linked approaches")) {
            var edge=CampusGeometryData.ground(name).getBounds2D();
            var rail=new Rectangle2D.Double(edge.getMinX(),edge.getMaxY()-.38,edge.getWidth(),.38);
            PIECES.add(new Piece("woodRail",rail,rail));
        }
    }

    // Opposite short-edge midpoints recover the centreline even on the rotated western courts.
    private static CampusRail courtRail(String type,Path2D outline) {
        Point2D.Double[] p=new Point2D.Double[4];
        var it=outline.getPathIterator(null); double[] xy=new double[2];
        for(int i=0;i<4;i++,it.next()){
            it.currentSegment(xy);p[i]=new Point2D.Double(xy[0],xy[1]);
        }
        int i=p[0].distance(p[1])<p[1].distance(p[2])?0:1;
        var a=p[i];var b=p[(i+1)%4];var c=p[(i+2)%4];var d=p[(i+3)%4];
        return new CampusRail((a.x+b.x)/2,(a.y+b.y)/2,(c.x+d.x)/2,(c.y+d.y)/2,
                type.equals("net")?CampusRail.Material.NET:CampusRail.Material.FENCE);
    }
    private CampusTerrain() {}

    private static BufferedImage image(String name) {
        try (var in=GameAssets.open("data/campus-model/"+name)) {
            var result = ImageIO.read(in);
            if (result == null) throw new IOException("Unreadable campus terrain: "+name);
            return result;
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static List<Fixture> fixtures() { return FIXTURES; }
    static List<Point2D.Double> deckLights() { return DECK_LIGHTS; }

    // The model's orthophoto and two north-front photos show this pair, without a separate water mesh.
    static List<Shape> innovationPools() {
        var toWorld=ModelCoordinateMapper.modelToWorld();
        return List.of(toWorld.createTransformedShape(new Rectangle2D.Double(-190.2,-109.5,38.0,16.5)),
                toWorld.createTransformedShape(new Rectangle2D.Double(-144.6,-109.5,70.6,16.5)));
    }

    static Shape modelPath(double width, double... xy) {
        var path=new Path2D.Double();
        path.moveTo(xy[0],xy[1]);
        for (int i=2; i<xy.length; i+=2) path.lineTo(xy[i],xy[i+1]);
        Shape surface=new BasicStroke((float)width,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND).createStrokedShape(path);
        return ModelCoordinateMapper.modelToWorld().createTransformedShape(surface);
    }

    private static void drawImage(Graphics2D g, BufferedImage image) {
        var tx=ModelCoordinateMapper.modelToWorld();
        tx.concatenate(new AffineTransform(1/(U_SCALE*image.getWidth()),0,0,-1/(V_SCALE*image.getHeight()),
                -U_OFFSET/U_SCALE,(1-V_OFFSET)/V_SCALE));
        g.drawImage(image,tx,null);
    }

    static void draw(Graphics2D g, Shape campus) {
        draw(g,campus,false);
    }

    static void draw(Graphics2D g, Shape campus, boolean sunset) {
        draw(g, campus, sunset, null);
    }

    static void draw(Graphics2D g, Shape campus, boolean sunset, Rectangle2D view) {
        var ground=(Graphics2D)g.create();
        // The registered image has a fixed world rectangle. Java2D clips it to the visible region.
        if (view == null || !campus.contains(view)) ground.clip(campus);
        ground.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        drawImage(ground,sunset ? SunlitGround.IMAGE : GROUND);
        ground.dispose();
    }

    private static class SunlitGround {
        static final BufferedImage IMAGE = warmStone();

        private static BufferedImage warmStone() {
            int width=GROUND.getWidth(), height=GROUND.getHeight();
            var result=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
            int[] row=new int[width];
            for (int y=0; y<height; y++) {
                GROUND.getRGB(0,y,width,1,row,0,width);
                for (int i=0;i<width;i++) {
                    int r=(row[i]>>>16)&255, g=(row[i]>>>8)&255, b=row[i]&255;
                    // Light diffuse stone gets more direct light than grass, dark asphalt or water.
                    double stone=Math.max(0,Math.min(1,(Math.min(r,Math.min(g,b))-104)/100.0))
                            * Math.max(0,1-Math.abs(g-r)/38.0) * Math.max(0,1-Math.max(0,b-r)/27.0);
                    row[i]=(Math.min(255,r+(int)(20*stone))<<16)
                            | (Math.min(255,g+(int)(10*stone))<<8) | Math.max(0,b-(int)(3*stone));
                }
                result.setRGB(0,y,width,1,row,0,width);
            }
            return result;
        }
    }

    /**
     * Adds close-range lawn texture without changing the model-derived landcover.
     * The transparent tile is created once, then anchored in world coordinates so
     * grass does not shimmer when the camera moves.
     */
    static void drawLawns(Graphics2D target, Shape lawns, Rectangle2D view, double scale) {
        if (!lawns.intersects(view)) return;
        Graphics2D g=(Graphics2D)target.create();
        g.clip(view);
        g.clip(lawns);
        g.setPaint(TURF);
        g.fill(view);

        // Broad, quiet maintenance bands make the large civic lawns feel tended.
        // They stay subtle at map scale and become visible while walking.
        if (scale>=1.15) {
            int first=(int)Math.floor(view.getMinX()/28)*28;
            for (int x=first;x<view.getMaxX();x+=28) {
                g.setColor((x/28&1)==0 ? new Color(241,239,187,12) : new Color(45,87,64,9));
                g.fill(new Rectangle2D.Double(x,view.getMinY(),14,view.getHeight()));
            }
        }
        g.dispose();

        Graphics2D edge=(Graphics2D)target.create();
        edge.clip(view);
        edge.setColor(new Color(66,99,70,35));
        edge.setStroke(new BasicStroke(.52f));
        edge.draw(lawns);
        edge.dispose();
    }

    private static TexturePaint turf() {
        int side=128;
        BufferedImage tile=new BufferedImage(side,side,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=tile.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Random random=new Random(0x44b7a11L);
        Color[] blades={new Color(54,91,63,54),new Color(93,122,70,62),
                new Color(164,157,91,48),new Color(233,221,154,45)};
        for (int i=0;i<430;i++) {
            double x=random.nextDouble()*side,y=random.nextDouble()*side;
            double h=1.2+random.nextDouble()*3.8;
            g.setColor(blades[random.nextInt(blades.length)]);
            g.setStroke(new BasicStroke(random.nextBoolean()?.48f:.68f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x,y,x+(random.nextDouble()-.5)*1.8,y-h));
        }
        for (int i=0;i<35;i++) {
            double x=random.nextDouble()*side,y=random.nextDouble()*side;
            g.setColor(i%4==0 ? new Color(247,235,189,83) : new Color(68,103,65,52));
            g.fill(new Ellipse2D.Double(x,y,1.1+random.nextDouble(),.65+random.nextDouble()*.5));
        }
        g.dispose();
        return new TexturePaint(tile,new Rectangle2D.Double(0,0,32,32));
    }

    static void drawRouteStudy(Graphics2D g) { drawImage(g,EDGES); }

    static void drawPondPlants(Graphics2D g,Rectangle2D view) {
        var nw=ModelCoordinateMapper.point(-276,87);
        var se=ModelCoordinateMapper.point(-130,-85);
        var bounds=new Rectangle2D.Double(nw.x,nw.y,se.x-nw.x,se.y-nw.y);
        if (!bounds.intersects(view)) return;
        var tx=AffineTransform.getTranslateInstance(nw.x,nw.y);
        tx.scale(bounds.width/POND_PLANTS.getWidth(),bounds.height/POND_PLANTS.getHeight());
        g.drawImage(POND_PLANTS,tx,null);
    }

    static boolean isPaved(Point2D p) {
        var m=ModelCoordinateMapper.metres(p.getX(),p.getY());
        // A real tree root outside the south court falls within one step of its gate.
        // Keep the approach and both sidelines free of gameplay trunk collisions.
        if ((m.x>249 && m.x<268 && m.y>61 && m.y<98) ||
                (m.x>248 && m.x<268 && m.y>183 && m.y<225)) return true;
        int x=(int)Math.floor((m.x*U_SCALE+U_OFFSET)*COVER.getWidth());
        int y=(int)Math.floor((1-m.y*V_SCALE-V_OFFSET)*COVER.getHeight());
        if (x<0 || y<0 || x>=COVER.getWidth() || y>=COVER.getHeight()) return true;
        int rgb=COVER.getRGB(x,y)&0xffffff;
        return rgb==0 || rgb==0x00ff00;
    }

    static void label(Graphics2D g,String text,String object) {
        var shape=CampusGeometryData.ground(object);
        if (shape==null) return;
        var bounds=shape.getBounds2D();
        g.drawString(text,(float)(bounds.getCenterX()-g.getFontMetrics().stringWidth(text)*.5),
                (float)bounds.getCenterY());
    }

    static void addFurnitureSolids(List<Shape> solids) {
        for (var piece : PIECES) solids.add(piece.shape);
    }

    static void drawFurnitureFront(Graphics2D g,double feetY,Rectangle2D view) {
        for(CampusRail rail:COURT_RAILS)rail.paint(g,feetY,view);
        for (var piece : PIECES) {
            if(piece.type.equals("fence") || piece.type.equals("net"))continue;
            if (piece.bounds.getCenterY() < feetY || !view.intersects(piece.bounds.getX(),piece.bounds.getY()-2.4,
                    piece.bounds.getWidth(),piece.bounds.getHeight()+2.4)) continue;
            if (piece.type.equals("woodRail")) {
                var b=piece.bounds;
                g.setColor(new Color(110,84,64));
                for (double x=b.getMinX();x<b.getMaxX();x+=6.7)
                    g.fill(new Rectangle2D.Double(x,b.getY()-2.15,.57,2.5));
                g.fill(new Rectangle2D.Double(b.getX(),b.getY()-1.94,b.getWidth(),.53));
                g.fill(new Rectangle2D.Double(b.getX(),b.getY()-.88,b.getWidth(),.34));
                continue;
            }
            g.setColor(new Color(121,96,75));
            g.fill(piece.shape);
            g.setColor(new Color(173,152,124));
            g.setStroke(new BasicStroke(.48f));
            g.draw(piece.shape);
        }
    }
}
