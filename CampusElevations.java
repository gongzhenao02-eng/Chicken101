import java.awt.*;
import java.awt.geom.*;

/** Painted elevations for the second campus survey, clipped by the caller to each actual footprint. */
final class CampusElevations {
    private static final Color CHALK = new Color(0xe8e5da), RECESS = new Color(0x435861);
    private static final Color METAL = new Color(0x909d9c), RED = new Color(0xa94a43);

    private CampusElevations() {}

    static void sports(Graphics2D g, double w, double h) {
        FieldArchitecture.box(g, CampusSurfaces.ROOF, 0, 0, w, h);
        // The white projecting screen wraps the long horizontal louvres; the end bay remains glazed.
        double top = h*.28, screenHeight=h*.39;
        FieldArchitecture.glass(g, 1,h*.64,w-2,h*.34,7.4,false);
        FieldArchitecture.box(g, CHALK, 3,top,w*.83,screenHeight);
        FieldArchitecture.box(g, RECESS, 7,top+3,w*.80-4,screenHeight-6);
        for(double y=top+4;y<top+screenHeight-3;y+=1.8) {
            FieldArchitecture.box(g, METAL,7,y,w*.80-4,.53);
        }
        FieldArchitecture.box(g,new Color(0x819ba4),w*.45,top+2,w*.19,screenHeight-4);
        for(double x=w*.45;x<w*.64;x+=5.4) FieldArchitecture.box(g,CHALK,x,top+2,.38,screenHeight-4);
        FieldArchitecture.glass(g,w*.86,top-2,w*.14-2,h-top,8.5,true);
        FieldArchitecture.box(g,CHALK,0,h-6,w*.86,1.4);
        for(double x=10;x<w*.85;x+=16) FieldArchitecture.box(g,CHALK,x,h-12,.95,12);
    }

    static void institute(Graphics2D g,double w,double h) {
        FieldArchitecture.box(g,CampusSurfaces.LIMESTONE,0,0,w,h);
        for(double y=6;y<h;y+=22) {
            FieldArchitecture.glass(g,1,y,w-2,14,6.2,false);
            FieldArchitecture.box(g,CHALK,0,y-1,w,1.6);
            for(double x=6;x<w;x+=18) FieldArchitecture.box(g,CHALK,x,y,1.6,14);
        }
        // Set-back glazing behind an open architectural frame.
        double left=w*.16, width=w*.53, y=h-36;
        FieldArchitecture.glass(g,left,y,width,27,7,true);
        FieldArchitecture.box(g,RECESS,left,y+1,width,1.5);
        for(double py=y+3;py<y+11;py+=1.6) FieldArchitecture.box(g,METAL,left,py,width,.5);
        FieldArchitecture.box(g,CHALK,left-2,y-1,2.2,31);
        FieldArchitecture.box(g,CHALK,left+width,y-1,2.2,31);
    }

    static void housing(Graphics2D g,double w,double h, boolean redLobby) {
        FieldArchitecture.box(g,CampusSurfaces.LIMESTONE,0,0,w,h);
        // Separate inset window boxes, each with a deep sill and a reflected upper pane.
        for(double y=3;y<h-3;y+=11.8) {
            for(double x=3;x<w-3;x+=10.6) {
                FieldArchitecture.box(g,METAL,x+.65,y+.85,7.6,6.6);
                FieldArchitecture.box(g,CHALK,x,y,7.7,6.8);
                FieldArchitecture.box(g,RECESS,x+.8,y+.65,6.1,4.8);
                FieldArchitecture.box(g,new Color(0x95adb0),x+1.05,y+1.25,5.65,2.9);
                FieldArchitecture.box(g,METAL,x+4,y+.75,.33,4.3);
            }
        }
        if(redLobby) {
            // An interpretation of the photographed G/H motif, not a letter-to-quad assignment.
            double x=w*.72, y=h-32;
            FieldArchitecture.box(g,new Color(0x793f40),x+1,y+2,23,30);
            FieldArchitecture.box(g,RED,x,y,23,29);
            FieldArchitecture.glass(g,x+2.2,y+2.4,18.5,23,4.4,false);
            FieldArchitecture.box(g,new Color(0xdc7864),x,y,23,.7);
        }
    }

    static void fins(Graphics2D g,double x,double y,double w,double h,double pitch) {
        for(double offset=0;offset<w;offset+=pitch) {
            FieldArchitecture.box(g,RECESS,x+offset+.55,y,1.15,h);
            FieldArchitecture.box(g,CHALK,x+offset,y,.75,h);
        }
    }
}
