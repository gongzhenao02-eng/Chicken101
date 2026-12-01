import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Small ink-and-gouache plant studies. Sprites are painted once and anchored in world coordinates. */
final class CampusPlanting {
    private static final BufferedImage[] STUDIES = new BufferedImage[16];
    static {
        for (int i=0;i<STUDIES.length;i++) STUDIES[i]=study(i);
    }
    // Beds follow the edges of the public walks. (x, y, length, depth, planting family)
    private static final int[][] BEDS={
        {1008,719,64,8,1},{1090,721,67,6,0},{1007,667,61,7,2},{1112,667,50,6,1},
        {1003,843,70,11,0},{1094,842,81,9,2},{1034,898,57,9,1},{1118,949,59,10,1},
        {1339,855,60,5,1},{1381,680,92,9,1},{1551,682,83,8,1},{1382,727,45,6,0},
        {566,1001,21,6,2},{616,999,52,7,2},{696,997,54,8,1},{855,1002,21,6,1},{905,996,49,7,0},
        {432,881,76,6,1},{663,653,16,5,0},{668,770,12,7,2},{307,869,33,7,0},
        {250,924,26,5,1},{274,993,23,6,0},{279,943,21,7,2},{291,985,31,6,1},
        {183,655,44,6,2},{231,645,42,7,0},{362,350,41,5,0},{502,350,65,6,1},
        {607,352,72,5,0},{734,351,47,5,2},{1185,204,43,5,1},{1503,179,70,5,0},
        {1056,405,28,4,0},{1132,408,46,5,1},{1271,388,52,7,2},{1348,389,45,7,0},
        {1201,750,10,46,0},{1329,898,9,44,1},{1434,993,17,6,2},{1514,854,70,6,0},
        // Small flowering accents at established beds near the square, library and waterfront.
        {1009,848,42,7,3},{1134,846,42,7,3},{1198,904,7,35,3},
        {382,518,42,6,3},{512,518,48,6,3}
    };
    private CampusPlanting() {}

    static void beds(Graphics2D g, Rectangle2D view) {
        for (int[] bed:BEDS) {
            int x=bed[0],y=bed[1],w=bed[2],h=bed[3];
            if(!view.intersects(x-5,y-8,w+10,h+12)) continue;
            var soil=new RoundRectangle2D.Double(x,y,w,h,Math.min(w,h),Math.min(w,h));
            g.setColor(new Color(0x8f9473));
            g.fill(soil);
            Random r=new Random(x*6331L+y);
            int count=Math.max(w,h)/3;
            for(int i=0;i<count;i++) {
                double px=x+1+(w-2)*(w>h ? (i+.5)/count : r.nextDouble());
                double py=y+1+(h-2)*(w>h ? r.nextDouble() : (i+.5)/count);
                paint(g,px,py,bed[4]*4+r.nextInt(4),.72+r.nextDouble()*.52);
            }
        }
    }

    static void paint(Graphics2D g,double x,double y,int index,double size) {
        AffineTransform tx=AffineTransform.getTranslateInstance(x-size*4,y-size*6.5);
        tx.scale(size/8,size/8);
        g.drawImage(STUDIES[index],tx,null);
    }

    /** Isolated blades and flecks at the base of trees; follows the existing tree shadow pass. */
    static void treeFloor(Graphics2D g,double x,double y) {
        int seed=(int)(x*17+y*29);
        g.setColor(new Color(107,91,65,47));
        g.fill(new Ellipse2D.Double(x-4.4,y-1.55,8.8,3.0));
        for(int i=0;i<15;i++) {
            int mixed=Integer.rotateLeft((seed+i*7381)*0x45d9f3b,11);
            double dx=(mixed&255)/255.0*9.2-4.6,dy=((mixed>>>8)&255)/255.0*4-1.6;
            g.setColor((mixed&1)==0 ? new Color(169,135,75,157):new Color(123,102,71,140));
            g.fill(CampusInk.path(x+dx-.24,y+dy,x+dx+.19,y+dy-.15,x+dx+.53,y+dy+.03,x+dx+.05,y+dy+.17));
        }
        // A fraction of the tree pits carry ferns and low groundcover. The
        // deterministic seed keeps the same specimen on every restart.
        if ((seed&3)!=0) {
            for (int i=0;i<5;i++) {
                int mixed=Integer.rotateLeft(seed+i*11939,7);
                double dx=(mixed&255)/255.0*7.2-3.6;
                double dy=((mixed>>>8)&255)/255.0*2.4-.7;
                g.setColor((mixed&1)==0 ? new Color(71,103,69,164) : new Color(111,132,76,154));
                g.setStroke(new BasicStroke(.30f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.draw(new QuadCurve2D.Double(x+dx,y+dy,x+dx+(mixed%3-1)*.7,y+dy-1.2,x+dx+(mixed%5-2)*.42,y+dy-2.0));
            }
        }
    }

    private static BufferedImage study(int index) {
        BufferedImage image=new BufferedImage(64,58,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Random r=new Random(9129+index);
        g.setColor(new Color(39,60,50,54));
        g.fillOval(10,41,50,12);
        if(index<4) {
            // Clipped broadleaf shrubs, with clustered shoots and a cool underside.
            for(int i=0;i<125;i++) {
                double angle=r.nextDouble()*Math.PI*2, radius=Math.sqrt(r.nextDouble());
                double x=30+Math.cos(angle)*radius*23,y=34+Math.sin(angle)*radius*12;
                Color col=CampusInk.mix(new Color(0x3e5848),new Color(0xabba7b),
                        Math.max(.03,Math.min(.95,(47-y)/37+r.nextDouble()*.34)));
                g.setColor(col);
                g.fill(new Ellipse2D.Double(x-3,y-2,4+r.nextDouble()*6,3+r.nextDouble()*4));
            }
        } else if(index<12) {
            boolean grass=index<8;
            for(int i=0;i<(grass?52:36);i++) {
                double foot=17+r.nextDouble()*27, dx=(r.nextDouble()-.5)*54;
                double tip=8+r.nextDouble()*(grass?30:27);
                g.setStroke(new BasicStroke(grass?.85f:1.2f));
                g.setColor(CampusInk.mix(new Color(grass?0x536945:0x5d6341),new Color(grass?0xccba80:0xb78764),r.nextDouble()));
                g.draw(new QuadCurve2D.Double(foot,49,foot+dx*.28,tip+6,foot+dx,tip));
                if(grass && i%3==0) {
                    g.setColor(new Color(224,203,150,205));
                    g.draw(new Line2D.Double(foot+dx*.83,tip+2,foot+dx,tip));
                }
                if(!grass) {
                    g.fill(new Ellipse2D.Double(foot+dx-2,tip,5.5,2.8));
                    g.fill(new Ellipse2D.Double(foot+dx*.62-1,tip+6,5,2.6));
                }
            }
        } else {
            // Low flowering perennials. Their restrained pink, cream and gold
            // accents echo the botanical interface without turning beds into confetti.
            Color[] flowers={new Color(0xdca8b3),new Color(0xf1dfb4),new Color(0xd8ac4a),new Color(0xb7cad8)};
            for(int i=0;i<42;i++) {
                double foot=13+r.nextDouble()*38;
                double top=15+r.nextDouble()*27;
                g.setStroke(new BasicStroke(.72f));
                g.setColor(new Color(76,104,68,195));
                g.draw(new QuadCurve2D.Double(foot,48,foot+(r.nextDouble()-.5)*5,34,foot+(r.nextDouble()-.5)*8,top));
                double blossom=2.0+r.nextDouble()*2.6;
                double bx=foot+(r.nextDouble()-.5)*8;
                g.setColor(flowers[(index+i)%flowers.length]);
                for(int petal=0;petal<5;petal++) {
                    double a=petal*Math.PI*2/5;
                    g.fill(new Ellipse2D.Double(bx+Math.cos(a)*blossom-blossom*.55,
                            top+Math.sin(a)*blossom-blossom*.38,blossom*1.1,blossom*.76));
                }
                g.setColor(new Color(115,86,49,210));
                g.fill(new Ellipse2D.Double(bx-.75,top-.75,1.5,1.5));
            }
        }
        g.dispose();
        return image;
    }
}
