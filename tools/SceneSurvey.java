import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Reproducible default-camera survey. Run with a packaged JAR on the class path. */
public class SceneSurvey {
    private static final int WIDTH = 1200, HEIGHT = 760;
    private final GamePanel game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
    private final Path directory;
    private final Player player;
    private final CampusWorld world;
    private final JFrame window;
    private final Robot robot;

    SceneSurvey(Path directory) throws Exception {
        this.directory = Files.createDirectories(directory);
        player = (Player) field("player");
        world = (CampusWorld) field("world");
        ((Timer) field("timer")).stop();
        if (GraphicsEnvironment.isHeadless()) { window = null; robot = null; }
        else {
            window = new JFrame("DKU Online");
            game.setPreferredSize(new Dimension(WIDTH, HEIGHT));
            window.setContentPane(game); window.pack(); window.setLocation(15, 30);
            window.setVisible(true); robot = new Robot();
        }
        game.setSize(WIDTH, HEIGHT); layout(game);
    }
    private Object field(String name) throws Exception {
        var f = GamePanel.class.getDeclaredField(name); f.setAccessible(true); return f.get(game);
    }
    private static void layout(Container container) {
        container.doLayout();
        for (Component c : container.getComponents()) if (c instanceof Container child) layout(child);
    }
    private void frame(String name) throws Exception {
        BufferedImage image;
        if (window != null) {
            game.paintImmediately(0,0,WIDTH,HEIGHT); Toolkit.getDefaultToolkit().sync();
            image = robot.createScreenCapture(window.getBounds());
        } else {
            image = new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics(); game.printAll(g); g.dispose();
        }
        ImageIO.write(image,"png",directory.resolve(name+".png").toFile());
        System.out.printf(java.util.Locale.ROOT,"%s feet=(%.2f,%.2f) camera=%s%n",name,player.x,player.y,game.outdoorCamera());
    }
    private CampusDoors.Door door(String building) {
        return world.doors.stream().filter(d->d.building().name.equals(building) && d.side()==CampusDoors.Side.SOUTH)
                .findFirst().orElseThrow();
    }
    private void at(String name,double x,double y) throws Exception {
        player.x=x; player.y=y; world.discover(x,y); frame(name);
    }
    private void run() throws Exception {
        at("01-south",Player.SPAWN_X,Player.SPAWN_Y);
        at("02-plaza",1269,981);
        for(String[] site:new String[][]{{"03-library","Library"},{"04-innovation","Innovation Building"},
                {"05-sports","Sports Complex"},{"06-residence","Undergraduate Student Residence Courtyard I"}}) {
            var d=door(site[1]); at(site[0],d.outsideX(),d.outsideY());
        }
        var water=CampusGeometryData.entry("WP").outline().getBounds2D();
        at("07-water",water.getCenterX(),water.getMinY()-9);
        var night=GamePanel.class.getDeclaredField("night"); night.setAccessible(true); night.setBoolean(game,true);
        frame("08-water-night"); night.setBoolean(game,false);
        var d=door("Library");
        // Approach the surveyed threshold along the deliberately clear central aisle.
        // The reading-garden benches remain physical objects instead of being walked through.
        player.x=d.x(); player.y=d.y()+16;
        key(KeyEvent.VK_W,true);
        for(int i=0;i<40 && game.companionRoom()==null;i++) {
            game.advancePlayer(.012);
            if(i%4==0) frame(String.format("walk-%02d",i));
        }
        key(KeyEvent.VK_W,false);
        if(game.companionRoom()==null) throw new IllegalStateException("Walk did not enter library");
        frame("walk-entry");
        key(KeyEvent.VK_S,true); key(KeyEvent.VK_SHIFT,true); game.advancePlayer(.05);
        key(KeyEvent.VK_SHIFT,false); key(KeyEvent.VK_S,false);
        if(game.companionRoom()!=null) throw new IllegalStateException("Walk did not exit library");
        benchmark();
    }
    private void key(int code, boolean down) {
        game.getActionMap().get(code+(down?"_pressed":"_released")).actionPerformed(null);
    }
    private void benchmark() {
        BufferedImage buffer = new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=buffer.createGraphics(); long[] costs=new long[90];
        for(int i=-24;i<costs.length;i++) {
            player.x=1241+(i+24)*.33; player.y=1010;
            long start=System.nanoTime(); game.printAll(g);
            if(i>=0) costs[i]=System.nanoTime()-start;
        }
        g.dispose(); Arrays.sort(costs);
        System.out.printf(java.util.Locale.ROOT,"Swing paint ms, median %.2f p95 %.2f%n",costs[45]/1e6,costs[85]/1e6);
    }
    public static void main(String[] args) throws Exception {
        System.setProperty("user.home",Files.createTempDirectory("dku-survey").toString());
        SwingUtilities.invokeAndWait(()->{try {
            SceneSurvey survey=new SceneSurvey(Path.of(args[0]));
            try {survey.run();} finally {survey.game.stop(); if(survey.window!=null) survey.window.dispose();}
        } catch(Exception e) {throw new RuntimeException(e);}});
    }
}
