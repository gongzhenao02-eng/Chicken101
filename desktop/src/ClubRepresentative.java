import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** A stationary character whose information uses the same panel as a building. */
final class ClubRepresentative {
    static final String CCTE_ENTRANCE = "CCTE entrance";
    private static final String SOURCE = "https://docs.qq.com/sheet/DTGtNaE9VYWVabGpH?tab=BB08J2";
    private static final Font LABEL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 3);
    private static final Color BADGE = new Color(28, 78, 65);
    private static final Color BADGE_TEXT = new Color(225, 255, 194);
    private static final int[] SKIN_COLORS = {0xf0c4a8, 0xd9a47e, 0xa97654, 0xe2b894, 0xbf8c73};
    private static final int[] HAIR_COLORS = {0x352b2e, 0x514033, 0x6e4838, 0x282831};

    enum Theme {
        SERVICE(0x3c8975, CharacterDesign.Outfit.CARDIGAN, CharacterDesign.Prop.NOTES),
        BUSINESS(0x3a6688, CharacterDesign.Outfit.BLAZER, CharacterDesign.Prop.LAPTOP),
        ARTS(0xa05775, CharacterDesign.Outfit.OVERALLS, CharacterDesign.Prop.TABLET),
        SCIENCE(0x526b96, CharacterDesign.Outfit.VEST, CharacterDesign.Prop.BOOK),
        LIFE(0xb87749, CharacterDesign.Outfit.HOODIE, CharacterDesign.Prop.TOTE),
        SPORTS(0x34818e, CharacterDesign.Outfit.RUNNER, CharacterDesign.Prop.BOTTLE),
        NATURE(0x678151, CharacterDesign.Outfit.VEST, CharacterDesign.Prop.CAMERA),
        MUSIC(0x8264a2, CharacterDesign.Outfit.VARSITY, CharacterDesign.Prop.HEADPHONES),
        TECH(0x3e7c93, CharacterDesign.Outfit.HOODIE, CharacterDesign.Prop.LAPTOP);

        final Color color;
        final CharacterDesign.Outfit outfit;
        final CharacterDesign.Prop prop;

        Theme(int color, CharacterDesign.Outfit outfit, CharacterDesign.Prop prop) {
            this.color = new Color(color);
            this.outfit = outfit;
            this.prop = prop;
        }
    }

    record Profile(String id, String name, String label, String location, Theme theme, String rows, String summary,
                   List<String> posters) { }

    final Profile profile;
    CampusWorld.Place information;
    double x, y;
    private String customName;
    private String customSummary;
    private final CampusContent.Position home;
    final Ellipse2D collision;
    private final CharacterDesign design;
    private final Rectangle2D bounds;

    ClubRepresentative(Profile profile, double x, double y) {
        this.profile = profile;
        this.x = x;
        this.y = y;
        collision = new Ellipse2D.Double(x - 1.6, y - 1.6, 3.2, 3.2);
        home = new CampusContent.Position(x, y);
        updateInformation();
        Rectangle2D local = CharacterArt.bounds();
        double scale = CampusWorld.CHARACTER_SCALE;
        bounds = new Rectangle2D.Double(x + local.getX() * scale, y + local.getY() * scale,
                local.getWidth() * scale, local.getHeight() * scale);
        int seed = profile.id().hashCode();
        CharacterDesign.Hair[] hair = {CharacterDesign.Hair.CROP, CharacterDesign.Hair.BOB,
                CharacterDesign.Hair.BUN, CharacterDesign.Hair.CURLS, CharacterDesign.Hair.PONYTAIL,
                CharacterDesign.Hair.SIDE_PART};
        design = new CharacterDesign(new Color(SKIN_COLORS[Math.floorMod(seed, SKIN_COLORS.length)]),
                new Color(HAIR_COLORS[Math.floorMod(seed / 13, HAIR_COLORS.length)]),
                profile.theme().color, new Color(242, 218, 162), new Color(48, 64, 81),
                hair[Math.floorMod(seed / 7, hair.length)], profile.theme().outfit,
                profile.theme().prop, (seed & 3) == 0, profile.name());
    }

    String label() { return customName == null ? profile.label() : customName; }
    BufferedImage portrait() { return CharacterArt.portrait(design, 64); }
    CampusContent.Position homePosition() { return home; }

    void applyContent(CampusContent.Edit edit, boolean allowMove) {
        if (edit.name() != null) customName = edit.name();
        customSummary = edit.text();
        if (allowMove && edit.position() != null) {
            bounds.setRect(bounds.getX() + edit.position().x() - x, bounds.getY() + edit.position().y() - y,
                    bounds.getWidth(), bounds.getHeight());
            x = edit.position().x();
            y = edit.position().y();
            collision.setFrame(x - 1.6, y - 1.6, 3.2, 3.2);
        }
        updateInformation();
    }

    private void updateInformation() {
        String location = home.x() != x || home.y() != y ? "自定义站位" :
                CCTE_ENTRANCE.equals(profile.location()) ? "CCTE 附近步道" : profile.location() + " 附近步道";
        String description = "**社团介绍**\n" + (customSummary == null ? profile.summary() : customSummary)
                + "\n\n**游戏内位置**\n" + location
                + "\n\n**报名与联系**\n最新招募和联络方式请看学生整理的原表。"
                + "\n[DKU Clubs List (2026 Fall)](" + SOURCE + ") · 原表第 " + profile.rows() + " 行";
        String display = customName == null ? profile.name() : customName;
        information = new CampusWorld.Place(display, description, x, y, display, profile.posters(), true);
    }

    Rectangle2D bodyBounds() {
        return bounds;
    }

    void drawBody(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.scale(CampusWorld.CHARACTER_SCALE, CampusWorld.CHARACTER_SCALE);
        CharacterArt.draw(g, design, 0, 1, 0, false, false, false);
        g.dispose();
    }

    void drawLabel(Graphics2D g, boolean showClubName) {
        String label = showClubName ? label() : "CLUB";
        g.setFont(LABEL_FONT);
        int width = g.getFontMetrics().stringWidth(label);
        int left = (int) Math.round(x - width / 2.0);
        int top = (int) Math.round(bodyBounds().getMinY() - 7);
        g.setColor(BADGE);
        g.fillRoundRect(left - 2, top, width + 4, 5, 2, 2);
        g.setColor(BADGE_TEXT);
        g.drawString(label, left, top + 4);
    }

    static List<Profile> loadProfiles() {
        List<Profile> profiles = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                GameAssets.open("data/clubs.tsv"), StandardCharsets.UTF_8))) {
            reader.readLine();
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank()) continue;
                String[] fields = line.split("\t", -1);
                if (fields.length != 8) throw new IOException("Invalid club row: " + line);
                List<String> posters = fields[7].isEmpty() ? List.of()
                        : java.util.Arrays.stream(fields[7].split(","))
                                .map(name -> "images/clubs/" + name)
                                .filter(GameAssets::isAvailable)
                                .toList();
                profiles.add(new Profile(fields[0], fields[1], fields[2], fields[3],
                        Theme.valueOf(fields[4].toUpperCase(java.util.Locale.ROOT)), fields[5], fields[6], posters));
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load the campus club list", exception);
        }
        return List.copyOf(profiles);
    }
}
