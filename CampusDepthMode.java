/** Elevation affects drawing only. The orthographic ground and its coordinates stay fixed. */
enum CampusDepthMode {
    FLAT("纯 2D", 0), SUBTLE("轻 2.5D", .18), ENHANCED("增强 2.5D", .32);

    private final String label;
    final double elevation;

    CampusDepthMode(String label, double elevation) {
        this.label = label;
        this.elevation = elevation;
    }

    CampusDepthMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override public String toString() { return label; }
}
