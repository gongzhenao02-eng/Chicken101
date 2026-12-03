/** Elevation affects drawing only. The orthographic ground and its coordinates stay fixed. */
enum CampusDepthMode {
    FLAT("纯 2D", 0), SUBTLE("轻 2.5D", .18), ENHANCED("增强 2.5D", .32),
    OBLIQUE("校园斜俯视", .82 * ModelCoordinateMapper.SCALE),
    PEDESTRIAN("行人视角", OBLIQUE.elevation);

    private final String label;
    final double elevation;

    CampusDepthMode(String label, double elevation) {
        this.label = label;
        this.elevation = elevation;
    }

    CampusDepthMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    CampusDepthMode mapProjection() {
        return this == PEDESTRIAN ? OBLIQUE : this;
    }

    @Override public String toString() { return label; }
}
