import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.*;

/** Surveyed plazas use model coordinates; pedestrian vignettes are measured from their own door. */
final class CampusGardens {
    private static final TexturePaint PAVERS=pavers();
    private record Terrace(Shape surface,boolean timber) {}
    private final ForecourtArt forecourts;
    private final LibraryPaving libraryPaving;
    private final List<Terrace> surfaces=new ArrayList<>();
    private final List<CampusWorld.Facility> ground=new ArrayList<>();

    static final class Prop extends CampusWorld.Facility {
        final GardenObjects.Kind kind;
        final GardenObjects.Sprite sprite;
        final Rectangle2D bounds;
        final Shape mask;
        Prop(GardenObjects.Kind k,double x,double y,int facing) {
            super("garden",x,y,0);kind=k;sprite=GardenObjects.sprite(k,facing);
            var shift=AffineTransform.getTranslateInstance(x,y);
            bounds=shift.createTransformedShape(sprite.bounds).getBounds2D();
            mask=shift.createTransformedShape(sprite.mask);
        }
        Shape footing() {
            // Furniture has a narrow support; plant crowns and eaves stay walkable underneath.
            double w=switch(kind) {
                case BENCH,STOOL,PLANTER_SEAT,MAP_CASE,NOTICE,BALL_CART,BLEACHER,PARCEL_SHELF,SCOREBOARD->bounds.getWidth()*.80;
                case BIRCH,WILLOW,TREE_FRAME,STREETLIGHT,PATHLIGHT,BOLLARD,SIGNPOST,READER->.54;
                case HEDGE,FLOWER_BOX,BIN_PAIR,BASIN -> bounds.getWidth()*.85;
                default->0;
            };
            return w<=0?null:new Rectangle2D.Double(x-w/2,y-.37,w,.74);
        }
    }

    CampusGardens(CampusWorld world,List<Shape> solids) {
        libraryPaving = world.libraryPaving;
        forecourts = new ForecourtArt(world);
        for(var piece:CampusGeometryData.grounds()){
            if(List.of("plaza","path","boardwalk","pavilion_deck").contains(piece.kind()))
                surfaces.add(new Terrace(piece.shape(),piece.object().contains("timber") || piece.object().matches("PT \\| (West|East) terrace .*")));
        }
        try(var stream=GameAssets.open("data/campus-model/garden-scenes.tsv");
            var in=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            Point2D.Double anchor=null;
            for(String line;(line=in.readLine())!=null;) {
                if(line.isBlank()||line.startsWith("#"))continue;
                String[] row=line.strip().split("\\s+");
                if(row[0].equals("@")){
                    if(row[1].equals("door")){
                        var d=world.doors.stream().filter(v->v.side()==CampusDoors.Side.SOUTH &&
                            CampusGeometryData.layer(v.building()).id().equals(row[2])).findFirst().orElseThrow();
                        anchor=new Point2D.Double(d.x(),d.y());
                    }else anchor=new Point2D.Double(Double.parseDouble(row[1]),Double.parseDouble(row[2]));
                    continue;
                }
                GardenObjects.Kind kind=GardenObjects.Kind.valueOf(row[0]);
                for(int i=1;i<row.length;i++){
                    String[] xy=row[i].split(",");
                    add(world,solids,kind,anchor.x+Double.parseDouble(xy[0]),anchor.y+Double.parseDouble(xy[1]),
                        xy.length>2?Integer.parseInt(xy[2]):0);
                }
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private void add(CampusWorld world,List<Shape> solids,GardenObjects.Kind k,double x,double y,int direction){
        Prop p=new Prop(k,x,y,direction);
        if(libraryPaving.overlaps(x, y, 0) || libraryPaving.overlaps(p.bounds.getCenterX(), y, p.bounds.getWidth() / 2)) return;
        if(GardenObjects.ground(k)){ground.add(p);return;}
        if(world.blocked(x,y,.30))return;
        Shape foot=p.footing();
        for(var d:world.doors) {
            double dx=x-d.x(),dy=y-d.y(),along=dx*d.side().dx+dy*d.side().dy;
            if(along>=-2 && along<14 && Math.abs(dx*d.side().dy-dy*d.side().dx)<5.9) return;
            // Wide furniture can overlap an entrance even when its centre is outside the
            // corridor. Keep a player-width route clear from the threshold to the plaza.
            if(foot!=null){
                Shape route=new BasicStroke(12f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)
                    .createStrokedShape(new Line2D.Double(
                        d.x()-d.side().dx*2,d.y()-d.side().dy*2,
                        d.x()+d.side().dx*14,d.y()+d.side().dy*14));
                if(route.intersects(foot.getBounds2D()))return;
            }
        }
        world.facilities.add(p);
        if(foot!=null)solids.add(foot);
    }
    void paving(Graphics2D g, Rectangle2D view){
        var pen=(Graphics2D)g.create();pen.clip(view);
        for(var terrace:surfaces){
            if(!terrace.surface.intersects(view))continue;
            if(terrace.timber) {
                var deck=(Graphics2D)pen.create();deck.clip(terrace.surface);
                deck.setColor(new Color(171,143,111));deck.fill(view);
                var b=terrace.surface.getBounds2D();
                int board=0;
                for(double y=b.getMinY();y<b.getMaxY();y+=1.18,board++){
                    deck.setColor(new Color(101,82,68,104));deck.setStroke(new BasicStroke(.14f));
                    deck.draw(new Line2D.Double(b.getMinX(),y,b.getMaxX(),y));
                    double joint=b.getMinX()+3.2+(board%4)*4.1;
                    deck.draw(new Line2D.Double(joint,y,joint,y+1.15));
                }
                deck.dispose();
            }else{pen.setPaint(PAVERS);pen.fill(terrace.surface);}
            pen.setStroke(new BasicStroke(.67f));pen.setColor(new Color(113,120,111,110));pen.draw(terrace.surface);
        }
        libraryPaving.paint(pen,view);
        // The south forecourt surrounds the fountain. Keep its green island and water clear.
        var court=CampusGeometryData.ground("South entrance | fountain and forecourt").getBounds2D();
        var surround=new Area(court);
        surround.subtract(new Area(new Rectangle2D.Double(court.getCenterX()-31,court.getCenterY()-12,62,25)));
        if(court.intersects(view)){
            pen.setPaint(PAVERS);pen.fill(surround);
            var inner=(Graphics2D)pen.create();inner.clip(surround);inner.setStroke(new BasicStroke(.30f));
            inner.setColor(new Color(223,218,193,170));
            for(int i=-3;i<=3;i++)inner.draw(new Line2D.Double(court.getCenterX()+28*i,court.getMinY(),court.getCenterX()+28*i+45,court.getMaxY()));
            inner.dispose();
        }
        forecourts.draw(pen,view);
        for(var f:ground){Prop p=(Prop)f;if(p.bounds.intersects(view))p.sprite.paint(pen,p.x,p.y,false);}
        pen.dispose();
    }
    private static TexturePaint pavers(){
        int n=160;BufferedImage image=new BufferedImage(n,n,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();var random=new Random(92017);
        for(int row=0;row<8;row++)for(int col=-1;col<5;col++){
            int x=col*40+(row%2)*20,y=row*20,t=random.nextInt(19);
            g.setColor(new Color(178+t,177+t,164+t,92));g.fillRect(x,y,40,20);
            g.setColor(new Color(80,92,85,71));g.fillRect(x,y,40,1);g.fillRect(x,y,1,20);
            g.setColor(new Color(255,245,215,105));g.drawLine(x+1,y+1,x+38,y+1);
        }
        g.dispose();return new TexturePaint(image,new Rectangle2D.Double(0,0,21,21));
    }
}
