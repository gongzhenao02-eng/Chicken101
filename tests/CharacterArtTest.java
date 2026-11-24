import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Visual bounds, unique authored identities, unchanged movement/collision and shared chat portraits. */
public class CharacterArtTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-character-test-").toString());
        CampusWorld world = new CampusWorld();
        check(world.npcs.size() == 19, "All 19 authored NPCs including the gate guards must be present");
        double towerHeight = ((Shape) field(world, "LANDMARK_TOWER_METAL")).getBounds2D().getHeight();
        double relativeHeight = CharacterArt.STANDING_HEIGHT * CampusWorld.CHARACTER_SCALE / towerHeight;
        check(Math.abs(relativeHeight / (1.70 / 28.24) - 1.5) < 0.000001,
                "The standing human sprite must use 1.5 times the real person-to-tower ratio");
        for (ClubRepresentative representative : world.clubRepresentatives) {
            check(Math.abs(representative.bodyBounds().getHeight()
                    - CharacterArt.bounds().getHeight() * CampusWorld.CHARACTER_SCALE) < 0.000001,
                    "Club representatives must use the same visual scale as other humans");
        }
        Set<Long> portraits = new HashSet<>();
        portraits.add(hash(CharacterArt.portrait(CharacterDesign.AGNES, 64)));
        for (NPC npc : world.npcs) {
            check(!npc.design.details().startsWith("Campus casuals"), "Missing authored design: " + npc.id);
            check(portraits.add(hash(CharacterArt.portrait(npc.design, 64))), "Repeated portrait: " + npc.name);
            double x = npc.x, y = npc.y;
            Rectangle2D collision = npc.collisionShape().getBounds2D();
            if ("library_2".equals(npc.id)) {
                check(Math.abs(collision.getWidth() - 23.2) < 0.000001
                                && Math.abs(collision.getHeight() - 6.4) < 0.000001,
                        "The reading NPC's collision footprint must retain its world dimensions");
            }
            BufferedImage sprite = new BufferedImage(240, 240, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = sprite.createGraphics();
            g.translate(120, 200);
            g.scale(6, 6);
            g.translate(-npc.x, -npc.y);
            AffineTransform before = g.getTransform();
            npc.drawBody(g);
            check(before.equals(g.getTransform()), "Drawing must preserve the caller's graphics transform");
            g.dispose();
            Rectangle2D bounds = npc.bodyBounds();
            Rectangle2D expanded = new Rectangle2D.Double(bounds.getX()-0.25, bounds.getY()-0.25,
                    bounds.getWidth()+0.5, bounds.getHeight()+0.5);
            for (int py=0; py<240; py++) for (int px=0; px<240; px++) {
                if ((sprite.getRGB(px,py) >>> 24) > 40) {
                    check(expanded.contains(npc.x+(px+0.5-120)/6.0,npc.y+(py+0.5-200)/6.0),
                            "The sprite exceeds its occlusion bounds: " + npc.name);
                }
            }
            check(npc.nameY()+5.6 < bounds.getMinY(), "Name must remain above the body: " + npc.name);
            check(collision.equals(npc.collisionShape().getBounds2D()), "Drawing must not resize NPC collisions");
            npc.update(0.05, world, -1000, -1000, true);
            check(npc.x == x && npc.y == y, "Modal pause must freeze movement");
            npc.reset();
            check(npc.x == x && npc.y == y, "Reset must retain original positions");
        }
        Player player = new Player();
        check(Player.NAME.equals("Agnes Demille"), "Player must use the requested identity");
        check(Player.RADIUS == 1.65, "Changing the art must not enlarge the player's collision radius");
        // Use the public input binding path so motion is tested through real game controls.
        JPanel controls = new JPanel();
        Input input = new Input(controls);
        controls.getActionMap().get(KeyEvent.VK_W + "_pressed").actionPerformed(null);
        player.update(0.05, input, world);
        check(Math.abs(player.y - (Player.SPAWN_Y - 4.5)) < 0.001 && player.x == Player.SPAWN_X,
                "Walking speed and spawn position must be retained");
        player.reset(); input.clear();
        controls.getActionMap().get(KeyEvent.VK_W + "_pressed").actionPerformed(null);
        controls.getActionMap().get(KeyEvent.VK_SHIFT + "_pressed").actionPerformed(null);
        player.update(0.05, input, world);
        check(Math.abs(player.y - (Player.SPAWN_Y - 6.75)) < 0.001, "Running speed must be retained");
        if (args.length > 0) {
            Path directory = Path.of(args[0]); Files.createDirectories(directory);
            ImageIO.write(gallery(world), "png", directory.resolve("characters.png").toFile());
            ImageIO.write(directions(), "png", directory.resolve("agnes-directions.png").toFile());
        }
        SwingUtilities.invokeAndWait(() -> {
            try {
                GamePanel game = new GamePanel(); game.setSize(1500,950);
                for (Component c : game.getComponents()) if (c instanceof AnnouncementPanel page)
                    page.getActionMap().get("close").actionPerformed(null);
                layout(game);
                if (args.length>0) snapshot(game,Path.of(args[0],"agnes-campus.png"));
                CampusWorld actors = (CampusWorld) field(game,"world");
                NPC professor = actors.npcs.stream().filter(n->n.id.equals("innovation_1")).findFirst().orElseThrow();
                var open = GamePanel.class.getDeclaredMethod("openChat",NPC.class); open.setAccessible(true);
                open.invoke(game,professor);
                ChatSidebar chat = (ChatSidebar) field(game,"chatSidebar");
                chat.pauseMessages();
                JLabel portrait = (JLabel) field(chat,"characterPortrait");
                check(portrait.getIcon() != null && portrait.getIcon().getIconWidth()==64,
                        "Chat must display the selected character's portrait");
                JLabel identity = (JLabel) field(chat,"characterLabel");
                check(identity.getText().contains(professor.name) && identity.getText().contains(professor.design.details()),
                        "Dialogue must show the selected person's identity and details");
                layout(game); layout(game);
                if (args.length>0) snapshot(game,Path.of(args[0],"character-chat.png"));
                game.stop();
            } catch (Exception exception) { throw new RuntimeException(exception); }
        });
        System.out.println("PASS: Near-realistic human scale, Agnes Demille, 19 unique NPC portraits, graphic bounds, name clearance, "
                + "unchanged collisions/walking/running, modal pause, reset and chat portraits");
    }

    private static BufferedImage gallery(CampusWorld world) {
        BufferedImage image = new BufferedImage(1260,984,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(17,35,49)); g.fillRect(0,0,image.getWidth(),image.getHeight());
        g.setColor(new Color(242,227,184)); g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,30));
        g.drawString("DKU / CAMPUS FACES",28,44);
        g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,14)); g.setColor(new Color(175,199,202));
        g.drawString("Agnes Demille and seventeen individual campus characters",30,72);
        for(int i=0;i<18;i++) {
            NPC npc = i==0?null:world.npcs.get(i-1);
            CharacterDesign look = npc==null?CharacterDesign.AGNES:npc.design;
            String name=npc==null?Player.NAME:npc.name;
            String role=npc==null?"YOU / CAMPUS EXPLORER":npc.role;
            int x=24+(i%6)*204,y=100+(i/6)*288;
            g.setColor(new Color(242,243,233)); g.fillRoundRect(x,y,192,272,16,16);
            g.drawImage(CharacterArt.portrait(look,42),x+12,y+14,null);
            g.setColor(new Color(29,59,75)); g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));
            g.drawString(name,x+62,y+31);
            g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,10));
            wrap(g,role,x+62,y+45,120);
            Graphics2D body=(Graphics2D)g.create();
            body.translate(x+96,y+(npc!=null&&npc.id.equals("library_2")?174:190)); body.scale(7,7);
            if(npc==null) { body.scale(CampusWorld.CHARACTER_SCALE, CampusWorld.CHARACTER_SCALE); CharacterArt.draw(body,look,0,1,0,false,false,false); }
            else { body.translate(-npc.x,-npc.y); npc.drawBody(body); }
            body.dispose();
            g.setColor(look.top()); g.fillRoundRect(x+14,y+209,164,3,3,3);
            g.setColor(new Color(79,95,99)); g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,11));
            wrap(g,look.details().replace(" · "," / "),x+14,y+230,164);
        }
        g.dispose(); return image;
    }

    private static BufferedImage directions() {
        BufferedImage image=new BufferedImage(960,310,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();g.setColor(new Color(237,242,233));g.fillRect(0,0,960,310);
        double[][] directions={{0,1},{1,0},{0,-1},{-1,0}};
        String[] labels={"Front","Right / walk","Back","Left / run"};
        for(int i=0;i<4;i++) {
            Graphics2D body=(Graphics2D)g.create();body.translate(120+i*240,250);body.scale(18,18);
            CharacterArt.draw(body,CharacterDesign.AGNES,directions[i][0],directions[i][1],0.8,i%2==1,i==3,false);
            body.dispose();g.setColor(new Color(28,63,83));g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,16));
            g.drawString(labels[i],60+i*240,285);
        }
        g.dispose();return image;
    }

    private static void wrap(Graphics2D g,String text,int x,int y,int width) {
        String line="";int row=0;
        for(String word:text.split(" ")) {
            if(!line.isEmpty()&&g.getFontMetrics().stringWidth(line+" "+word)>width) {
                g.drawString(line,x,y+row*15);row++;line=word;
            } else line=line.isEmpty()?word:line+" "+word;
        }
        g.drawString(line,x,y+row*15);
    }
    private static long hash(BufferedImage image) {
        long value=1125899906842597L;
        for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++) value=value*31+image.getRGB(x,y);
        return value;
    }
    private static Object field(Object object,String name) throws Exception {
        var f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);
    }
    private static void layout(Container parent) {
        parent.doLayout();for(Component child:parent.getComponents()) if(child instanceof Container c) layout(c);
    }
    private static void snapshot(JPanel panel,Path file) throws Exception {
        var image=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();panel.printAll(g);g.dispose();ImageIO.write(image,"png",file.toFile());
    }
    private static void check(boolean condition,String message) { if(!condition) throw new AssertionError(message); }
}
