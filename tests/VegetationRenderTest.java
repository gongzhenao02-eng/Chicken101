import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;

/** Guards the model-aligned lawn, planting-bed and varied-tree rendering pass. */
public final class VegetationRenderTest {
    public static void main(String[] args) {
        var lawnImage=new BufferedImage(300,190,BufferedImage.TYPE_INT_ARGB);
        Graphics2D lawn=lawnImage.createGraphics();
        lawn.setColor(new Color(192,202,171));
        lawn.fillRect(0,0,lawnImage.getWidth(),lawnImage.getHeight());
        Area shape=new Area(new Rectangle2D.Double(28,24,244,138));
        CampusTerrain.drawLawns(lawn,shape,new Rectangle2D.Double(0,0,300,190),3);
        lawn.dispose();
        check(lawnImage.getRGB(8,8)==new Color(192,202,171).getRGB(),
                "Lawn detail must stay clipped to model landcover");
        check(unique(lawnImage,32,28,236,130)>35,
                "Close lawn should contain stable blades, flecks and maintenance bands");

        var bedImage=new BufferedImage(240,130,BufferedImage.TYPE_INT_ARGB);
        Graphics2D beds=bedImage.createGraphics();
        beds.translate(-980,-820);
        CampusPlanting.beds(beds,new Rectangle2D.Double(980,820,240,130));
        beds.dispose();
        check(opaque(bedImage)>500,"Surveyed planting beds should be part of the terrain pass");

        var trees=new BufferedImage(360,130,BufferedImage.TYPE_INT_ARGB);
        Graphics2D crowns=trees.createGraphics();
        for(int i=0;i<12;i++) {
            crowns.translate(28,0);
            crowns.translate(0,112);
            CampusInk.tree(crowns,0,118+i*37,219+i*19);
            crowns.translate(0,-112);
        }
        crowns.dispose();
        check(unique(trees,0,0,trees.getWidth(),trees.getHeight())>80,
                "Campus trees should retain multiple crown and seasonal tones");
        System.out.println("PASS: clipped textured lawns, visible planting beds and varied tree crowns");
    }

    private static int unique(BufferedImage image,int x,int y,int width,int height) {
        var colors=new HashSet<Integer>();
        for(int py=y;py<y+height;py++) for(int px=x;px<x+width;px++)
            colors.add(image.getRGB(px,py));
        return colors.size();
    }

    private static int opaque(BufferedImage image) {
        int count=0;
        for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++)
            if((image.getRGB(x,y)>>>24)!=0) count++;
        return count;
    }

    private static void check(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
    }
}
