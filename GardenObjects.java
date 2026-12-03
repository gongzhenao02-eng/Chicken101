import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

/** Small original scale models in metres. Body, cast shadow and actor mask share one projection. */
final class GardenObjects {
    enum Kind {
        BENCH, STOOL, PLANTER_SEAT, TABLE, BIN_PAIR, RACK, BICYCLE, SIGNPOST, NOTICE,
        STREETLIGHT, PATHLIGHT, BOLLARD, BARRIER, READER, MAP_CASE, WATER_RAIL, LIFERING,
        PERGOLA, BALL_CART, BLEACHER, SCOREBOARD, CONE, BOTTLE_FILLER, PARCEL_SHELF,
        TREE_FRAME, BIRCH, WILLOW, FLOWER_BOX, REEDS, HEDGE, HYDRANGEA, PRAIRIE, BASIN,
        STEP, GRATE, TREE_PIT, MANHOLE, PARKING, MAT, STONE_BAND, ORBIT_DAIS, CANOPY
    }
    static boolean ground(Kind k) {return EnumSet.of(Kind.GRATE,Kind.TREE_PIT,Kind.MANHOLE,
            Kind.PARKING,Kind.MAT,Kind.STONE_BAND,Kind.STEP,Kind.ORBIT_DAIS).contains(k);}
    record Key(Kind kind,int direction) {}
    private static final Map<Key,Sprite> CACHE=new HashMap<>();
    static Sprite sprite(Kind kind,int direction) {
        return CACHE.computeIfAbsent(new Key(kind,Math.floorMod(direction,4)), k->new Sprite(k));
    }
    private static final int PX=7, W=224,H=222, CX=108,CY=161;
    private static final double M=ModelCoordinateMapper.SCALE;
    private static final int WOOD=0xba8052, STEEL=0x52676c, STONE=0xb3b4a7, IVORY=0xe5ddc4,
            DARK=0x344c51, GOLD=0xd9ad66, GREEN=0x65836c, GLASS=0x739caa, RED=0xb86b56;

    static final class Sprite {
        final BufferedImage body,shadow;
        final Rectangle2D bounds;
        final Shape mask;
        private final double left,top,shadowLeft,shadowTop;
        Sprite(Key key) {
            BufferedImage b=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB_PRE);
            BufferedImage s=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB_PRE);
            var painter=new Painter(b,s,key.direction);
            painter.build(key.kind); painter.finish();
            Rectangle br=pixels(b), sr=pixels(s);
            body=b.getSubimage(br.x,br.y,br.width,br.height);
            shadow=s.getSubimage(sr.x,sr.y,sr.width,sr.height);
            left=(br.x-CX)/(double)PX; top=(br.y-CY)/(double)PX;
            shadowLeft=(sr.x-CX)/(double)PX; shadowTop=(sr.y-CY)/(double)PX;
            bounds=new Rectangle2D.Double(left,top,br.width/(double)PX,br.height/(double)PX);
            // Compact scanline mask. Transparent spaces between legs, leaves and signs stay open.
            Path2D runs=new Path2D.Double();
            for(int y=0;y<br.height;y+=2){
                int start=-1;
                for(int x=0;x<br.width+2;x+=2){
                    boolean opaque=x<br.width && (body.getRGB(x,y)>>>24)>135;
                    if(opaque && start<0) start=x;
                    if(!opaque && start>=0){
                        runs.append(new Rectangle2D.Double(left+start/(double)PX,top+y/(double)PX,
                                (x-start)/(double)PX,2./PX),false);start=-1;
                    }
                }
            }
            mask=runs;
        }
        private static Rectangle pixels(BufferedImage im) {
            int l=W,t=H,r=0,b=0;
            for(int y=0;y<H;y++) for(int x=0;x<W;x++) if((im.getRGB(x,y)>>>24)>0) {
                l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
            }
            return r<l?new Rectangle(0,0,1,1):new Rectangle(l,t,r-l+1,b-t+1);
        }
        void paint(Graphics2D g,double x,double y,boolean shade){
            AffineTransform tx=AffineTransform.getTranslateInstance(x+(shade?shadowLeft:left),y+(shade?shadowTop:top));
            tx.scale(1./PX,1./PX);g.drawImage(shade?shadow:body,tx,null);
        }
    }
    private record Face(double order,Shape outline,Color color,double stroke) {}
    private static final class Painter {
        final Graphics2D g, shade;
        final int dir;
        final ArrayList<Face> faces=new ArrayList<>();
        final Random rng=new Random(84269);
        Painter(BufferedImage b,BufferedImage s,int d){
            dir=d; g=context(b); shade=context(s); shade.setColor(Color.BLACK);
        }
        private Graphics2D context(BufferedImage im){
            Graphics2D c=im.createGraphics(); c.translate(CX,CY);c.scale(PX*M,PX*M);
            c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); return c;
        }
        private double east(double x,double y){return switch(dir){case 1->-y;case 2->-x;case 3->y;default->x;};}
        private double south(double x,double y){return switch(dir){case 1->x;case 2->-y;case 3->-x;default->y;};}
        private Point2D p(double x,double y,double z){return new Point2D.Double(east(x,y)-.23*z,south(x,y)-.82*z);}
        private double depth(double x,double y,double z){return .23*east(x,y)+.82*south(x,y)+z;}
        void face(int color,double... xyz){
            Path2D path=new Path2D.Double(), shadow=new Path2D.Double();
            double order=0;
            for(int i=0;i<xyz.length;i+=3){
                double x=xyz[i],y=xyz[i+1],z=xyz[i+2];Point2D q=p(x,y,z);
                double sx=east(x,y)+.78*z,sy=south(x,y)+.44*z;
                if(i==0){path.moveTo(q.getX(),q.getY());shadow.moveTo(sx,sy);}
                else{path.lineTo(q.getX(),q.getY());shadow.lineTo(sx,sy);}
                order+=depth(x,y,z);
            }
            path.closePath(); shadow.closePath();shade.fill(shadow);
            faces.add(new Face(order/(xyz.length/3),path,new Color(color),0));
        }
        int tone(int rgb,double f){Color c=new Color(rgb);return new Color(
                (int)Math.min(255,c.getRed()*f),(int)Math.min(255,c.getGreen()*f),(int)Math.min(255,c.getBlue()*f)).getRGB();}
        void box(double x,double y,double z,double w,double d,double h,int c){
            double r=x+w,b=y+d,t=z+h;
            // Only the south and east world faces are visible with this north-up camera.
            double fy=(dir==1||dir==2)?y:b,fx=(dir==2||dir==3)?x:r;
            face(tone(c,dir%2==0?.82:.68),x,fy,z,r,fy,z,r,fy,t,x,fy,t);
            face(tone(c,dir%2==0?.68:.82),fx,y,z,fx,b,z,fx,b,t,fx,y,t);
            face(tone(c,1.1),x,y,t,r,y,t,r,b,t,x,b,t);
        }
        void rod(double x,double y,double z,double a,double b,double c,double width,int rgb){
            Point2D u=p(x,y,z),v=p(a,b,c);
            faces.add(new Face((depth(x,y,z)+depth(a,b,c))*.5,new Line2D.Double(u,v),new Color(rgb),width));
            shade.setStroke(new BasicStroke((float)width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            shade.draw(new Line2D.Double(east(x,y)+z*.78,south(x,y)+z*.44,east(a,b)+c*.78,south(a,b)+c*.44));
        }
        void oval(double x,double y,double z,double rx,double ry,int c) {
            var q=p(x,y,z);
            faces.add(new Face(depth(x,y,z),new Ellipse2D.Double(q.getX()-rx,q.getY()-ry,rx*2,ry*2),new Color(c),0));
            shade.fill(new Ellipse2D.Double(east(x,y)+.78*z-rx,south(x,y)+.44*z-ry*.6,2*rx,ry*1.2));
        }
        void finish() {
            faces.sort(Comparator.comparingDouble(Face::order));
            for(Face f:faces){g.setColor(f.color);if(f.stroke==0)g.fill(f.outline);else{
                g.setStroke(new BasicStroke((float)f.stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(f.outline);}}
            g.dispose();
            shade.setTransform(new AffineTransform());shade.setComposite(AlphaComposite.SrcIn);
            shade.setColor(new Color(47,67,73,62));shade.fillRect(0,0,W,H);shade.dispose();
        }
        void legs(double w,double d,double h){for(double x:new double[]{-w,w})for(double y:new double[]{-d,d})
            box(x-.055,y-.055,0,.11,.11,h,STEEL);}
        void tree(boolean willow,boolean braced){
            rng.setSeed(84269L + dir*1471L + (willow?619:braced?307:0));
            double h=willow?5.8:braced?4.7:5.25;
            double spread=willow?1.65:braced?1.14:.91;
            rod(0,0,0,.12,0,h,.25,0x877860);rod(0,0,0,.025,0,1.05,.27,0xe9e2c8);
            for(int i=0;i<12;i++){
                double a=i*2.4,r=.55+.85*rng.nextDouble(),x=Math.cos(a)*r,y=Math.sin(a)*r;
                double z=h+.7*rng.nextDouble()-.3*r;
                x*=spread;y*=spread;
                if(!braced && !willow && i%4==0)continue;
                double fork=braced?1.65:willow?1.25:2.35;
                rod(.08,0,fork,x*.55,y*.50,z-.80,.15,0x79725a);
                rod(x*.55,y*.50,z-.80,x,y,z,.085,0x8a795c);
                for(int j=0;j<11;j++){
                    double dx=x+(rng.nextDouble()-.5)*1.3,dy=y+(rng.nextDouble()-.5)*1.2;
                    double dz=z+rng.nextDouble()*.75;
                    double light=.80+.28*rng.nextDouble()-.035*(dx+dy);
                    int leaf=willow?0x849a63:braced?0xa8aa68:0x8fa87b;
                    oval(dx,dy,dz,willow?.73:.49,willow?.43:.35,tone(leaf,light));
                    oval(dx-.12,dy-.10,dz+.16,.27,.20,tone(leaf,light*1.08));
                    if(willow && j%2==0)rod(dx,dy,dz,dx+.12,dy,dz-1.2,.075,0x829852);
                }
            }
            if(braced)for(int i=0;i<3;i++){double a=i*2.094;rod(Math.cos(a)*.95,Math.sin(a)*.95,0,0,0,1.7,.10,WOOD);}
        }
        void planting(Kind k){
            boolean bed=k==Kind.FLOWER_BOX, hedge=k==Kind.HEDGE, tall=k==Kind.REEDS||k==Kind.PRAIRIE;
            if(bed)box(-2,-.55,0,4,1.1,.40,0xbaac95);
            for(int i=0;i<(tall?70:115);i++){
                double x=(rng.nextDouble()-.5)*(hedge?5.2:3.9), y=(rng.nextDouble()-.5)*1.2;
                double z=(bed?.42:0)+.2+rng.nextDouble()*(tall?.99:.63);
                if(tall){
                    double lean=(rng.nextDouble()-.5)*.8;
                    rod(x,y,0,x+lean,y+.08,z,.055, tone(0x8f995b,.72+rng.nextDouble()*.4));
                    if(i%4==0)oval(x+lean,y+.08,z,.08,.21,k==Kind.REEDS?0xb09b6b:0xd6b87c);
                }else{
                    oval(x,y,z,.26,.22,tone(hedge?0x5f835c:0x77925d,.76+.43*rng.nextDouble()));
                    if(!hedge && i%4==0)oval(x,y,z+.19,.14,.12,k==Kind.HYDRANGEA?0xb7b8c9:i%8==0?0xddad91:0xe7cdab);
                }
            }
        }
        void build(Kind k) {
            switch(k) {
                case BENCH,STOOL -> {
                    legs(.86,.23,.45);
                    for(int i=0;i<4;i++)box(-1.12,-.34+i*.17,.41,2.24,.145,.095,WOOD);
                    if(k==Kind.BENCH){for(double x:new double[]{-.86,.86})box(x,-.32,.36,.08,.08,.68,STEEL);
                        for(int j=0;j<3;j++)box(-1.12,-.34,.63+j*.15,2.24,.13,.12,WOOD);}
                }
                case PLANTER_SEAT -> {box(-2,-.8,0,4,1.6,.51,STONE);box(-1.85,-.67,.51,3.7,1.3,.07,0x706e56);
                    for(int i=0;i<23;i++)oval(-1.7+rng.nextDouble()*3.4,-.25+rng.nextDouble()*.45,.72,.34,.27,0x849468);
                    box(-2,.61,.51,4,.45,.09,WOOD);}
                case TABLE -> {legs(.66,.4,.76);for(int i=0;i<5;i++)box(-.95,-.52+i*.22,.75,1.9,.20,.09,WOOD);}
                case BIN_PAIR -> {for(int i=0;i<2;i++){double x=-.74+i*.76;box(x,-.36,0,.7,.63,.95,i==0?GREEN:STEEL);
                    box(x-.04,-.40,.95,.78,.72,.15,STONE);box(x+.13,-.19,1.101,.43,.27,.025,DARK);
                    box(x+.23,.282,.5,.22,.028,.15,IVORY);}}
                case RACK -> {for(int i=-1;i<=1;i++){double x=i*.85;
                    rod(x,-.5,0,x,-.5,.76,.09,STEEL);rod(x,-.5,.76,x,.46,.76,.09,STEEL);rod(x,.46,.76,x,.46,0,.09,STEEL);}}
                case BICYCLE -> bicycle();
                case SIGNPOST -> {box(-.12,-.12,0,.24,.24,2.5,STEEL);
                    for(int i=0;i<3;i++){double x=i%2==0?-.25:-1.5;box(x,-.13,1.58+i*.34,1.76,.18,.26,i==1?GREEN:DARK);
                        box(x+.23,.06,1.67+i*.34,.91,.02,.045,IVORY);}}
                case MAP_CASE,NOTICE,SCOREBOARD -> board(k);
                case STREETLIGHT -> {box(-.19,-.19,0,.38,.38,.32,STONE);rod(0,0,.3,0,0,4.7,.13,STEEL);
                    rod(0,0,4.7,1.13,0,4.93,.10,STEEL);box(.88,-.19,4.78,.72,.38,.15,DARK);box(.96,-.16,4.75,.55,.28,.04,IVORY);}
                case PATHLIGHT,BOLLARD -> {box(-.15,-.15,0,.3,.3,k==Kind.BOLLARD?.84:1.1,STEEL);
                    box(-.16,-.16,k==Kind.BOLLARD?.64:.77,.32,.32,k==Kind.BOLLARD?.09:.21,k==Kind.BOLLARD?GOLD:IVORY);}
                case BARRIER -> {box(-.52,-.43,0,1.05,.86,.17,STONE);
                    box(-.38,-.32,.17,.76,.64,.86,0xb88760);box(-.23,.323,.31,.44,.04,.45,DARK);box(0,-.09,.87,3.5,.18,.19,IVORY);
                    for(double x=.28;x<3.3;x+=.69)box(x,-.1,.88,.3,.21,.19,RED);}
                case READER -> {box(-.15,-.15,0,.3,.3,1.05,STEEL);box(-.28,-.2,1.04,.56,.32,.34,DARK);
                    box(-.16,.13,1.13,.32,.02,.12,0x8cb9a4);}
                case WATER_RAIL -> {for(double x:new double[]{-2,2})box(x-.07,-.07,0,.14,.14,1.16,WOOD);
                    for(double z:new double[]{.40,.79,1.10})box(-2,-.06,z,4,.12,.095,WOOD);}
                case LIFERING -> {box(-.11,-.1,0,.22,.2,1.57,STEEL);wheel(0,0,1.16,.43,.13,0xd28258,true);}
                case PERGOLA,CANOPY -> {double w=k==Kind.PERGOLA?4.1:3.5;
                    legs(w/2-.12,.83,2.43);box(-w/2,-.95,2.4,w,1.9,.17,k==Kind.PERGOLA?WOOD:STEEL);
                    for(int i=0;i<9;i++)box(-w/2+i*w/9,-1.12,2.57,w/13,2.23,.09,k==Kind.PERGOLA?0xc69768:0xa2bdc0);}
                case BALL_CART -> {legs(.72,.38,.26);box(-.85,-.46,.22,1.7,.92,.12,STEEL);
                    for(int i=0;i<7;i++)oval((rng.nextDouble()-.5)*1.3,0,.61+rng.nextDouble()*.22,.21,.21,i%2==0?GOLD:IVORY);
                    for(int i=0;i<7;i++)rod(-.8+i*.26,.46,.3,-.8+i*.26,.46,1,.04,STEEL);box(-.85,.43,1,1.7,.06,.06,STEEL);}
                case BLEACHER -> {for(int i=0;i<3;i++){double y=.8-i*.78,z=.32+i*.52;
                    for(double x:new double[]{-1.59,1.59})box(x,y,0,.11,.31,z,STEEL);
                    box(-2,y-.32,z,4,.69,.12,0xb7b9af);}}
                case CONE -> {box(-.27,-.27,0,.54,.54,.075,DARK);for(int i=0;i<6;i++){
                    double w=.42-i*.062;box(-w/2,-w/2,.07+i*.11,w,w,.115,i==3?IVORY:RED);}}
                case BOTTLE_FILLER -> {box(-.37,-.28,0,.74,.56,1.25,STEEL);box(-.32,-.25,1.23,.64,.46,.1,IVORY);
                    rod(.22,0,1.31,.22,0,1.65,.07,DARK);rod(.22,0,1.65,-.04,0,1.65,.07,DARK);}
                case PARCEL_SHELF -> {legs(1,.36,1.96);for(int i=0;i<=3;i++)box(-1.12,-.43,.12+i*.59,2.24,.86,.10,STEEL);
                    for(int i=0;i<6;i++)box(-.93+(i%3)*.64,-.25,.23+(i/3)*.59,.50,.52,.34,tone(WOOD,.78+.06*i));}
                case TREE_FRAME,BIRCH,WILLOW -> tree(k==Kind.WILLOW,k==Kind.TREE_FRAME);
                case HEDGE,REEDS,HYDRANGEA,PRAIRIE,FLOWER_BOX -> planting(k);
                case BASIN -> {box(-2,-.77,0,4,1.54,.27,STONE);box(-1.84,-.64,.27,3.68,1.28,.03,0x71999c);
                    for(int i=0;i<3;i++)rod(-1+i*.5,-.2,.32,-.55+i*.5,-.2,.32,.04,0xc2d7ce);}
                case STEP -> {for(int i=0;i<3;i++)box(-2.6,-.84+i*.55,0,5.2,.56,.15*(3-i),STONE);}
                case GRATE -> {box(-1.25,-.22,0,2.5,.44,.035,STEEL);for(int i=0;i<19;i++)box(-1.18+i*.13,-.17,.036,.05,.34,.014,DARK);}
                case TREE_PIT -> {box(-1.33,-1.13,0,2.66,2.26,.10,STONE);box(-1.15,-.97,.10,2.3,1.94,.02,0x967e60);}
                case MANHOLE -> {oval(0,0,.02,.63,.6,STEEL);oval(0,0,.045,.51,.46,0x969989);
                    for(int i=-2;i<=2;i++)rod(-.27,i*.12,.07,.27,i*.12,.07,.035,STEEL);}
                case PARKING -> {for(int i=0;i<5;i++)box(-1.9+i*.95,-.8,0,.07,1.6,.014,IVORY);box(-1.9,.78,0,3.86,.06,.014,IVORY);}
                case MAT -> {box(-1.5,-.65,0,3,1.3,.03,DARK);for(int i=0;i<12;i++)box(-1.4+i*.24,-.55,.031,.05,1.1,.02,STEEL);}
                case STONE_BAND -> {for(int i=0;i<5;i++)box(-2.5+i,-.38,0,.98,.76,.10,i%2==0?STONE:IVORY);}
                case ORBIT_DAIS -> {oval(0,0,0,3.25,1.76,0x596376);oval(0,0,.22,3.12,1.66,0xc3b899);
                    oval(0,0,.25,2.75,1.40,0x787b94);for(int i=0;i<12;i++){double a=i*Math.PI/6;oval(2.94*Math.cos(a),1.51*Math.sin(a),.27,.10,.065,GOLD);}}
            }
        }
        void wheel(double x,double y,double z,double r,double w,int color,boolean striped){
            for(int i=0;i<24;i++){double a=i*Math.PI/12,b=a+Math.PI/12;
                rod(x+r*Math.cos(a),y,z+r*Math.sin(a),x+r*Math.cos(b),y,z+r*Math.sin(b),w,striped&&i%6<2?IVORY:color);}
        }
        void bicycle(){
            for(double x:new double[]{-.73,.73}){wheel(x,0,.40,.37,.064,DARK,false);
                for(int i=0;i<8;i++)rod(x,0,.40,x+.37*Math.cos(i*Math.PI/4),0,.40+.37*Math.sin(i*Math.PI/4),.027,STONE);}
            rod(-.73,0,.40,-.21,0,1.06,.075,0xb86d48);rod(-.21,0,1.06,.02,0,.45,.085,GREEN);
            rod(.02,0,.45,-.73,0,.40,.06,GREEN);rod(.02,0,.45,.5,0,1.04,.085,GREEN);
            rod(-.21,0,1.06,.5,0,1.04,.07,GREEN);rod(.73,0,.40,.44,0,1.32,.065,STEEL);
            rod(.43,-.21,1.32,.43,.21,1.32,.07,DARK);box(-.4,-.095,1.09,.32,.19,.09,DARK);
        }
        void board(Kind k){
            for(double x:new double[]{-.91,.91})box(x-.055,-.10,0,.11,.2,2.12,STEEL);
            box(-1.11,-.12,.77,2.22,.25,1.35,k==Kind.NOTICE?WOOD:DARK);
            box(-1.00,.14,.88,2.00,.035,1.12,k==Kind.SCOREBOARD?DARK:IVORY);
            if(k==Kind.MAP_CASE){for(int i=0;i<8;i++)box(-.87+i%4*.38,.18,1.03+(i/4)*.40,.24,.02,.23,i%3==0?GLASS:GREEN);}
            else if(k==Kind.NOTICE){for(int i=0;i<5;i++)box(-.87+i*.36,.18,1.16+(i%2)*.14,.28,.02,.42,i%3==0?RED:i%3==1?GLASS:GOLD);}
            else {for(double x:new double[]{-.62,.32}){box(x,.18,1.12,.31,.02,.58,GOLD);box(x+.08,.21,1.22,.15,.02,.38,DARK);}}
            box(-1.2,-.28,2.12,2.4,.57,.12,STEEL);
        }
    }
}
