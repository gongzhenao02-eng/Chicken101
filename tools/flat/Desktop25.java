import java.nio.file.*;
/** Dedicated V1 player root. Old player data always stays where it is. */
public final class Desktop25 {
    static void profile(String channel) throws Exception {
        Path dir=Path.of(System.getProperty("user.home"),".dku-online-v1",channel);
        Files.createDirectories(dir);
        System.setProperty("user.home",dir.toString());
    }
    public static void main(String[] args) throws Exception {
        profile("desktop");
        Main.main(args);
    }
}
