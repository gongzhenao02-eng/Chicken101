import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Measures callbacks driven by the game's Swing Timer. Robot input when a display is available. */
public final class CampusPlayBenchmark {
    private static final int W = 1200, H = 760;
    private static final class Meter extends GamePanel {
        final long[] paint = new long[600], interval = new long[600];
        int count;
        long previous, requested, firstMotion;
        double firstX, firstY;
        Player avatar;
        BufferedImage offscreen;
        boolean pending;

        Meter() { super(DeveloperAccess.Role.VISITOR, false); }

        @Override public void repaint(long tm,int x,int y,int w,int h) {
            if (offscreen == null) { super.repaint(tm,x,y,w,h); return; }
            if (pending) return;
            pending = true;
            SwingUtilities.invokeLater(() -> {
                var g=offscreen.createGraphics();
                g.scale(offscreen.getWidth()/(double)getWidth(),offscreen.getHeight()/(double)getHeight());
                paint(g);
                g.dispose();
                pending=false;
            });
        }

        @Override protected void paintComponent(Graphics g) {
            long start=System.nanoTime();
            super.paintComponent(g);
            long end=System.nanoTime();
            if (count < paint.length) {
                paint[count]=end-start;
                interval[count++]=previous==0?0:start-previous;
            }
            previous=start;
            if (requested!=0 && firstMotion==0 && (avatar.x!=firstX || avatar.y!=firstY))
                firstMotion=end-requested;
        }

        void startSample() {
            firstX=avatar.x;
            firstY=avatar.y;
            count=0;
            previous=0;
            firstMotion=0;
            requested=System.nanoTime();
        }

        void report(String phase) {
            var times=Arrays.copyOf(paint,count);
            var spacing=Arrays.copyOfRange(interval,Math.min(1,count),count);
            Arrays.sort(times);
            Arrays.sort(spacing);
            System.out.printf(Locale.ROOT,"%s n=%d paint95=%.2f paint99=%.2f interval95=%.2f interval99=%.2f >50ms=%d inputFirstPaint=%.2f%n",
                    phase,count,p(times,.95),p(times,.99),p(spacing,.95),p(spacing,.99),
                    Arrays.stream(spacing).filter(v->v>50_000_000).count(),firstMotion/1e6);
            requested=0;
        }
    }

    static double p(long[] times,double q) {
        return times.length==0?Double.NaN:times[(int)Math.ceil(q*times.length)-1]/1e6;
    }

    private static Field field(String name) throws Exception {
        var f=GamePanel.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private Meter game;
    private JFrame window;
    private Robot robot;
    private CampusWorld world;
    private final Path output;
    private final int device;
    private final boolean capture;

    CampusPlayBenchmark(Path output,int device,boolean capture) {
        this.output=output;
        this.device=device;
        this.capture=capture;
    }

    private void edt(Runnable job) throws Exception { SwingUtilities.invokeAndWait(job); }

    private void key(int key,boolean press) throws Exception {
        if (robot!=null) {
            if (press) robot.keyPress(key); else robot.keyRelease(key);
        } else edt(()->game.getActionMap().get(key+(press?"_pressed":"_released")).actionPerformed(null));
    }

    private CampusDoors.Door door(String building) {
        return world.doors.stream().filter(d->d.building().name.equals(building)
                && d.side()==CampusDoors.Side.SOUTH).findFirst().orElseThrow();
    }

    private void place(double x,double y) throws Exception {
        edt(()->{game.avatar.x=x;game.avatar.y=y;});
    }

    private void phase(String name,int direction,int milliseconds) throws Exception {
        edt(game::startSample);
        key(direction,true);
        Thread.sleep(milliseconds);
        key(direction,false);
        edt(()->game.report(name));
    }

    private void crossDoor(String phase, int direction, boolean indoors) throws Exception {
        boolean[] crossed={false};
        edt(game::startSample);
        key(direction,true);
        try {
            long deadline=System.nanoTime()+2_000_000_000L;
            do {
                Thread.sleep(20);
                edt(()->crossed[0]=(game.companionRoom()!=null)==indoors);
            } while (!crossed[0] && System.nanoTime()<deadline);
        } finally { key(direction,false); }
        edt(()->game.report(phase));
        if (!crossed[0]) throw new AssertionError("Door did not cross: "+phase);
    }

    private void wheel(int direction) throws Exception {
        if (robot!=null) robot.mouseWheel(direction);
        else edt(()->game.dispatchEvent(new MouseWheelEvent(game,MouseEvent.MOUSE_WHEEL,
                System.currentTimeMillis(),0,600,360,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,1,direction)));
    }

    private void preciseWheel(double direction) throws Exception {
        edt(() -> game.dispatchEvent(new MouseWheelEvent(game, MouseEvent.MOUSE_WHEEL,
                System.currentTimeMillis(), 0, 600, 360, 600, 360, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 0, direction)));
    }

    private void trackpadGesture(String phase, double direction) throws Exception {
        edt(game::startSample);
        for (int event = 0; event < 7; event++) {
            preciseWheel(direction);
            Thread.sleep(12);
        }
        Thread.sleep(600);
        edt(() -> game.report(phase));
    }

    private void settleZoom(String phase, int direction) throws Exception {
        var zoom = field("zoom");
        var target = field("targetZoom");
        double[] before = {0};
        boolean[] settled = {false};
        edt(() -> {
            before[0] = number(target);
            if (phase != null) game.startSample();
        });
        wheel(direction);
        long deadline = System.nanoTime() + 6_000_000_000L;
        do {
            Thread.sleep(20);
            edt(() -> {
                double requested = number(target);
                settled[0] = requested != before[0] && number(zoom) == requested;
            });
        } while (!settled[0] && System.nanoTime() < deadline);
        if (!settled[0]) throw new AssertionError("The wheel zoom did not reach its target");
        if (phase != null) edt(() -> game.report(phase));
    }

    private double number(Field field) {
        try {
            return field.getDouble(game);
        } catch (IllegalAccessException error) {
            throw new AssertionError(error);
        }
    }

    private void photo(String name) throws Exception {
        if (!capture) return;
        var pixels=new BufferedImage(game.getWidth()*device,game.getHeight()*device,BufferedImage.TYPE_INT_RGB);
        Runnable render=()->{
            var g=pixels.createGraphics();
            g.scale(device,device);
            game.paint(g);
            g.dispose();
        };
        edt(render);
        Thread.sleep(1100);
        edt(render);
        ImageIO.write(pixels,"png",output.resolve(name+".png").toFile());
    }

    void run() throws Exception {
        Files.createDirectories(output);
        long start=System.nanoTime();
        edt(()-> {
            game=new Meter();
            game.setSize(W,H);
            game.doLayout();
            if (GraphicsEnvironment.isHeadless()) {
                game.offscreen=new BufferedImage(W*device,H*device,BufferedImage.TYPE_INT_RGB);
                game.repaint();
            } else {
                window=new JFrame("DKU Play Benchmark");
                if (Boolean.getBoolean("dku.benchmark.fullscreen")) window.setUndecorated(true);
                game.setPreferredSize(new Dimension(W,H));
                window.setContentPane(game);
                window.pack();
                window.setLocationRelativeTo(null);
                window.setVisible(true);
                if (window.isUndecorated()) window.getGraphicsConfiguration().getDevice().setFullScreenWindow(window);
                game.requestFocusInWindow();
            }
        });
        game.avatar=(Player)field("player").get(game);
        world=(CampusWorld)field("world").get(game);
        double outputScale = window == null ? device : game.getGraphicsConfiguration().getDefaultTransform().getScaleX();
        if (outputScale != device) throw new AssertionError("Expected device scale " + device + ", found " + outputScale);
        System.out.printf(Locale.ROOT, "startupMs=%.2f scale=%.2f headless=%b logical=%dx%d device=%dx%d%n",
                (System.nanoTime()-start)/1e6, outputScale, GraphicsEnvironment.isHeadless(),
                game.getWidth(), game.getHeight(), (int) (game.getWidth()*outputScale), (int) (game.getHeight()*outputScale));
        if (window!=null) {
            robot=new Robot();
            var at=game.getLocationOnScreen();
            robot.mouseMove(at.x+game.getWidth()/2,at.y+game.getHeight()/2);
        }
        try {
            edt(game::start);
            Thread.sleep(650);
            phase("south",KeyEvent.VK_A,450);
            var sports=door("Sports Complex");
            place(sports.x()-28,sports.y()+30);
            phase("sports-cold",KeyEvent.VK_D,560);
            place(sports.x()-28,sports.y()+30);
            Thread.sleep(1500);
            phase("sports-warm",KeyEvent.VK_D,560);
            trackpadGesture("sports-trackpad-in", -.1);
            trackpadGesture("sports-trackpad-out", .1);
            edt(game::startSample);
            for (int direction : new int[]{-9,9,-9,9}) {
                wheel(direction);
                Thread.sleep(320);
            }
            edt(()->game.report("sports-zoom"));
            Thread.sleep(1800);
            settleZoom("sports-zoom-settle", -9);
            phase("sports-post-zoom", KeyEvent.VK_D, 560);
            // Restore the previous route's zoom before timing the doors and library.
            settleZoom(null, 9);
            place(sports.outsideX(), sports.outsideY()+1.2);
            crossDoor("sports-door-in",KeyEvent.VK_W,true);
            crossDoor("sports-door-out",KeyEvent.VK_S,false);
            key(KeyEvent.VK_SHIFT,true);
            key(KeyEvent.VK_N,true);
            Thread.sleep(140);
            key(KeyEvent.VK_N,false);
            key(KeyEvent.VK_SHIFT,false);
            place(sports.x()-28,sports.y()+30);
            phase("sports-neutral",KeyEvent.VK_D,560);
            key(KeyEvent.VK_SHIFT,true);
            key(KeyEvent.VK_N,true);
            Thread.sleep(140);
            key(KeyEvent.VK_N,false);
            key(KeyEvent.VK_SHIFT,false);
            var library=door("Library");
            place(library.x()-17,library.y()+22);
            phase("library",KeyEvent.VK_D,520);
            place(library.x()-44,library.y()+55);
            phase("academic-avenue",KeyEvent.VK_D,520);
            if (capture) {
                var timer=(javax.swing.Timer)field("timer").get(game);
                edt(timer::stop);
                var clock=field("time");
                var zoom=field("zoom");
                var target=field("targetZoom");
                edt(()->{
                    try {
                        clock.setDouble(game,0);
                        zoom.setDouble(game,1.3);
                        target.setDouble(game,1.3);
                        field("toastTime").setDouble(game,0);
                        world.resetNPCs();
                        world.resetCats();
                        world.resetExploration();
                    } catch (Exception e) { throw new IllegalStateException(e); }
                });
                edt(()-> { game.avatar.reset(); game.avatar.x=sports.x()-24;game.avatar.y=sports.y()+22; });
                photo("sports");
                place(library.x()-17,library.y()+22);
                photo("library");
            }
            System.out.println("tiles "+GamePanel.class.getDeclaredMethod("tileMetrics").invoke(game));
        } finally {
            edt(()->{game.stop();if(window!=null)window.dispose();});
        }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("user.home",Files.createTempDirectory("dku-play-perf").toString());
        new CampusPlayBenchmark(Path.of(args[0]),Integer.parseInt(args[1]),args.length>2).run();
    }
}
