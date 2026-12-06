import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registered, read-only plans. A ring set includes its holes and detached wings. */
final class CampusGeometryData {
    record RoofPart(String object, String material, double height, Shape shape) { }
    record Entry(String id, String name, Shape footprint, Shape outline, double height,
                 List<RoofPart> parts, Point2D.Double center, double angle) { }
    record Ground(String object, String kind, Shape shape) { }
    private static final Map<String, Entry> BUILDINGS = new LinkedHashMap<>();
    private static Shape originalLibraryOutline;
    private static final Map<String, Ground> GROUNDS = new LinkedHashMap<>();

    static {
        try (var reader = new BufferedReader(new InputStreamReader(
                GameAssets.open("data/campus-model/plans.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("\t", -1);
                switch (f[0]) {
                    case "B" -> BUILDINGS.put(f[1], new Entry(f[1], f[2], shape(f[4]),
                            shape(f[5]), Double.parseDouble(f[3]), new ArrayList<>(),
                            ModelCoordinateMapper.point(Double.parseDouble(f[6]),Double.parseDouble(f[7])),
                            -Math.toRadians(Double.parseDouble(f[8]))));
                    case "R" -> BUILDINGS.get(f[1]).parts().add(new RoofPart(f[2], f[3],
                            Double.parseDouble(f[4]), shape(f[5])));
                    case "G" -> {
                        Shape ground = shape(f[3]);
                        if (f[1].equals("Library | elliptical garden")) {
                            double setback = LibraryPaving.gardenSetback() * ModelCoordinateMapper.SCALE;
                            ground = java.awt.geom.AffineTransform.getTranslateInstance(0, setback)
                                    .createTransformedShape(ground);
                        }
                        GROUNDS.put(f[1], new Ground(f[1], f[2], ground));
                    }
                    default -> throw new IOException("Unrecognized campus plan row " + f[0]);
                }
            }
            BUILDINGS.computeIfPresent("11", (id, b) -> {
                originalLibraryOutline = b.outline;
                var transform = LibraryPaving.assemblyTransform();
                double scale = transform.getScaleX();
                var parts = b.parts.stream().map(part -> new RoofPart(part.object, part.material,
                        part.height * scale, transform.createTransformedShape(part.shape))).toList();
                return new Entry(id, b.name, transform.createTransformedShape(b.footprint),
                        transform.createTransformedShape(b.outline), b.height * scale, parts, b.center, b.angle);
            });
            BUILDINGS.replaceAll((id,b) -> new Entry(id,b.name,b.footprint,b.outline,b.height,List.copyOf(b.parts),b.center,b.angle));
        } catch (IOException | RuntimeException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    private static Shape shape(String rings) {
        var path = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        for (String ring : rings.split("\\|")) {
            if (ring.isEmpty()) continue;
            boolean first = true;
            for (String vertex : ring.split(" ")) {
                String[] xy = vertex.split(",");
                var p = ModelCoordinateMapper.point(Double.parseDouble(xy[0]), Double.parseDouble(xy[1]));
                if (first) path.moveTo(p.x, p.y);
                else path.lineTo(p.x, p.y);
                first = false;
            }
            path.closePath();
        }
        return path;
    }

    static Entry layer(CampusWorld.Building building) {
        return layer(building.name, building.legacyShape);
    }

    static Entry layer(String name, Shape original) {
        if (name.equals("Faculty Residence Quad")) {
            Rectangle2D bounds = original.getBounds2D();
            return BUILDINGS.get(bounds.getWidth() < 70 ? "04N" : "04");
        }
        for (Entry entry : BUILDINGS.values()) if (entry.name.equals(name)) return entry;
        return null;
    }

    static Shape originalLibraryOutline() { return originalLibraryOutline; }
    static Entry entry(String id) { return BUILDINGS.get(id); }
    static List<Entry> entries() { return List.copyOf(BUILDINGS.values()); }
    static List<Ground> grounds() { return List.copyOf(GROUNDS.values()); }
    static Shape ground(String object) {
        var item = GROUNDS.get(object);
        return item == null ? null : item.shape;
    }
    static Area groundKind(String kind) {
        var area = new Area();
        for (Ground item : GROUNDS.values()) if (item.kind.equals(kind)) area.add(new Area(item.shape));
        return area;
    }
}
