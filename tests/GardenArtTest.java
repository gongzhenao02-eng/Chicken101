import java.awt.Graphics2D;
import java.awt.BasicStroke;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;

/** Regression coverage for the deterministic, offline 2.5D campus scene layer. */
public final class GardenArtTest {
    public static void main(String[] args) throws Exception {
        check(GardenObjects.Kind.values().length >= 30,"Fewer than 30 distinct prop silhouettes");
        EnumSet<GardenObjects.Kind> declared=EnumSet.noneOf(GardenObjects.Kind.class);
        int placements=0;
        try(var raw=GameAssets.open("data/campus-model/garden-scenes.tsv");
            var in=new BufferedReader(new InputStreamReader(raw,StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                line=line.strip();
                if(line.isEmpty()||line.startsWith("#")||line.startsWith("@"))continue;
                String[] row=line.split("\\s+");
                declared.add(GardenObjects.Kind.valueOf(row[0]));
                placements+=row.length-1;
            }
        }
        check(declared.size()>=30,"Scene data does not exercise 30 prop families");
        check(placements>=150,"Campus scene density was accidentally reduced: "+placements);

        CampusWorld first=new CampusWorld(),second=new CampusWorld();
        long a=first.facilities.stream().filter(v->v instanceof CampusGardens.Prop).count();
        long b=second.facilities.stream().filter(v->v instanceof CampusGardens.Prop).count();
        check(a==b && a>=90,"Garden placement is missing or nondeterministic: "+a+" / "+b);
        for(var door:first.doors){
            Shape route=new BasicStroke(12f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)
                .createStrokedShape(new Line2D.Double(door.x()-door.side().dx*2,door.y()-door.side().dy*2,
                    door.x()+door.side().dx*14,door.y()+door.side().dy*14));
            for(var facility:first.facilities)if(facility instanceof CampusGardens.Prop prop && prop.footing()!=null)
                check(!route.intersects(prop.footing().getBounds2D()),
                    "Prop blocks door approach for "+door.building().name+": "+prop.kind);
        }

        var image=new BufferedImage(560,180,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();int x=14;
        for(var kind:GardenObjects.Kind.values()){
            var sprite=GardenObjects.sprite(kind,kind.ordinal()%4);
            check(sprite.bounds.getWidth()>0 && sprite.bounds.getHeight()>0,"Empty sprite: "+kind);
            sprite.paint(g,x,150,false);x+=12;
        }
        g.dispose();
        int opaque=0;
        for(int py=0;py<image.getHeight();py++)for(int px=0;px<image.getWidth();px++)
            if((image.getRGB(px,py)>>>24)!=0)opaque++;
        check(opaque>450,"Prop atlas did not render enough visible art: "+opaque);
        System.out.println("PASS: "+declared.size()+" prop families, "+placements+" placements, "+a+" active props, clear doors");
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
