import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** World-anchored materials, painted once at close-up resolution. */
final class CampusSurfaces {
    static final TexturePaint LOBBY_STONE = masonry(0xb6bbb8, 11, 8, false);
    static final TexturePaint GRANITE = masonry(0xaeb2ae, 8, 4, true);
    static final TexturePaint LIMESTONE = masonry(0xdacdb1, 12, 5, false);
    static final TexturePaint ROOF = masonry(0xc5cac3, 16, 9, false);
    static final TexturePaint ASPHALT = aggregate(0x626e73, false);
    static final TexturePaint GROUND = aggregate(0xc1c9ab, true);
    static final TexturePaint HEDGE = hedge();

    private CampusSurfaces() { }

    private static TexturePaint masonry(int rgb, int width, int height, boolean banded) {
        int unit = 5, w = width * unit, h = height * unit;
        BufferedImage tile = new BufferedImage(w * 4, h * 6, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = tile.createGraphics();
        Random random = new Random(rgb);
        Color base = new Color(rgb);
        for (int row = 0; row < 6; row++) {
            int offset = (row % 2) * w / 2;
            for (int col = -1; col < 4; col++) {
                int x = col * w + offset, y = row * h;
                int tone = random.nextInt(9) - 4 - (banded && row == 0 ? 10 : 0);
                g.setColor(tint(base, tone));
                g.fillRect(x, y, w, h);
                g.setColor(tint(base, -21));
                g.drawLine(x, y, x + w - 1, y);
                g.drawLine(x, y, x, y + h - 1);
                g.setColor(tint(base, 11));
                g.drawLine(x + 1, y + 1, x + w - 1, y + 1);
            }
        }
        speckles(g, tile.getWidth(), tile.getHeight(), random, 7);
        g.dispose();
        return new TexturePaint(tile, new Rectangle2D.Double(0, 0, width * 4, height * 6));
    }

    private static TexturePaint aggregate(int rgb, boolean grass) {
        BufferedImage tile = new BufferedImage(192, 192, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = tile.createGraphics();
        Random random = new Random(rgb);
        g.setColor(new Color(rgb));
        g.fillRect(0, 0, 192, 192);
        speckles(g, 192, 192, random, grass ? 25 : 33);
        if (grass) {
            for (int i = 0; i < 130; i++) {
                int x = random.nextInt(192), y = random.nextInt(192);
                g.setColor(new Color(86, 110, 75, 42));
                g.drawLine(x, y, x + 2, y - 3);
                g.setColor(new Color(255, 244, 189, 85));
                g.drawLine(x + 1, y, x + 4, y - 2);
            }
        }
        g.dispose();
        return new TexturePaint(tile, new Rectangle2D.Double(0, 0, 48, 48));
    }

    private static void speckles(Graphics2D g, int w, int h, Random random, int alpha) {
        Color light = new Color(255, 250, 227, alpha), dark = new Color(45, 60, 66, alpha);
        for (int i = 0; i < w * h / 4; i++) {
            g.setColor(random.nextBoolean() ? light : dark);
            g.fillRect(random.nextInt(w), random.nextInt(h), 1, 1);
        }
    }

    private static Color tint(Color c, int n) {
        return new Color(c.getRed() + n, c.getGreen() + n, c.getBlue() + n);
    }

    private static TexturePaint hedge() {
        BufferedImage tile = new BufferedImage(96, 96, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = tile.createGraphics();
        g.setColor(new Color(0x607456));
        g.fillRect(0, 0, 96, 96);
        Random random = new Random(137);
        Color[] leaves = {new Color(0x7f9067), new Color(0x748859), new Color(0x53694d), new Color(0x94a378)};
        for (int i = 0; i < 1100; i++) {
            g.setColor(leaves[random.nextInt(leaves.length)]);
            g.fillOval(random.nextInt(96), random.nextInt(96), 2 + random.nextInt(4), 2);
        }
        g.dispose();
        return new TexturePaint(tile, new Rectangle2D.Double(0, 0, 18, 18));
    }
}
