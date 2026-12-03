import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Captures GamePanel using the same camera and input against either release JAR. */
public class GoldenSurvey {
    private static final int W = 1200, H = 760;
    private final GamePanel game;
    private final Player player;
    private final CampusWorld world;
    private final Path output;
    private final boolean neutral;
    private final BufferedImage buffer = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);

    GoldenSurvey(Path output, boolean neutral) throws Exception {
        this.output = Files.createDirectories(output);
        this.neutral = neutral;
        System.setProperty("dku.neutralLight", Boolean.toString(neutral));
        long start = System.nanoTime();
        game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
        player = (Player)get("player");
        world = (CampusWorld)get("world");
        ((Timer)get("timer")).stop();
        game.setSize(W,H);
        game.doLayout();
        System.out.printf("GamePanel create %.2f ms%n", (System.nanoTime()-start)/1e6);
    }

    private Object get(String name) throws Exception {
        var field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(game);
    }

    private void zoom(double zoom) throws Exception {
        var f = GamePanel.class.getDeclaredField("zoom");
        f.setAccessible(true);
        f.setDouble(game,zoom);
    }

    private void draw(BufferedImage image, int scale) {
        Graphics2D g = image.createGraphics();
        g.scale(scale,scale);
        game.paint(g);
        g.dispose();
    }

    private void frame(String label, int deviceScale) throws Exception {
        var image = deviceScale == 1 ? buffer :
                new BufferedImage(W*deviceScale,H*deviceScale,BufferedImage.TYPE_INT_RGB);
        draw(image,deviceScale);
        ImageIO.write(image,"png",output.resolve(label+"-"+deviceScale+"x.png").toFile());
        System.out.printf(java.util.Locale.ROOT,"%s %d×%d feet %.4f %.4f projection %s%n",
                label,image.getWidth(),image.getHeight(),player.x,player.y,game.outdoorCamera());
    }

    private CampusDoors.Door door(String building) {
        return world.doors.stream().filter(d->d.building().name.equals(building) && d.side()==CampusDoors.Side.SOUTH)
                .findFirst().orElseThrow();
    }

    private void place(double x,double y) {
        player.x=x;
        player.y=y;
        world.discover(x,y);
    }

    private void pair(String label) throws Exception {
        frame(label,1);
        frame(label,2);
    }

    private void key(int key, boolean down) {
        game.getActionMap().get(key+(down?"_pressed":"_released")).actionPerformed(null);
    }

    private void walk(CampusDoors.Door sports, boolean record) throws Exception {
        zoom(1.3);
        place(sports.x()-11,sports.y()+11);
        long[] costs = new long[96];
        boolean entered = false;
        if (record) Files.createDirectories(output.resolve("walk"));
        for(int i=0;i<costs.length;i++) {
            boolean horizontal=player.x<sports.x()-.24;
            key(KeyEvent.VK_D,!entered && horizontal);
            key(KeyEvent.VK_W,!entered && !horizontal);
            long start=System.nanoTime();
            game.advancePlayer(1.0/90);
            draw(buffer,1);
            costs[i]=System.nanoTime()-start;
            if (record && (i%2==0 || (!entered && game.companionRoom()!=null)))
                ImageIO.write(buffer,"png",output.resolve(String.format("walk/%03d.png",i)).toFile());
            if(game.companionRoom()!=null) {
                if (!entered && record) System.out.println("Entered Sports Complex at step "+i);
                entered=true;
            }
        }
        key(KeyEvent.VK_D,false);
        key(KeyEvent.VK_W,false);
        if(!entered) throw new IllegalStateException("The walk did not enter");
        Arrays.sort(costs);
        System.out.printf("Sports route paint and movement median %.2f ms, P95 %.2f ms%n",costs[48]/1e6,costs[91]/1e6);
        key(KeyEvent.VK_S,true);
        for(int i=0;i<14 && game.companionRoom()!=null;i++)game.advancePlayer(.03);
        key(KeyEvent.VK_S,false);
        if(game.companionRoom()!=null)throw new IllegalStateException("The walk did not exit");
    }

    private void run() throws Exception {
        try {
            var sports=door("Sports Complex");
            place(sports.outsideX(),sports.outsideY());
            pair("05-sports");
            // The supplied crop shows a position farther west along the same south facade.
            place(sports.x()-32,sports.y()+7);
            zoom(1.8);
            pair("05-sports-close");
            zoom(1);
            place(Player.SPAWN_X,Player.SPAWN_Y);
            pair("01-south");
            place(1269,981);
            pair("02-plaza");
            String[] labels={"03-library","04-innovation","06-residence"};
            String[] buildings={"Library","Innovation Building","Undergraduate Student Residence Courtyard I"};
            for(int i=0;i<labels.length;i++) {
                var d=door(buildings[i]);
                place(d.outsideX(),d.outsideY());
                pair(labels[i]);
            }
            place(480,592);
            pair("07-water");
            if (!neutral) {
                var f=GamePanel.class.getDeclaredField("night");
                f.setAccessible(true);
                f.setBoolean(game,true);
                frame("08-night",1);
                f.setBoolean(game,false);
            }
            walk(sports,false);
            walk(sports,!neutral);
        } finally { game.stop(); }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("user.home",Files.createTempDirectory("dku-golden-survey").toString());
        SwingUtilities.invokeAndWait(()->{
            try { new GoldenSurvey(Path.of(args[0]),Boolean.parseBoolean(args[1])).run(); }
            catch(Exception e) { throw new IllegalStateException(e); }
        });
    }
}
