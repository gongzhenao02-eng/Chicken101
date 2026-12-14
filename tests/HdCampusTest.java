import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.geom.Rectangle2D;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

/** Checks atlas registration, the scaled library and both Sports Complex light variants. */
public final class HdCampusTest {
    public static void main(String[] args) throws Exception {
        String root = ObliqueTiles.ROOT;
        int buildings = 0, files = 0;
        try (var base = rows("data/campus-model/oblique/origins.tsv"); var hd = rows(root + "tiles.tsv")) {
            for (String line; (line = hd.readLine()) != null;) {
                String[] item = line.split("\t");
                String group = item[0];
                String row = base.readLine();
                check(row != null && row.startsWith(group + "\t"), "Registered group " + group);
                String[] origin = row.split("\t");
                int width = Integer.parseInt(item[1]), height = Integer.parseInt(item[2]);
                var model = CampusGeometryData.entry(group);
                var sprite = ObliqueBuildings.forModel(model,CampusDepthMode.OBLIQUE);
                var anchor = ModelCoordinateMapper.point(Double.parseDouble(origin[1]), -Double.parseDouble(origin[2]));
                double unit = ModelCoordinateMapper.SCALE / 42;
                if (group.equals("11")) {
                    LibraryPaving.assemblyTransform().transform(anchor, anchor);
                    unit *= LibraryPaving.assemblyScale();
                }
                var expected = new Rectangle2D.Double(anchor.x, anchor.y, width * unit, height * unit);
                var actual = sprite.bounds;
                check(Math.abs(actual.getX() - expected.x) < .0001 && Math.abs(actual.getY() - expected.y) < .0001
                                && Math.abs(actual.getWidth() - expected.width) < .0001
                                && Math.abs(actual.getHeight() - expected.height) < .0001,
                        "World registration " + group + ": expected " + expected + ", got " + actual);
                if (group.equals("11")) checkLibraryTile(sprite, unit, width, height);
                try (var data = GameAssets.open(root + group + "-height.png")) {
                    var depth = ImageIO.read(data);
                    check(depth.getWidth() * 6 == width && depth.getHeight() * 6 == height, "Depth registration " + group);
                }
                for (String light : new String[]{"day","sunset"}) {
                    for (int factor : new int[]{1,2,6}) {
                        for (int y = 0; y * 384 < height / factor; y++) {
                            for (int x = 0; x * 384 < width / factor; x++) {
                                try (var stream = GameAssets.open(root + group + "/" + light + "/" + factor + "/"
                                        + x + "-" + y + ".png")) {
                                    check(stream.read() == 137, "Missing PNG signature");
                                    files++;
                                }
                            }
                        }
                    }
                }
                buildings++;
            }
            check(base.readLine() == null && buildings == 23, "Incomplete campus");
        }
        var sport = ObliqueBuildings.forModel(CampusGeometryData.entry("12"), CampusDepthMode.OBLIQUE);
        var day = paint(sport, false);
        var sunset = paint(sport, true);
        int visible = 0, different = 0;
        for (int y = 0; y < day.getHeight(); y += 3) {
            for (int x = 0; x < day.getWidth(); x += 3) {
                int a = day.getRGB(x, y), b = sunset.getRGB(x, y);
                check((a >>> 24) == (b >>> 24), "Sunset shifted an opaque edge");
                if (a >>> 24 != 0) visible++;
                if (a != b) different++;
            }
        }
        check(visible > 20_000 && different > 15_000, "Both material variants should paint the same building");
        System.out.printf("PASS: %d registered building groups, %d packaged tile PNGs, native HD day/sunset%n",
                buildings, files);
    }

    // Render through the actual building, so falling back to the low-resolution day
    // sprite or drawing unscaled tiles cannot pass by returning the right bounds.
    private static void checkLibraryTile(ObliqueBuildings library, double unit, int width, int height) throws Exception {
        int col = width / 2 / 384, row = height / 2 / 384;
        double x = library.bounds.getX() + col * 384 * unit;
        double y = library.bounds.getY() + row * 384 * unit;
        try (var stream = GameAssets.open(ObliqueTiles.ROOT + "11/sunset/1/" + col + "-" + row + ".png")) {
            var tile = ImageIO.read(stream);
            // Exclude the two-pixel gutter on each side.
            var image = new BufferedImage(tile.getWidth() - 4, tile.getHeight() - 4, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = image.createGraphics();
            try {
                g.scale(1 / unit, 1 / unit);
                g.translate(-x, -y);
                var view = new Rectangle2D.Double(x, y, image.getWidth() * unit, image.getHeight() * unit);
                library.draw(g, CampusGeometryData.entry("11"), false, null, view, false, true);
            } finally {
                g.dispose();
            }
            int opaque = 0;
            for (int j = 1; j < image.getHeight() - 1; j += 5) {
                for (int i = 1; i < image.getWidth() - 1; i += 5) {
                    int source = tile.getRGB(i + 2, j + 2);
                    if ((source >>> 24) != 255) continue;
                    opaque++;
                    check(image.getRGB(i, j) == source, "Misaligned library sunset tile at " + i + "," + j);
                }
            }
            check(opaque > 0, "No visible library tile samples");
        }
    }

    private static BufferedImage paint(ObliqueBuildings sport, boolean sunset) {
        var image = new BufferedImage(700, 560, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        double x = sport.bounds.getCenterX() - 16, y = sport.bounds.getCenterY() + 11;
        g.scale(20,20);
        g.translate(-x,-y);
        ObliqueTiles.forId("12").draw(g,sport.bounds,new Rectangle2D.Double(x,y,35,28),sunset);
        g.dispose();
        return image;
    }

    private static BufferedReader rows(String file) throws Exception {
        return new BufferedReader(new InputStreamReader(GameAssets.open(file), StandardCharsets.UTF_8));
    }

    private static void check(boolean ok, String error) {
        if (!ok) throw new AssertionError(error);
    }
}
