import java.awt.*;
import java.awt.geom.*;

/** Site-specific paving, boardwalk joinery and furnishings from the second outdoor survey. */
final class SurveyWalks {
    private static final Color RAIL=new Color(0x735848), SUN=new Color(0xc5a486);
    private static final Color STEEL=new Color(0x526a6b), PALE=new Color(0xe2ded0);
    private SurveyWalks() {}

    static void ground(Graphics2D g,Rectangle2D view) {
        CampusPlanting.beds(g,view);
        if(view.intersects(235,890,58,133)) {
            // A west-bank promenade distinct from the stone walks to the pavilion.
            deck(g,249,898,259,946,true,false);
            deck(g,259,946,279,1009,false,true);
        }
        if(view.intersects(968,645,253,216)) {
            for(int x:new int[]{1014,1047,1136,1161}) brace(g,x,729);
            for(int x:new int[]{1027,1053,1107,1130,1154}) brace(g,x,848+(x%4)*1.4);
            seating(g,1048,681); seating(g,1132,714);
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
                seating(g,x+49,390);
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
            // Wire mesh and its top rail at the already-mapped west court.
            fence(g,326,894,48);
            seating(g,310,929);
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
        if(view.intersects(1229,742,81,269)) towerTerrace(g);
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
        double cx=CampusMapDetails.TOWER_X,cy=CampusMapDetails.TOWER_Y;
        for(int ring=21;ring<=46;ring+=4) {
            Ellipse2D band=new Ellipse2D.Double(cx-ring,cy-ring*.40,2*ring,.80*ring);
            g.setColor(new Color(123,139,139,120));g.setStroke(new BasicStroke(.39f));g.draw(band);
        }
        for(int joint=0;joint<36;joint++) {
            double a=joint*Math.PI/18,c=Math.cos(a),s=Math.sin(a)*.4;
            line(g,new Color(101,121,120,94),.23,cx+21*c,cy+21*s,cx+46*c,cy+46*s);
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

    private static void deck(Graphics2D target,double ax,double ay,double bx,double by,boolean start,boolean end) {
        Graphics2D g=(Graphics2D)target.create();
        double len=Point2D.distance(ax,ay,bx,by);
        g.translate(ax,ay); g.rotate(Math.atan2(by-ay,bx-ax));
        rect(g,RAIL,0,-3.6,len,7.2);
        for(double x=.12;x<len;x+=.96) {
            int grain=(int)(x*37)%16;
            rect(g,new Color(163+grain,132+grain,108+grain),x,-3.45,Math.min(.85,len-x),6.9);
        }
        for(int side:new int[]{-1,1}) {
            double from=start?1:0,to=end?len-1:len;
            line(g,new Color(64,66,53,80),.5,from,side*3+1,to,side*3+1);
            line(g,RAIL,.52,from,side*3.35,to,side*3.35);
            line(g,SUN,.17,from,side*3.2,to,side*3.2);
            for(double x=from;x<to;x+=5.2) {
                rect(g,RAIL,x,side*3.35-.5,.65,1.2);
                rect(g,SUN,x,side*3.35-.5,.42,.42);
            }
        }
        g.dispose();
    }

    private static void seating(Graphics2D g,double x,double y) {
        rect(g,new Color(64,70,62,55),x+.7,y+.8,7,2.9);
        rect(g,STEEL,x+.7,y+1,1,2.3);rect(g,STEEL,x+5.4,y+1,1,2.3);
        for(int i=0;i<4;i++)rect(g,i==0?SUN:RAIL,x,y+i*.52,7,.38);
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

    private static void fence(Graphics2D g,double x,double y,double len) {
        Graphics2D d=(Graphics2D)g.create();
        d.translate(x,y);
        d.clip(new Rectangle2D.Double(-1,0,2,len));
        for(double py=-3;py<len+3;py+=1.25) {
            line(d,STEEL,.14,-1,py,1,py+2);
            line(d,STEEL,.14,-1,py+2,1,py);
        }
        line(d,STEEL,.35,-.9,0,-.9,len);
        for(double py=0;py<len;py+=6)rect(d,STEEL,-1,py,2,.45);
        d.dispose();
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
