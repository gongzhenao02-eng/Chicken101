import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Test-only javaagent for the playable JAR. Capture the live Swing content pane, never other windows. */
public final class CampusWalkSurvey {
    private static final int W = 1200, H = 760;
    private final GamePanel game;
    private final Player player;
    private final CampusWorld world;
    private final Path out;
    private final BufferedImage frame = new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    private final List<Long> times = new ArrayList<>();
    private final StringBuilder trace = new StringBuilder("pass,frame,x,y,room,update_and_paint_ms\n");
    private int tick, pass;

    public static void premain(String directory) throws Exception {
        System.setProperty("user.home",Files.createTempDirectory("dku-visitor-survey").toString());
        SwingUtilities.invokeLater(() -> {
            var wait = new javax.swing.Timer(150,null);
            wait.addActionListener(event -> {
                for (Frame f : Frame.getFrames()) {
                    if (!(f instanceof JFrame window) || !(window.getContentPane() instanceof LoginPanel)) continue;
                    try {
                        wait.stop();
                        JButton visitor = findVisitor(window.getContentPane());
                        if (visitor == null) throw new IllegalStateException("Visitor login missing");
                        visitor.doClick(0);
                        GamePanel game = (GamePanel) window.getContentPane();
                        var timer = GamePanel.class.getDeclaredField("timer");
                        timer.setAccessible(true);
                        ((javax.swing.Timer)timer.get(game)).stop();
                        var close = GamePanel.class.getDeclaredMethod("closeAnnouncements");
                        close.setAccessible(true);
                        close.invoke(game);
                        game.setPreferredSize(new Dimension(W,H));
                        window.pack();
                        window.validate();
                        if(game.getWidth()!=W || game.getHeight()!=H) throw new IllegalStateException("Viewport size");
                        var survey = new CampusWalkSurvey(game,Path.of(directory));
                        survey.run();
                        game.stop(); window.dispose(); System.exit(0);
                    } catch(Throwable e) {e.printStackTrace();System.exit(1);}
                }
            });
            wait.start();
        });
    }
    private static JButton findVisitor(Container parent) {
        for(Component child:parent.getComponents()){
            if(child instanceof JButton b && "visit-as-visitor".equals(b.getName())) return b;
            if(child instanceof Container c){JButton b=findVisitor(c);if(b!=null)return b;}
        }
        return null;
    }
    private CampusWalkSurvey(GamePanel game,Path dir)throws Exception {
        this.game=game;
        out=Files.createDirectories(dir);
        Files.createDirectories(out.resolve("walk"));
        player=(Player)field("player"); world=(CampusWorld)field("world");
    }
    private Object field(String name)throws Exception{
        var f=GamePanel.class.getDeclaredField(name); f.setAccessible(true);return f.get(game);
    }
    private CampusDoors.Door door(String name) {
        return world.doors.stream().filter(d->d.side()==CampusDoors.Side.SOUTH && d.building().name.equals(name)).findFirst().orElseThrow();
    }
    private void paint(){
        Graphics2D g=frame.createGraphics();
        try{game.paint(g);}finally{g.dispose();}
    }
    private void still(String name,double x,double y)throws Exception{
        player.x=x;player.y=y;world.discover(x,y);paint();
        ImageIO.write(frame,"png",out.resolve(name+".png").toFile());
        System.out.printf(Locale.ROOT,"%s %.4f %.4f %s%n",name,x,y,game.outdoorCamera());
    }
    private void key(int key,boolean down){
        game.getActionMap().get(key+(down?"_pressed":"_released")).actionPerformed(null);
    }
    private void step(int key,int count)throws Exception{
        key(key,true);
        for(int i=0;i<count;i++){
            double x=player.x,y=player.y;
            long start=System.nanoTime();
            world.updateNPCs(.01,player.x,player.y,false);
            world.updateCats(.01,player.x,player.y,false);
            game.advancePlayer(.01);
            paint();long cost=System.nanoTime()-start;
            if(pass>=0){
                times.add(cost);
                trace.append(String.format(Locale.ROOT,"%d,%d,%.4f,%.4f,%s,%.3f%n",pass,tick,player.x,player.y,game.companionRoom()==null?"outdoor":"library",cost/1e6));
            }
            if(pass==-2 && (tick%2==0 || game.companionRoom()!=null))
                ImageIO.write(frame,"png",out.resolve("walk/%03d.png".formatted(tick)).toFile());
            tick++;
            if(game.companionRoom()!=null)break;
            if(Math.hypot(player.x-x,player.y-y)<.2)throw new IllegalStateException("Blocked at "+player.x+","+player.y+" key "+key);
        }
        key(key,false);
    }
    private void run() throws Exception{
        still("01-south",Player.SPAWN_X,Player.SPAWN_Y);
        still("02-plaza",1269,981);
        String[] sites={"Library","Innovation Building","Sports Complex","Undergraduate Student Residence Courtyard I"};
        String[] names={"03-library","04-innovation","05-sports","06-residence"};
        for(int i=0;i<sites.length;i++){var d=door(sites[i]);still(names[i],d.outsideX(),d.outsideY());}
        var wp=CampusGeometryData.entry("WP").outline().getBounds2D();
        still("07-water",wp.getCenterX(),wp.getMinY()-9);
        if(world.blocked(480,592,Player.RADIUS))throw new IllegalStateException("Waterfront camera off the path");
        still("08-waterfront",480,592);
        var d=door("Library");
        // Record once, warm once; the three measured passes perform no image encoding.
        for(pass=-2;pass<3;pass++){
            tick=0;
            player.x=d.x()-36;player.y=d.y()+4.3;
            step(KeyEvent.VK_D,30);
            step(KeyEvent.VK_S,11);
            step(KeyEvent.VK_A,12);
            step(KeyEvent.VK_D,22);
            step(KeyEvent.VK_W,22);
            if(game.companionRoom()==null)throw new IllegalStateException("No automatic entry");
            key(KeyEvent.VK_S,true);key(KeyEvent.VK_SHIFT,true);game.advancePlayer(.05);
            key(KeyEvent.VK_SHIFT,false);key(KeyEvent.VK_S,false);
            if(game.companionRoom()!=null)throw new IllegalStateException("No automatic exit");
        }
        Files.createDirectories(out.resolve("fence"));
        player.x=1454;player.y=223;
        key(KeyEvent.VK_D,true);
        for(int i=0;i<18;i++) {
            double previous=player.x;
            game.advancePlayer(.008);
            if(player.x<=previous)throw new IllegalStateException("Fence walk obstructed");
            paint();ImageIO.write(frame,"png",out.resolve("fence/%02d.png".formatted(i)).toFile());
        }
        key(KeyEvent.VK_D,false);
        Collections.sort(times);
        Files.writeString(out.resolve("route.csv"),trace);
        String result=String.format(Locale.ROOT,"n=%d median=%.2f ms p95=%.2f ms%n",times.size(),times.get((times.size()-1)/2)/1e6,times.get((int)Math.ceil(times.size()*.95)-1)/1e6);
        Files.writeString(out.resolve("timing.txt"),result);System.out.print(result);
    }
}
