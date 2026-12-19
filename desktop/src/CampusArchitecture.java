import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.Point2D;

/** Photo-based architectural details projected into the existing top-down footprints. */
final class CampusArchitecture {
    static final double CCTE_ENTRY_X = 1254;
    static final double CCTE_THRESHOLD_Y = 661;
    private static final Color STONE_LIGHT = new Color(249, 238, 213);
    private static final Color STONE = new Color(220, 215, 199);
    private static final Color STONE_SHADE = new Color(138, 153, 151);
    private static final Color METAL_LIGHT = new Color(226, 233, 224);
    private static final Color METAL = new Color(170, 199, 199);
    private static final Color METAL_SHADE = new Color(113, 150, 160);
    private static final Color GLASS_LIGHT = new Color(160, 204, 202);
    private static final Color GLASS = new Color(75, 132, 152);
    private static final Color GLASS_SHADE = new Color(46, 76, 96);
    private static final Color EAVE_SHADOW = new Color(53, 80, 97);
    private static final Color SUNLIT_REVEAL = new Color(232, 197, 154);

    private CampusArchitecture() { }

    private interface Facade {
        void draw(Graphics2D g, double width, double height);
    }

    static boolean draw(Graphics2D graphics, String building, Shape footprint, Rectangle2D bounds,
                        Point2D viewer, double scale) {
        if (building.equals("Community Center E")) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.clip(footprint);
            g.translate(bounds.getX(), bounds.getY());
            double doorway = CCTE_ENTRY_X - bounds.getX();
            double distance = viewer == null ? Double.POSITIVE_INFINITY
                    : viewer.distance(CCTE_ENTRY_X, CCTE_THRESHOLD_Y);
            drawCommunityEast(g, bounds.getWidth(), bounds.getHeight(), doorway,
                    scale >= 3 && distance <= 95, scale >= 4.25 && distance <= 34);
            g.dispose();
            return true;
        }
        Facade facade = switch (building) {
            case "Innovation Building" -> FieldArchitecture::innovation;
            case "Academic Building" -> FieldArchitecture::academic;
            case "Conference Center" -> FieldArchitecture::conference;
            case "Service Building I", "Service Building II" -> FieldArchitecture::service;
            case "Residence Hall" -> FieldArchitecture::residence;
            case "Sports Complex" -> CampusElevations::sports;
            case "WHU-DUKE Research Institute" -> CampusElevations::institute;
            case "Undergraduate Student Residence Courtyard II", "Undergraduate Student Residence Courtyard IV",
                    "Undergraduate Student Residence Courtyard I", "Undergraduate Student Residence Courtyard III",
                    "Faculty Residence Quad", "Graduate Student Center", "Employee Center Courtyard I",
                    "Employee Center Courtyard II" -> CampusElevations::housing;
            case "Library" -> CampusArchitecture::drawLibrary;
            case "Administration Building" -> CampusArchitecture::drawAdministration;
            case "Visitor Center" -> CampusArchitecture::drawVisitorCenter;
            case "Community Center W" -> CampusArchitecture::drawCommunityWest;
            default -> null;
        };
        if (facade == null) return false;

        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(footprint);
        g.translate(bounds.getX(), bounds.getY());
        facade.draw(g, bounds.getWidth(), bounds.getHeight());
        if (scale >= 3.0) CampusInk.texture(g, new Rectangle2D.Double(0, 0, bounds.getWidth(), bounds.getHeight()));
        g.dispose();
        return true;
    }

    private static void drawLibrary(Graphics2D g, double w, double h) {
        // The projecting glazed bar and lifted silver blade are visible on the north and south views.
        gradient(g,0,0,w,h,new Color(209,218,212),new Color(141,160,164));
        double ridge=h*.15, soffit=h*.43;
        g.setColor(new Color(75,95,107));
        g.fill(CampusInk.path(0,ridge+3,w*.91,0,w,6,w,soffit,0,soffit+3));
        g.setColor(new Color(220,224,210));
        g.fill(CampusInk.path(0,ridge+1,w*.91,0,w,2,0,ridge+3.2));
        FieldArchitecture.glass(g,1,ridge+4,w-2,soffit-ridge-3,8.5,false);
        band(g,0,soffit,w,1.15,new Color(236,220,190));
        band(g,0,soffit+1.15,w,2.7,EAVE_SHADOW);
        FieldArchitecture.glass(g,5,soffit+4,w-9,h-soffit-10,8.2,false);
        // Louvres wrap the west face. Most of the long lower ribbon remains visible.
        CampusElevations.fins(g,2,soffit+3,w*.23,h-soffit-6,2.2);
        band(g,2,h-5,w-4,2,new Color(74,96,108));
        band(g,1,h-3,w-2,1.6,METAL_LIGHT);
        g.setColor(new Color(244,226,192,116));
        g.setStroke(new BasicStroke(.23f));
        for(double x=10;x<w;x+=12.2) {
            double top=ridge*(1-x/w);
            g.draw(new Line2D.Double(x,top+1.6,x+.75,ridge+3));
        }
    }

    private static void drawAdministration(Graphics2D g, double w, double h) {
        gradient(g, 0, 0, w, h, STONE_LIGHT, STONE);
        // The western face overlooks the main lawn. Framed vertical bays wrap the corner.
        band(g, 0, 9, 24, h - 20, STONE_SHADE);
        for (double y = 11; y < h - 13; y += 5.5) {
            gradient(g, 2, y, 20, 3.9, GLASS_LIGHT, GLASS_SHADE);
            band(g, 1, y + 3.9, 22, 1, STONE_LIGHT);
        }
        band(g, 10, 10, 0.7, h - 22, METAL_LIGHT);
        band(g, 16, 10, 0.8, h - 22, STONE);
        panes(g, 24, 6, w - 30, 10, 5.5, GLASS_LIGHT, GLASS);
        panes(g, 28, h - 23, 19, 16, 4.5, GLASS_LIGHT, GLASS_SHADE);
        band(g, 23, 9, 2.8, h - 30, STONE_LIGHT);
        band(g, 2, h - 11, 25, 2.4, STONE_LIGHT);
        CampusElevations.fins(g,1,10,24,h-23,2.25);
    }

    private static void drawVisitorCenter(Graphics2D g, double w, double h) {
        gradient(g, 0, 0, w, h, STONE_LIGHT, STONE);
        band(g, 6, 5, w - 12, h - 14, new Color(212, 213, 203));
        panes(g, 9, h - 33, w - 18, 14, 5.5, GLASS_LIGHT, GLASS_SHADE);
        band(g, 8, h - 19, w - 16, 15, STONE_SHADE);
        band(g, 7, h - 23, w - 14, 15, new Color(223, 220, 205));
        // The entrance canopy is an open grid of narrow metal members.
        for (double x = 10; x < w - 8; x += 8) {
            band(g, x + 1, h - 25, 1.5, 21, STONE_SHADE);
            band(g, x, h - 26, 1.55, 21, METAL_LIGHT);
        }
        for (double y = h - 24; y < h - 7; y += 2.1) {
            band(g, 7, y, w - 14, 0.45, METAL_SHADE);
        }
        band(g, 6, h - 19, w - 12, 1.35, METAL_SHADE);
        band(g, 6, h - 12, w - 12, 1.5, METAL_LIGHT);
        band(g, 6, h - 6, w - 12, 2, STONE_LIGHT);
    }

    private static void drawCommunityWest(Graphics2D g, double w, double h) {
        gradient(g, 0, 0, w, h, METAL_LIGHT, STONE);
        // A continuous upper frame shades the avenue-facing glazing.
        panes(g, 4, h - 18, w - 19, 12, 6, GLASS_LIGHT, GLASS_SHADE);
        band(g, 7, h - 34, w - 27, 12, METAL_SHADE);
        for (double y = h - 33; y < h - 22; y += 2.2) {
            band(g, 7, y, w - 27, 0.9, METAL_LIGHT);
        }
        band(g, 2, h - 22, w - 17, 4, STONE_LIGHT);
        band(g, 4, h - 12, w - 19, 0.7, METAL_LIGHT);
        band(g, 2, h - 6, w - 14, 2, STONE);
        band(g, 4, 4, w - 30, 2, METAL_LIGHT);
        panes(g,6,7,w*.58,14,6.5,GLASS_LIGHT,GLASS_SHADE);
        band(g,5,6,w*.58+2,1.5,STONE_LIGHT);
    }

    private static void drawCommunityEast(Graphics2D g, double w, double h, double door,
                                          boolean middle, boolean near) {
        // The stepped pale roof and the full-width cantilever identify the wing from the avenue.
        g.setPaint(new GradientPaint(0, 0, STONE_LIGHT, (float) w, (float) h, new Color(188, 195, 188)));
        g.fill(new Rectangle2D.Double(0, 0, w, h));
        band(g, 19, 3.0, w - 22, 1.2, new Color(255, 245, 216));
        band(g, w - 11, 12, 10, h - 12, new Color(166, 178, 178));
        band(g, 0, h - 17, w, 17, STONE_SHADE);

        double west = 39;
        double east = w - 10;
        double top = h - 46;
        double bottom = h - 2.0;

        // Tall outer stone frame. A blue-grey shadow separates the overhang from the glazing below.
        band(g, west, top + 4, east - west, bottom - top - 4, EAVE_SHADOW);
        band(g, west + 7, top + 11, east - west - 14, 14, GLASS);
        g.setColor(EAVE_SHADOW);
        g.fill(CampusInk.path(west+7,top+21, east-7,top+21, east-13,top+28, west+12,top+28));
        band(g, west + 8, top + 28, east - west - 16, bottom - top - 30, GLASS_SHADE);
        band(g, west, top, east - west, 3.4, STONE_LIGHT);
        band(g, west, top + 3.4, 6.5, bottom - top - 3.4, STONE);
        band(g, east - 5.1, top + 3.4, 5.1, bottom - top - 3.4, STONE_SHADE);

        if (middle) {
            panes(g, west + 7, top + 11, east - west - 14, 10, 5, GLASS_LIGHT, GLASS);
            for (double offset : new double[]{12.2, 14.6, 17.0, 19.4}) {
                band(g, west + 6.6, top + offset, east - west - 13.2, .65, EAVE_SHADOW);
            }
            for (double x = east + .5; x < w - .5; x += 2.2) {
                band(g, x, top + 2.5, .65, bottom - top - 2.5, STONE_LIGHT);
            }
            panes(g, west + 8, top + 29, east - west - 16, bottom - top - 29, 4.4, GLASS, GLASS_SHADE);
        }

        // The smaller portal is nested under the tall frame; the glazed threshold meets the square.
        band(g, door - 11.5, bottom - 15, 23, 15, SUNLIT_REVEAL);
        band(g, door - 10, bottom - 12.5, 19.2, 12.5, EAVE_SHADOW);
        g.setColor(STONE_SHADE);
        g.fill(CampusInk.path(door+9.2,bottom-12.5, door+11.5,bottom-15,
                door+11.5,bottom, door+9.2,bottom));
        band(g, door - 7.7, bottom - 9.0, 14.3, 9.0, near ? GLASS : GLASS_SHADE);
        band(g, door - 8.4, bottom - .5, 16.8, 1.2, STONE_LIGHT);
        if (near) {
            band(g, door - 7.8, bottom - 9.4, 14.9, .6, METAL_LIGHT);
            band(g, door - .35, bottom - 9.4, .65, 9.4, METAL_LIGHT);
            band(g, door - 2.05, bottom - 4.7, .9, .38, SUNLIT_REVEAL);
            band(g, door + .9, bottom - 4.7, .9, .38, SUNLIT_REVEAL);
            g.setColor(new Color(202, 224, 211, 120));
            g.fill(CampusInk.path(door-7,bottom-7, door-1.6,bottom-8.8,
                    door-1.6,bottom-6.7, door-7,bottom-4));
            g.setColor(new Color(119, 139, 145, 75));
            g.setStroke(new BasicStroke(.24f));
            for (double y = top + 7; y < bottom; y += 2.8) {
                g.draw(new Line2D.Double(west, y, west + 6.4, y));
                g.draw(new Line2D.Double(door - 11.4, y, door - 10, y));
            }
            CampusInk.texture(g, new Rectangle2D.Double(0, 0, w, h));
        }
    }

    static void drawCcteApproach(Graphics2D g, Rectangle2D view, Point2D viewer, double scale) {
        Rectangle2D plaza = new Rectangle2D.Double(1205, CCTE_THRESHOLD_Y, 113, 30);
        if (!view.intersects(plaza)) return;
        boolean close = viewer != null && scale >= 4.25 && viewer.distance(CCTE_ENTRY_X, CCTE_THRESHOLD_Y) <= 62;
        CampusInk.slab(g, plaza, close, true);
        double x = CCTE_ENTRY_X - 11.5;
        double y = CCTE_THRESHOLD_Y;
        band(g, x, y, 23, 2.1, new Color(189, 182, 158));
        band(g, x + .6, y + 1.8, 21.8, 1.0, STONE_LIGHT);
        if (close) {
            band(g, x + 2, y + 3.2, 19, 2.2, new Color(243, 229, 201));
            band(g, x + 2, y + 5.3, 19, .25, STONE_SHADE);
        }
    }

    private static void panes(Graphics2D g, double x, double y, double w, double h, double spacing,
                              Color light, Color shade) {
        gradient(g, x, y, w, h, light, shade);
        g.setColor(new Color(229, 237, 209, 62));
        for (double left = x + 2; left + 16 < x + w; left += 22) {
            g.fill(CampusInk.path(left, y, left+11, y, left+17, y+h*.62, left+7, y+h*.62));
        }
        for (double pane = x + spacing; pane < x + w; pane += spacing) {
            band(g, pane, y, 0.58, h, new Color(211, 230, 230, 155));
        }
    }

    private static void gradient(Graphics2D g, double x, double y, double w, double h,
                                 Color top, Color bottom) {
        g.setPaint(new GradientPaint((float) x, (float) y, top, (float) x, (float) (y + h), bottom));
        g.fill(new Rectangle2D.Double(x, y, w, h));
    }

    private static void band(Graphics2D g, double x, double y, double w, double h, Color color) {
        g.setColor(color);
        g.fill(new Rectangle2D.Double(x, y, w, h));
    }

    static void drawAcademicAvenue(Graphics2D graphics, Line2D avenue) {
        Graphics2D g = (Graphics2D) graphics.create();
        double west = avenue.getX1() + 12;
        double east = avenue.getX2() - 13;
        double y = avenue.getY1();
        // Two slab paths with a grass strip between them, within the existing walkable avenue.
        band(g, west, y - 9.5, east - west, 19, new Color(171, 185, 173));
        band(g, west, y - 8.9, east - west, 17.8, new Color(234, 229, 213));
        band(g, west, y - 5.3, east - west, 10.6, new Color(171, 184, 153));
        gradient(g, west + 0.85, y - 4.45, east - west - 1.7, 8.9,
                new Color(159, 178, 119), new Color(128, 159, 113));
        g.setStroke(new BasicStroke(0.35f));
        g.setColor(new Color(174, 181, 167, 145));
        for (double x = west + 4.5; x < east; x += 4.5) {
            g.draw(new Line2D.Double(x, y - 8.85, x, y - 5.35));
            g.draw(new Line2D.Double(x, y + 5.35, x, y + 8.85));
        }
        g.dispose();
    }
}
