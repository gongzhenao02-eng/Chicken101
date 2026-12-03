import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Timespan;

@Name("dku.CampusFrame")
@Label("DKU campus paint callback")
@Category({"DKU", "Rendering"})
final class CampusFrameEvent extends Event {
    static final boolean ENABLED = Boolean.getBoolean("dku.profileFrames");
    @Timespan(Timespan.NANOSECONDS) long interval;
    @Timespan(Timespan.NANOSECONDS) long tick;
    @Timespan(Timespan.NANOSECONDS) long terrain;
    @Timespan(Timespan.NANOSECONDS) long buildings;
    @Timespan(Timespan.NANOSECONDS) long staticShadows;
    @Timespan(Timespan.NANOSECONDS) long dynamicShadows;
    @Timespan(Timespan.NANOSECONDS) long facilities;
    @Timespan(Timespan.NANOSECONDS) long actors;
    @Timespan(Timespan.NANOSECONDS) long hud;
    @Timespan(Timespan.NANOSECONDS) long miniMap;
    long tileDecodes;
    long tileEvictions;
    boolean indoor;
    boolean sunset;

    void after(long start,long last, TileLoadQueue.Metrics tiles) {
        interval=last==0?0:start-last;
        tileDecodes=tiles.decodes();
        tileEvictions=tiles.evictions();
        end();
        commit();
    }
}
