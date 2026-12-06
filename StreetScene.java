import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import java.util.function.Consumer;

/** Pedestrian renderer. Map, portraits and simulation retain the original coordinate system. */
final class StreetScene {
    private static final double M=ModelCoordinateMapper.SCALE;
    private final CampusWorld world;
    private final StreetCamera camera=new StreetCamera();
    private final int[] terrain;
    private final Map<Integer,BufferedImage> trees=new HashMap<>();
    private final BufferedImage actor=new BufferedImage(104,132,BufferedImage.TYPE_INT_ARGB);
    private final BufferedImage portal=stamp(128,144,8,7,13,g->
        new OrbitPortal().draw(g,new Rectangle(0,0,CampusWorld.WIDTH,CampusWorld.HEIGHT),0,false));
    private StreetRaster raster;
    private double screenScaleX,screenScaleY;
    StreetScene(CampusWorld world){
        this.world=world;
        BufferedImage floor=new BufferedImage(CampusWorld.WIDTH,CampusWorld.HEIGHT,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=floor.createGraphics();world.streetGround(g);g.dispose();
        terrain=((DataBufferInt)floor.getRaster().getDataBuffer()).getData();
    }
    private static BufferedImage stamp(int w,int h,double scale,double dx,double dy,Consumer<Graphics2D> paint){
        var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        var g=im.createGraphics();g.scale(scale,scale);g.translate(dx-OrbitPortal.X,dy-OrbitPortal.Y);
        paint.accept(g);g.dispose();return im;
    }
    void draw(Graphics2D g,int width,int height,double center,double zoom,double yaw,Player player,
              boolean night,AutomaticDoors doors,NavigationService.Leg path){
        if(width<2||height<2)return;
        // The pedestrian renderer deliberately works at a stable internal resolution.  The
        // final bilinear scale keeps the hand-painted look while preventing a high-DPI
        // window from multiplying the triangle and depth-buffer cost.
        int w=Math.min(width,600),h=Math.max(2,(int)Math.round(w*(height/(double)width)));
        screenScaleX=width/(double)w;screenScaleY=height/(double)h;
        camera.set(world,player,yaw,zoom,w,h,center);
        if(raster==null||raster.w!=w||raster.h!=h)raster=new StreetRaster(camera,w,h);
        raster.landscape(terrain,CampusWorld.WIDTH,CampusWorld.HEIGHT,night);
        for(var cell:StreetMesh.CELLS)raster.model(cell,night);
        for(var gate:CampusPerimeter.GATES)gate(gate,night);
        for (var post : LibraryPaving.postsOnParkingEdge()) {
            if (!visible(post.x, post.y, 1, 75)) continue;
            box(post.x, post.y, .24, .24, 0, .09, tone(0x697477, night));
            box(post.x, post.y, .17, .17, .09, 1.35, tone(0xbfc9cc, night));
        }
        for(var rail:world.streetRails())rail(rail,night);
        for(var f:world.facilities)furniture(f,night);
        for(var d:world.doors) {
            if(visible(d.x(),d.y(),4,76))door(d,doors.openness(d),night);
        }
        raster.billboard(portal,OrbitPortal.X,OrbitPortal.Y,16,18,-5,night);
        if(path!=null)route(path);
        for(var n:world.npcs)person(n.x,n.y,n::drawBody,night,1);
        for(var n:world.clubRepresentatives)person(n.x,n.y,n::drawBody,night,1);
        for(var n:world.cats)person(n.x,n.y,n::draw,night,.34);
        if(camera.depth(player.x,player.y)>3.5)person(player.x,player.y,player::draw,night,1);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(raster.image,0,0,width,height,null);
    }
    Point2D anchor(double x,double y,double lift){
        var p=camera.pixel(x,y,lift);
        return p==null?null:new Point2D.Double(p.getX()*screenScaleX,p.getY()*screenScaleY);
    }
    private boolean visible(double x,double y,double margin,double far){
        double d=camera.depth(x,y);
        return d+margin>1 && d<far && Math.abs(camera.side(x,y))<(d+margin)*Math.max(camera.center,camera.width-camera.center)/camera.focal+margin;
    }
    private void person(double x,double y,Consumer<Graphics2D> painter,boolean night,double size){
        if(!visible(x,y,4,185))return;
        var g=actor.createGraphics();g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,104,132);
        g.setComposite(AlphaComposite.SrcOver);
        double scale=10/CampusWorld.CHARACTER_SCALE;
        g.translate(52,111);g.scale(scale,scale);g.translate(-x,-y);painter.accept(g);g.dispose();
        double unit=M*1.70/90*size;
        raster.billboard(actor,x,y,104*unit,132*unit,-21*unit,night);
    }
    private void furniture(CampusWorld.Facility f,boolean night){
        if(!visible(f.x,f.y,18,400))return;
        if(f instanceof CampusGardens.Prop p) {
            if(p.kind==GardenObjects.Kind.TREE_FRAME||p.kind==GardenObjects.Kind.BIRCH||p.kind==GardenObjects.Kind.WILLOW){
                int variant=Math.floorMod((int)(f.x*3+f.y*7),19);
                double height=(p.kind==GardenObjects.Kind.WILLOW?6.9:4.7)*M;
                var im=trees.computeIfAbsent(variant,StreetScene::tree);
                raster.billboard(im,f.x,f.y,height*152/174,height,0,night);
                return;
            }
            if(p.kind==GardenObjects.Kind.CANOPY||p.kind==GardenObjects.Kind.PERGOLA){
                shelter(p.x,p.y,p.kind==GardenObjects.Kind.PERGOLA,night);return;
            }
            var b=p.sprite.bounds;
            raster.billboard(p.sprite.body,p.x,p.y,b.getWidth(),b.getHeight(),-b.getMaxY(),night);
        }else if(f.type.equals("tree")){
            int variant=Math.floorMod((int)(f.x*83+f.y*43),19);
            var im=trees.computeIfAbsent(variant,StreetScene::tree);
            double height=(5.4+(variant%6)*.46)*M;
            raster.billboard(im,f.x,f.y,height*(im.getWidth()/(double)im.getHeight()),height,0,night);
        }else{
            GardenObjects.Kind kind=switch(f.type){
                case "lamp","fieldLamp","streetLamp" -> GardenObjects.Kind.STREETLIGHT;
                case "bin" -> GardenObjects.Kind.BIN_PAIR;
                case "sign" -> GardenObjects.Kind.SIGNPOST;
                case "flower" -> GardenObjects.Kind.HYDRANGEA;
                case "deliveryLocker" -> GardenObjects.Kind.PARCEL_SHELF;
                default -> null;
            };
            if(kind!=null){var s=GardenObjects.sprite(kind,0);raster.billboard(s.body,f.x,f.y,
                s.bounds.getWidth(),s.bounds.getHeight(),-s.bounds.getMaxY(),night);}
        }
    }
    /** Broken crown silhouette, bright outer leaf clusters and readable whitewashed trunk. */
    private static BufferedImage tree(int variant){
        var im=new BufferedImage(152,174,BufferedImage.TYPE_INT_ARGB);
        var g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        var r=new Random(31587L+variant*977L);
        g.setColor(new Color(96,80,58));g.fillPolygon(new int[]{72,75,80,83},new int[]{173,76,65,173},4);
        g.setColor(new Color(221,218,190));g.fillPolygon(new int[]{72,74,81,83},new int[]{173,151,150,173},4);
        int base=variant%6==0?0x9d9959:variant%5==0?0x8f9e64:0x74905d;
        for(int i=0;i<33;i++){
            double a=r.nextDouble()*Math.PI*2,rad=Math.sqrt(r.nextDouble());
            int x=(int)(76+Math.cos(a)*rad*51),y=(int)(65+Math.sin(a)*rad*42);
            g.setStroke(new BasicStroke(1.5f));g.setColor(new Color(100,88,65));g.drawLine(77,125,x,y);
        }
        for(int i=0;i<410;i++){
            double a=r.nextDouble()*Math.PI*2,rad=Math.sqrt(r.nextDouble());
            int x=(int)(76+Math.cos(a)*rad*59),y=(int)(62+Math.sin(a)*rad*47);
            int radius=5+r.nextInt(11),shade=(int)((x+y)*.42)+r.nextInt(38);
            g.setColor(new Color(StreetRaster.mix(0xc3c68a,StreetRaster.mix(base,0x344f48,110),Math.min(254,shade*2))));
            g.fillOval(x-radius,y-radius,radius*2,radius*2-3);
            for(int j=0;j<10;j++){g.setColor(new Color(219,218,157,65));g.fillOval(x-radius+r.nextInt(radius+1),y-radius+r.nextInt(radius+2),3,2);}
        }
        g.dispose();return im;
    }
    private void face(double ax,double ay,double bx,double by,double low,double high,int color){
        double a=camera.side(ax,ay),b=camera.side(bx,by),ad=camera.depth(ax,ay),bd=camera.depth(bx,by);
        raster.clipped(a,low,ad,b,low,bd,b,high,bd,color);
        raster.clipped(a,low,ad,b,high,bd,a,high,ad,color);
    }
    private void flat(double ax,double ay,double bx,double by,double cx,double cy,double z,int color){
        raster.clipped(camera.side(ax,ay),z,camera.depth(ax,ay),camera.side(bx,by),z,camera.depth(bx,by),
                camera.side(cx,cy),z,camera.depth(cx,cy),color);
    }
    private void box(double x,double y,double wx,double wy,double lo,double hi,int color){
        double a=x-wx/2,b=x+wx/2,c=y-wy/2,d=y+wy/2;
        face(a,c,b,c,lo,hi,StreetRaster.mix(color,0x324655,40));face(a,d,b,d,lo,hi,color);
        int side=StreetRaster.mix(color,0x38464a,55);
        face(a,c,a,d,lo,hi,side);face(b,c,b,d,lo,hi,side);
        // At eye level a high canopy reveals its soffit, a low curb its upper surface.
        double z=StreetCamera.EYE<lo?lo:hi;
        if(StreetCamera.EYE<lo||StreetCamera.EYE>hi){
            int plane=StreetCamera.EYE<lo?StreetRaster.mix(color,0x283b43,100):StreetRaster.mix(color,0xfaf0ce,50);
            flat(a,c,b,c,b,d,z,plane);flat(a,c,b,d,a,d,z,plane);
        }
    }
    private static int tone(int color,boolean night){return night?StreetRaster.mix(color,0x1e3049,142):color;}
    private void gate(CampusPerimeter.Gate gate,boolean night){
        double x=gate.boothX(),y=gate.boothY();
        if(!visible(x,y,20,300))return;
        int stone=tone(0xe5ddcb,night),frame=tone(0x526772,night),glass=night?0xdcb987:0x729baa;
        box(x,y,12,6,0,.48,frame);box(x,y,11.5,5.6,.48,2.05,stone);box(x,y,11.35,5.5,2.05,5.65,glass);
        for(double dx:new double[]{-5.65,-2.25,1.1,5.65})box(x+dx,y,.22,5.6,2,5.68,frame);
        box(x,y,11.9,5.95,2,2.22,stone);box(x,y,12.8,6.6,5.7,6.14,frame);box(x,y,13.3,7,6.14,6.43,stone);
    }
    private void shelter(double x,double y,boolean slats,boolean night){
        int posts=tone(slats?0xb08154:0x829096,night);
        for(double dx:new double[]{-3.75,3.75})for(double dy:new double[]{-1.7,1.7})box(x+dx,y+dy,.23,.23,0,5.4,posts);
        if(slats)for(int i=0;i<13;i++)box(x-4+i*.67,y,.4,4.7,5.4,5.7,posts);
        else box(x,y,8.9,4.6,5.4,5.8,posts);
    }
    private void rail(CampusRail rail,boolean night){
        double dx=rail.bx()-rail.ax(),dy=rail.by()-rail.ay(),len=Math.hypot(dx,dy);
        if(!visible(rail.ax()+dx*.5,rail.ay()+dy*.5,len*.5+1,380+len*.5))return;
        int col=tone(0x657978,night);
        face(rail.ax(),rail.ay(),rail.bx(),rail.by(),2.33,2.49,col);
        face(rail.ax(),rail.ay(),rail.bx(),rail.by(),1.12,1.23,col);
        int n=Math.max(1,(int)(len/7));
        for(int i=0;i<=n;i++)box(rail.ax()+dx*i/n,rail.ay()+dy*i/n,.23,.23,0,2.58,col);
    }
    private void door(CampusDoors.Door d,double openness,boolean night){
        double nx=d.side().dx,ny=d.side().dy,tx=ny,ty=-nx;
        double x=d.x()+nx*.72,y=d.y()+ny*.72;
        String name=d.building().name;
        boolean dorm=name.contains("Residence"),library=name.equals("Library"),gym=name.equals("Sports Complex");
        int frame=tone(dorm?0xa85440:library?0x997853:gym?0x596977:0x9a9281,night);
        for(int sign:new int[]{-1,1}) {
            double px=x+sign*3.58*tx,py=y+sign*3.58*ty;
            box(px,py,.46,.46,0,5.27,frame);
            box(px,py,.65,.65,0,.53,tone(0x8c8f86,night));
        }
        double span=library?10.2:dorm?8.6:9.3,reach=library?2.8:dorm?1.3:2;
        box(x+nx*(reach*.5-.1),y+ny*(reach*.5-.1),Math.abs(tx)*span+Math.abs(nx)*reach,
                Math.abs(ty)*span+Math.abs(ny)*reach,4.93,5.29,frame);
        for(int i:new int[]{-1,1}){
            double l=i*(3.3+2.7*openness),r=i*(.06+2.7*openness);
            face(x+l*tx,y+l*ty,x+r*tx,y+r*ty,0,4.5,tone(0x638792,night));
            face(x+l*tx,y+l*ty,x+r*tx,y+r*ty,2.15,2.27,tone(0xcbd0bd,night));
            double handle=r+i*.4;
            box(x+handle*tx+nx*.08,y+handle*ty+ny*.08,.08,.08,1.72,2.55,tone(0xe4d9c2,night));
            face(x+r*tx,y+r*ty,x+(r+i*.12)*tx,y+(r+i*.12)*ty,0,4.5,tone(0x394f57,night));
        }
        face(x-3.55*tx,y-3.55*ty,x+3.55*tx,y+3.55*ty,4.5,4.86,tone(0xd8c39a,night));
        if (library) libraryEntryGlazing(x, y, tx, ty, nx, ny, night);
    }

    private void libraryEntryGlazing(double x, double y, double tx, double ty, double nx, double ny,
                                      boolean night) {
        int glass = tone(0x7296a4, night);
        int metal = tone(0x465760, night);
        for (int sign : new int[]{-1, 1}) {
            double inner = sign * 3.9, outer = sign * 6.2;
            face(x + inner * tx, y + inner * ty, x + outer * tx, y + outer * ty, .45, 4.9, glass);
            for (int i = 0; i < 3; i++) {
                double edge = sign * (4.1 + i * .92);
                box(x + edge * tx + nx * .19, y + edge * ty + ny * .19,
                        .18 + Math.abs(nx) * .32, .18 + Math.abs(ny) * .32, .45, 4.94, metal);
            }
        }
    }
    private void route(NavigationService.Leg leg){
        var points=leg.points();
        for(int i=1;i<points.size();i++){
            var a=points.get(i-1);var b=points.get(i);
            double dx=b.x()-a.x(),dy=b.y()-a.y(),len=Math.hypot(dx,dy);
            if(len<.1)continue;
            double sx=-dy/len*.36,sy=dx/len*.36;
            flat(a.x()+sx,a.y()+sy,b.x()+sx,b.y()+sy,b.x()-sx,b.y()-sy,.09,0x4ba89a);
            flat(a.x()+sx,a.y()+sy,b.x()-sx,b.y()-sy,a.x()-sx,a.y()-sy,.09,0x4ba89a);
        }
    }
}
