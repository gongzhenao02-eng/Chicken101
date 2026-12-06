import java.awt.*;
import java.awt.geom.*;

/** Door-relative material changes at public thresholds. All walking positions come from CampusDoors. */
final class LobbyArt {
    enum Kind { LIBRARY, ACADEMIC, RED_FRAME, RESIDENTIAL }
    private static final Color STONE = new Color(209,207,194), EDGE = new Color(248,228,195);
    private static final Color SOFFIT = new Color(67,80,86), GLASS = new Color(102,134,145);
    private static final Color BRONZE = new Color(151,134,110), DARK = new Color(49,65,72);
    private static final Color RED = new Color(151,59,54), RED_LIT = new Color(196,88,70);
    private static final Color PAVER = new Color(169,174,165), INLAY = new Color(107,118,117);

    private LobbyArt() { }

    static Kind kind(CampusDoors.Door door) {
        return switch (door.building().name) {
            case "Library" -> Kind.LIBRARY;
            case "Academic Building" -> Kind.ACADEMIC;
            case "Undergraduate Student Residence Courtyard II", "Undergraduate Student Residence Courtyard IV" ->
                (door.side()==CampusDoors.Side.SOUTH || door.side()==CampusDoors.Side.NORTH) ? Kind.RED_FRAME : Kind.RESIDENTIAL;
            case "Undergraduate Student Residence Courtyard I", "Undergraduate Student Residence Courtyard III",
                    "Residence Hall", "Graduate Student Center", "Faculty Residence Quad",
                    "Employee Center Courtyard I", "Employee Center Courtyard II" -> Kind.RESIDENTIAL;
            default -> null;
        };
    }

    private static Graphics2D local(Graphics2D target, CampusDoors.Door door, boolean inside) {
        Graphics2D g=(Graphics2D)target.create();
        g.translate(inside ? door.planX() : door.x(), inside ? door.planY() : door.y());
        var side=door.side();
        g.transform(new AffineTransform(side.dy,-side.dx,side.dx,side.dy,0,0));
        return g;
    }

    private static double halfWidth(Kind kind) {
        return switch (kind) { case LIBRARY -> 11.2; case ACADEMIC -> 9.8; case RED_FRAME -> 7.4; case RESIDENTIAL -> 5.9; };
    }

    static void approach(Graphics2D target, CampusDoors.Door door, Kind kind) {
        Graphics2D g=local(target,door,false);
        double w=halfWidth(kind), depth=kind==Kind.RESIDENTIAL ? 6.8 : 9.2;
        box(g,PAVER,-w-.8,-.1,2*w+1.6,depth+.7);
        box(g,CampusSurfaces.GRANITE,-w-.65,0,2*w+1.30,depth+.2);
        if(kind==Kind.RED_FRAME) {
            // The paired paving strips are visible between G and H in the outdoor survey.
            for(double x=-w+1;x<w;x+=4.4) box(g,INLAY,x,1.4,.83,depth-1.5);
        } else {
            box(g,STONE,-w+.55,1.2,2*w-1.1,2.1);
            box(g,new Color(113,122,117),-w+.5,3.18,2*w-1,.32);
        }
        box(g,new Color(72,85,85),-w+.5,depth-1.1,2*w-1,.45);
        for(double x=-w+1;x<w-.7;x+=1.15) box(g,PAVER,x,depth-1.1,.23,.45);
        g.dispose();
    }

    static void exterior(Graphics2D target, CampusDoors.Door door, Kind kind) {
        exterior(target,door,kind,1);
    }

    static void exterior(Graphics2D target, CampusDoors.Door door, Kind kind, double elevation) {
        Graphics2D clipped=(Graphics2D)target.create();
        clipped.clip(door.building().shape);
        Graphics2D pane=local(clipped,door,false);
        clipped.dispose();
        pane.scale(1,elevation);
        double w=halfWidth(kind);
        boolean red=kind==Kind.RED_FRAME;
        double h=switch(kind) { case RED_FRAME -> 16; case LIBRARY -> 10.6; case ACADEMIC -> 8.1; case RESIDENTIAL -> 6.6; };
        // Clip the facade to its own wing. The apron belongs to the walkable side of the threshold.
        box(pane,SOFFIT,-w,-h,2*w,h);
        box(pane,red ? RED : STONE,-w,-h,2*w,1.1);
        box(pane,red ? RED_LIT : EDGE,-w,-h,2*w,.36);
        box(pane,red ? RED : STONE,-w,-h+.8,1.35,h-.8);
        box(pane,red ? RED : STONE,w-1.35,-h+.8,1.35,h-.8);
        box(pane,red ? new Color(102,53,54) : BRONZE,-w+1.35,-h+1.1,2*w-2.7,1.25);
        var glass=new GradientPaint(0,(float)(-h+2),new Color(158,176,174),.1f,-.6f,new Color(75,97,106));
        box(pane,glass,-w+1.5,-h+2.3,2*w-3,h-2.3);
        box(pane,new Color(207,180,135,140),-w+1.6,-h*.49,2*w-3.2,.48);
        for(double x : new double[]{-w+2.15,-3.6,0,3.6,w-2.3}) {
            box(pane,SOFFIT,x,-h+2.25,.38,h-2.4);
            box(pane,new Color(197,202,186),x+.38,-h+2.25,.15,h-2.4);
        }
        box(pane,DARK,-3.5,-4.3,7,4.3);
        box(pane,new Color(118,139,135),-3.25,-4.1,6.5,1.05);
        if(kind==Kind.LIBRARY) {
            for (int side : new int[]{-1, 1}) {
                for (double offset = 4.5; offset < w - 2; offset += 1.45) {
                    double x = side * offset;
                    box(pane,DARK,x,-h+2,.58,h-2.2);
                    box(pane,new Color(157,176,177),x,-h+2.15,.15,h-2.35);
                }
            }
        }
        pane.dispose();
    }

    static void glow(Graphics2D target, CampusDoors.Door door, Kind kind) {
        Graphics2D g=local(target,door,false);
        double w=halfWidth(kind);
        g.clip(CampusInk.path(-w+.8,-2.1,w-.8,-2.1,w-.45,5.5,w-2.2,8.2,-w*.57,8.2,-w+1,4.1));
        g.setPaint(new GradientPaint(0,-1.5f,new Color(249,192,116,151),0,8.4f,new Color(249,188,110,0)));
        g.fill(new Rectangle2D.Double(-w,-2.2,w*2,11));
        for(double x : new double[]{-3.7,3.5}) box(g,new Color(248,216,159,186),x,-2.0,.32,2);
        g.dispose();
    }

    static void interior(Graphics2D target,CampusDoors.Door door,Kind kind) {
        Graphics2D g=local(target,door,true);
        double w=halfWidth(kind), depth=kind==Kind.RESIDENTIAL ? 8.3 : 12;
        // Light rakes in through the two side panes. Each jamb breaks its own reflection.
        for(int side:new int[]{-1,1}) {
            double x=side*(w*.65);
            g.setPaint(new GradientPaint(0,-3,new Color(240,216,171,135),1,(float)-depth*1.8f,
                    new Color(229,215,187,0)));
            g.fill(CampusInk.path(x-2,-1,x+1.8,-1,x+4,-depth*1.8,x-2.6,-depth*1.8));
        }
        // A flush runner leads through the door, with side glazing and reflected linear ceiling lights.
        box(g,new GradientPaint(0,0,new Color(172,181,176),0,(float)-depth,new Color(197,198,183)),
                -w,-depth,w*2,depth);
        box(g,BRONZE,-w,-depth,w*2,.28);
        for(double j=-depth+2.8;j<0;j+=3.7) box(g,new Color(138,150,145),-w,j,w*2,.19);
        box(g,new Color(94,109,103),-3.3,-8.5,6.6,6.5);
        for(double j=-8.25;j<-2.1;j+=.69) box(g,new Color(134,141,128),-3.15,j,6.3,.19);
        for(int sign:new int[]{-1,1}) {
            double x=sign*w;
            box(g,GLASS,x-1.0,-3,1.9,3.5);
            box(g,new Color(223,215,185),x-.95,-2.7,.28,2.8);
            box(g,new Color(246,233,193,132),x*.7,-depth+1,.35,depth*.55);
            box(g,new Color(246,231,188,107),x*.7+.45,-depth+1.4,.6,depth*.32);
        }
        g.dispose();
    }

    private static void box(Graphics2D g,Paint paint,double x,double y,double w,double h) {
        FieldArchitecture.box(g,paint,x,y,w,h);
    }
}
