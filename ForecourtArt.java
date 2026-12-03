import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/** Small, cached ground paintings registered to the actual thresholds. Dimensions are in map units. */
final class ForecourtArt {
    private record Patch(Rectangle2D bounds, BufferedImage image, AffineTransform placement) {}
    private final List<Patch> patches = new ArrayList<>();
    private static final int DENSITY = 9;
    private static final Color LIMESTONE = new Color(218,211,188), GRANITE = new Color(193,193,180),
        KERB = new Color(141,148,137), JOINT = new Color(120,128,121,126);
    ForecourtArt(CampusWorld world) {
        register(CampusPerimeter.SOUTH.x(),CampusPerimeter.SOUTH.y(),-43,-43,66,100,ForecourtArt::gate);
        register(CampusMapDetails.TOWER_X,CampusMapDetails.TOWER_Y,-68,-29,134,47,ForecourtArt::plaza);
        for(var d:world.doors) {
            if(d.side()!=CampusDoors.Side.SOUTH)continue;
            var model=CampusGeometryData.layer(d.building());
            if(model==null)continue;
            Consumer<Graphics2D> site=switch(model.id()){
                case "11" -> ForecourtArt::library;
                case "03" -> ForecourtArt::innovation;
                case "12" -> ForecourtArt::sport;
                case "15AB" -> ForecourtArt::bikeCourt;
                case "15CD" -> ForecourtArt::commonCourt;
                default -> null;
            };
            if(site!=null)register(d.x(),d.y(),-66,-4,130,64,site);
        }
    }
    private void register(double x,double y,int left,int top,int width,int height,Consumer<Graphics2D> paint){
        var image=new BufferedImage(width*DENSITY,height*DENSITY,BufferedImage.TYPE_INT_ARGB_PRE);
        var g=image.createGraphics();
        g.scale(DENSITY,DENSITY);g.translate(-left,-top);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        paint.accept(g);g.dispose();
        // Most registered forecourt canvases contain large transparent margins.
        // Trim only zero-alpha pixels and retain a two-texel bilinear gutter.
        int pixelWidth=image.getWidth(), pixelHeight=image.getHeight();
        int[] pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        int firstX=pixelWidth, firstY=pixelHeight, lastX=-1, lastY=-1;
        for (int py=0;py<pixelHeight;py++) {
            for (int px=0;px<pixelWidth;px++) {
                if ((pixels[py*pixelWidth+px]>>>24)==0) continue;
                firstX=Math.min(firstX,px); firstY=Math.min(firstY,py);
                lastX=Math.max(lastX,px); lastY=Math.max(lastY,py);
            }
        }
        if (lastX<0) return;
        firstX=Math.max(0,firstX-2); firstY=Math.max(0,firstY-2);
        lastX=Math.min(pixelWidth-1,lastX+2); lastY=Math.min(pixelHeight-1,lastY+2);
        int croppedWidth=lastX-firstX+1,croppedHeight=lastY-firstY+1;
        var crop=new BufferedImage(croppedWidth,croppedHeight,BufferedImage.TYPE_INT_ARGB_PRE);
        crop.getRaster().setRect(image.getRaster().createChild(firstX,firstY,croppedWidth,croppedHeight,0,0,null));
        double px=x+left+firstX/(double)DENSITY,py=y+top+firstY/(double)DENSITY;
        var tx=AffineTransform.getTranslateInstance(px,py);
        tx.scale(1.0/DENSITY,1.0/DENSITY);
        patches.add(new Patch(new Rectangle2D.Double(px,py,croppedWidth/(double)DENSITY,
                croppedHeight/(double)DENSITY),crop,tx));
    }
    void draw(Graphics2D g,Rectangle2D view){
        for(var patch:patches)if(view.intersects(patch.bounds)){
            g.drawImage(patch.image,patch.placement,null);
        }
    }
    private static Shape polygon(double... xy){return CampusInk.path(xy);}
    private static void line(Graphics2D g,Color color,double width,double x,double y,double xx,double yy){
        g.setColor(color);g.setStroke(new BasicStroke((float)width));g.draw(new Line2D.Double(x,y,xx,yy));
    }
    private static void paving(Graphics2D target,Shape area,Color stone,double angle,double course){
        var g=(Graphics2D)target.create();g.clip(area);g.setColor(stone);g.fill(area);
        g.rotate(angle);
        for(int j=-40;j<=40;j++) {
            double y=j*course;
            line(g,JOINT,.14,-140,y,140,y);
            line(g,new Color(249,242,215,132),.14,-140,y+.22,140,y+.22);
            for(double x=-140+(j%2)*course; x<141; x+=2*course){
                line(g,JOINT,.14,x,y,x,y+course);
                if(Math.floorMod(j+(int)(x/course),7)==0){
                    g.setColor(new Color(247,228,193,38));
                    g.fill(new Rectangle2D.Double(x+.2,y+.3,course*2-.2,course-.3));
                }
            }
        }
        g.dispose();
        target.setStroke(new BasicStroke(.62f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        target.setColor(KERB);target.draw(area);
    }
    private static void bed(Graphics2D target,Shape area,int seed,boolean flowering){
        var g=(Graphics2D)target.create();
        g.setColor(new Color(113,116,92));g.setStroke(new BasicStroke(1.2f));g.draw(area);
        g.setColor(new Color(103,124,83));g.fill(area);g.clip(area);
        var random=new Random(seed);var b=area.getBounds2D();
        for(int i=0;i<b.getWidth()*b.getHeight()*.85;i++){
            double x=b.getX()+random.nextDouble()*b.getWidth(),y=b.getY()+random.nextDouble()*b.getHeight();
            double r=.48+random.nextDouble()*.8;
            g.setColor(i%3==0?new Color(86,106,75):new Color(139,150,98));
            g.fill(new Ellipse2D.Double(x,y,r*1.8,r));
            if(flowering && i%6==0){
                g.setColor(i%12==0?new Color(214,177,149):new Color(219,203,162));
                g.fill(new Ellipse2D.Double(x,y-.2,.76,.52));
            }
        }
        g.dispose();
    }
    private static void gate(Graphics2D g){
        Path2D lane=new Path2D.Double();
        lane.moveTo(-8,55);lane.lineTo(-8,2);lane.curveTo(-8,-4,-23,-8,-24,-18);
        lane.lineTo(-24,-30);lane.quadTo(-24,-35,-29,-36);lane.lineTo(-12,-36);
        lane.quadTo(-17,-33,-17,-28);lane.lineTo(-17,-19);
        lane.curveTo(-17,-12,-.5,-8,-.5,0);lane.lineTo(-.5,55);lane.closePath();
        g.setColor(new Color(111,121,117));g.fill(lane);
        paving(g,polygon(.1,46,.1,-5,6,-13,8,-20,18,-20,21,-16,21,-7,8,-6,7,46),LIMESTONE,0,2.8);
        line(g,new Color(235,220,175),.5,-7.6,45,-7.6,0);
        for(int y=2;y<=5;y+=3){
            g.setColor(new Color(226,222,196));g.fill(new Rectangle2D.Double(-7.1,y,5.6,1.1));
        }
        g.setColor(new Color(233,228,202));
        g.fill(polygon(-4.1,19,-4.1,13,-5.8,13,-3.8,9,-1.7,13,-3.1,13,-3.1,19));
        line(g,new Color(163,140,99),.72,5.2,-4,5.2,46);
        paving(g,polygon(-42,-10,-32,-16,-23,-10,-10,-4,-13,0,-42,0),GRANITE,0,2.6);
    }
    private static void plaza(Graphics2D g){
        Shape west=new RoundRectangle2D.Double(-61,-15,43,26,10,10);
        paving(g,west,LIMESTONE,0,3.0);
        bed(g,new RoundRectangle2D.Double(-59,-13,36,6,5,5),83,true);
        bed(g,new Ellipse2D.Double(-33,-4.6,8,7.5),118,false);
        bed(g,new Ellipse2D.Double(-53,-4.6,8,7.5),98,false);
        var east=polygon(17,13,17,4,26,-1,28,-14,50,-20,58,-14,53,0,45,7,30,7,24,13);
        paving(g,east,GRANITE,-.30,3.4);
        bed(g,polygon(28,-5,34,-14,48,-18,53,-14,48,-9,41,-6),464,true);
        line(g,new Color(113,128,120),.9,18,9,27,4);
    }
    private static void library(Graphics2D g){
        paving(g,polygon(-55,5,-45,2,-23,2,-15,5,12,5,18,2,42,2,47,8,43,17,11,17,
                8,25,-7,25,-10,17,-47,18,-55,13),LIMESTONE,0,3.1);
        for(int x:new int[]{-30,34})
            bed(g,new Ellipse2D.Double(x-3.3,5,6.6,5.8),305+x,false);
        bed(g,polygon(26,15,34,12,44,10,44,15,37,17,27,17),137,true);
        line(g,new Color(95,108,104),.54,-52,15,-46,16.8);
        line(g,new Color(95,108,104),.54,-46,16.8,-10,15.8);
        line(g,new Color(95,108,104),.54,-10,15.8,-7,24);
    }
    private static void innovation(Graphics2D g){
        paving(g,polygon(-43,5,42,5,51,12,43,22,17,22,-1,42,-12,42,4,21,-39,20,-46,14),
                GRANITE,-.15,3.2);
        bed(g,polygon(-42,8,-30,7,-24,12,-26,14,-42,14),12,true);
        bed(g,new Rectangle2D.Double(24,7,16,4),242,false);
        line(g,new Color(226,220,191),.8,-6,41.5,12,20);
    }
    private static void sport(Graphics2D g){
        paving(g,polygon(-55,5,-18,5,-12,10,-17,20,-48,20,-55,16),GRANITE,0,3.5);
        paving(g,polygon(10,5,42,5,45,11,39,18,11,18),LIMESTONE,0,3.5);
        for(int i=0;i<3;i++)line(g,new Color(163,125,97),.5,-51,16+i,-20,16+i);
        bed(g,polygon(33,16,42,12,45,12,42,17,35,18),125,false);
    }
    private static void bikeCourt(Graphics2D g){
        paving(g,polygon(-44,5,-13,5,-11,15,-15,18,-41,18,-45,14),GRANITE,0,2.8);
        paving(g,polygon(-8,3,8,3,10,19,6,24,-6,24,-8,18),LIMESTONE,0,3.1);
        for(int x=-39;x<-15;x+=5)line(g,new Color(241,230,193),.34,x,8,x+1.6,14);
        bed(g,polygon(14,13,28,10,39,10,39,14,26,16,16,16),222,true);
    }
    private static void commonCourt(Graphics2D g){
        paving(g,new RoundRectangle2D.Double(-32,4,37,17,9,9),LIMESTONE,Math.PI/6,2.7);
        bed(g,new Ellipse2D.Double(-32,5,8,12),821,true);
    }
}
