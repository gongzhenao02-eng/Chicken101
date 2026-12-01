import java.awt.*;
import java.awt.geom.*;

/** Site-specific paving, boardwalk joinery and furnishings from the second outdoor survey. */
final class SurveyWalks {
    private static final Color RAIL=new Color(0x735848), SUN=new Color(0xc5a486);
    private static final Color STEEL=new Color(0x526a6b), PALE=new Color(0xe2ded0);
    private SurveyWalks() {}

    static void ground(Graphics2D g,Rectangle2D view) {
        CampusPlanting.beds(g,view);
        CampusFurnishings.draw(g,view);
        if(view.intersects(968,645,253,216)) {
            for(int x:new int[]{1014,1047,1136,1161}) brace(g,x,729);
            for(int x:new int[]{1027,1053,1107,1130,1154}) brace(g,x,848+(x%4)*1.4);
            bikeRacks(g,1178,640);
        }
        if(view.intersects(1200,675,124,41)) {
            // Slim inlaid bands and a drain along the community-centre forecourt.
            for(int i=0;i<5;i++) rect(g,new Color(0x909794),1223,675+i*2.3,80,.26);
            drainage(g,1210,689,41);
        }
        if(view.intersects(1011,379,410,66)) {
            for(int x:new int[]{1028,1238}) {
                for(int i=0;i<5;i++) rect(g,new Color(0x808684),x+i*9,385,2.3,12);
            }
        }
        if(view.intersects(390,325,580,61)) {
            crossing(g,781,368,0);
            bikeRacks(g,676,348);
            drainage(g,859,359,46);
        }
        if(view.intersects(1160,180,548,70)) {
            crossing(g,1460,194,0);
            drainage(g,1167,235,41);
        }
        if(view.intersects(267,852,150,146)) {
            brace(g,301,947); brace(g,324,947);
        }
        if(view.intersects(398,866,424,174)) {
            for(int x:new int[]{461,484,535,634,659,735}) brace(g,x,1003);
            drainage(g,621,1009,73);
            crossing(g,810,875,Math.PI/2);
        }
        if(view.intersects(1360,655,315,46)) {
            for(int x:new int[]{1395,1422,1592,1618}) brace(g,x,675);
            bikeRacks(g,1638,675);
            drainage(g,1505,670,31);
        }
        if(view.intersects(1179,847,48,45)) avenueCorner(g);
        if(view.intersects(1229,742,81,269)) towerTerrace(g);
    }

    private static void avenueCorner(Graphics2D g) {
        // The east-west granite walk ends at the north-south avenue, beside the civic lawn.
        rect(g,CampusSurfaces.GRANITE,1180,862,30,14);
        rect(g,CampusSurfaces.GRANITE,1212,847,14,45);
        rect(g,CampusSurfaces.LIMESTONE,1207.5,861.7,10.4,14.6);
        rect(g,PALE,1209.6,862,2.4,14);
        for(double y=847;y<892;y+=5.5) {
            line(g,new Color(122,133,132),.21,1212,y,1226,y);
        }
        line(g,STEEL,.36,1212,847,1212,860.7);
        line(g,STEEL,.36,1212,877.3,1212,892);
        for(double x=1181;x<1210;x+=5.2) {
            line(g,new Color(135,145,143),.21,x,862,x,876);
        }
    }

    private static void towerTerrace(Graphics2D target) {
        Graphics2D g=(Graphics2D)target.create();
        // Grass stripes and a cut stone curb frame the view towards the landmark from the south gate.
        for(int y=751;y<949;y+=15) rect(g,new Color(112,143,90,32),1239,y,61,7.5);
        for(int side:new int[]{1235,1303}) {
            for(int y=752;y<950;y+=14) {
                rect(g,new Color(0x899590),side,y,.85,1.45);
                rect(g,PALE,side,y,.52,.8);
            }
        }
        g.clip(new Rectangle2D.Double(1234,957,72,51));
        // Large triangular stone inlays seen in the survey frame looking across the square.
        // The module is an approximation; leave quiet paving around the tower shoes.
        for(int row=0; row<4; row++) {
            double y=956+row*14;
            for(int col=-1; col<4; col++) {
                double x=1230+col*28+(row%2)*14;
                g.setColor(new Color(161,163,152,70));
                g.fill(CampusInk.path(x,y,x+28,y,x+14,y+14));
                g.setColor(new Color(252,243,217,115));
                g.fill(CampusInk.path(x+28,y,x+23.5,y+4.5,x+16,y+12));
            }
        }
        for(int y=957;y<1010;y+=3) {
            line(g,new Color(108,121,119,50),.17,1234,y,1306,y);
            for(int x=1233+(y%2)*4;x<1307;x+=9)
                line(g,new Color(108,121,119,45),.15,x,y,x,y+3);
        }
        g.dispose();
    }

    private static void brace(Graphics2D g,double x,double y) {
        // Staked young trees in square soil openings. Shadows lie on the paving.
        rect(g,new Color(0x8e9173),x-2.5,y-1,5,3.7);
        line(g,new Color(73,80,66,62),.42,x,y+1,x+6,y+3);
        line(g,new Color(0x7d7262),.50,x,y+1,x-.3,y-8);
        line(g,PALE,.42,x,y+.7,x-.08,y-2);
        for(int side:new int[]{-1,1}) {
            line(g,RAIL,.23,x+side*2.1,y+1.6,x,y-4.5);
            line(g,RAIL,.25,x-.2,y-5.4,x+side*2.6,y-8);
            line(g,RAIL,.17,x+side*1.65,y-7.15,x+side*1.5,y-9.2);
        }
        for(int j=0;j<10;j++) {
            double angle=j*2.4+x, radius=1.5+.8*Math.sin(x+j);
            g.setColor(j%3==0?new Color(169,133,68,180):new Color(116,135,81,180));
            g.fill(new Ellipse2D.Double(x+Math.cos(angle)*radius-.9,y-8+Math.sin(angle)*radius,1.75,1.05));
        }
    }

    // The west walk uses timber. The separate pavilion crossing retains its stone deck.
    private static final double[][] WEST_WALK = {{249,898},{259,946},{279,1009}};
    private static final Rectangle2D WALK_VIEW = new Rectangle2D.Double(239,889,49,129);
    private static final java.util.List<CampusRail> TIMBER_RAILS = timberRails();

    private static java.util.List<CampusRail> timberRails() {
        var rails = new java.util.ArrayList<CampusRail>();
        for(int i=1;i<WEST_WALK.length;i++) {
            double ax=WEST_WALK[i-1][0],ay=WEST_WALK[i-1][1],bx=WEST_WALK[i][0],by=WEST_WALK[i][1];
            double length=Point2D.distance(ax,ay,bx,by), nx=-(by-ay)/length, ny=(bx-ax)/length;
            for(int side:new int[]{-1,1}) {
                rails.add(new CampusRail(ax+side*3.55*nx,ay+side*3.55*ny,
                        bx+side*3.55*nx,by+side*3.55*ny,CampusRail.Material.TIMBER));
            }
        }
        return java.util.List.copyOf(rails);
    }

    static void addDeckRails(java.util.List<Shape> solids) {
        TIMBER_RAILS.forEach(rail -> solids.add(rail.footprint()));
    }

    static void drawRailInFrontOf(Graphics2D g,double feetY,Rectangle2D view) {
        if (!view.intersects(WALK_VIEW)) return;
        for(CampusRail rail : TIMBER_RAILS) rail.paint(g,feetY,view);
    }

    static void drawWoodWalk(Graphics2D target, Rectangle2D view) {
        if (!view.intersects(WALK_VIEW)) return;
        for (int i=1;i<WEST_WALK.length;i++) {
            double ax=WEST_WALK[i-1][0],ay=WEST_WALK[i-1][1],bx=WEST_WALK[i][0],by=WEST_WALK[i][1];
            Graphics2D g=(Graphics2D)target.create();
            double length=Point2D.distance(ax,ay,bx,by);
            g.translate(ax,ay); g.rotate(Math.atan2(by-ay,bx-ax));
            rect(g,RAIL,-.12,-3.8,length+.24,7.6);
            for(double x=.06;x<length;x+=1.08) {
                int grain=(int)(x*37)%16;
                rect(g,new Color(154+grain,124+grain,103+grain),x,-3.55,Math.min(.98,length-x),7.1);
            }
            // A flush end board marks the change of material, without a rail across the opening.
            rect(g,SUN,i==1 ? 0 : length-.75,-3.8,.75,7.6);
            g.dispose();
        }
        drawRailInFrontOf(target,Double.NEGATIVE_INFINITY,view);
    }

    private static void bikeRacks(Graphics2D g,double x,double y) {
        for(int j=0;j<6;j++) {
            double px=x+j*2.1;
            g.setColor(STEEL); g.setStroke(new BasicStroke(.34f));
            g.draw(new Arc2D.Double(px,y-1.2,1.6,3,0,180,Arc2D.OPEN));
            line(g,STEEL,.3,px,y+.3,px,y+1.7);
            line(g,STEEL,.3,px+1.6,y+.3,px+1.6,y+1.7);
        }
    }

    private static void crossing(Graphics2D target,double x,double y,double angle) {
        Graphics2D g=(Graphics2D)target.create();
        g.translate(x,y);g.rotate(angle);
        for(int i=-3;i<=3;i++)rect(g,PALE,-3.2,i*1.7,6.4,1.05);
        g.dispose();
    }
    private static void drainage(Graphics2D g,double x,double y,double w) {
        rect(g,STEEL,x,y,w,.65);
        for(double dx=0;dx<w;dx+=.86)rect(g,PALE,x+dx,y,.25,.63);
    }
    private static void line(Graphics2D g,Color c,double weight,double x,double y,double xx,double yy) {
        g.setStroke(new BasicStroke((float)weight,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(c);g.draw(new Line2D.Double(x,y,xx,yy));
    }
    private static void rect(Graphics2D g,Paint p,double x,double y,double w,double h) {
        FieldArchitecture.box(g,p,x,y,w,h);
    }
}
