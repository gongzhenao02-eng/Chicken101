import java.awt.Color;

/** Authored, stable character appearances, shared by world sprites and dialogue portraits. */
public record CharacterDesign(Color skin, Color hair, Color top, Color accent, Color bottom,
                              Hair hairstyle, Outfit outfit, Prop prop, boolean glasses, String details) {
    public enum Hair { CROP, SIDE_PART, BOB, LONG, PONYTAIL, BUN, CURLS, CAP, UNIFORM_CAP, HEADBAND,
                       BRAID, CURL_BUN, HALF_BUN }
    public enum Outfit { CARDIGAN, SKIRT, HOODIE, VARSITY, BLAZER, OVERALLS, VEST, RUNNER, UNIFORM, COAT }
    public enum Prop { SATCHEL, CAMERA, TAKEOUT, BOOK, RADIO, TABLET, COFFEE, LAPTOP, NOTES, HEADPHONES,
                       PHONE, WATCH, TOTE, KEYS, BOTTLE, BACKPACK, PORTFOLIO }

    public static final CharacterDesign AGNES = look(0xf0c4a8, 0x613f32, 0x367e81, 0xf7ecd5, 0x203e60,
            Hair.BOB, Outfit.SKIRT, Prop.SATCHEL, false, "Chestnut bob · teal ribbon · crossbody satchel");

    public static CharacterDesign forNPC(String id, boolean female) {
        if (id.startsWith("indoor_")) {
            return switch (Math.floorMod(id.hashCode(), 5)) {
                case 0 -> look(0xe0ad86, 0x342b29, 0x477473, 0xf4e0b4, 0x384655,
                        Hair.SIDE_PART, Outfit.VEST, Prop.NOTES, false, "Teal vest · notebook");
                case 1 -> look(0xeac79d, 0x382f2a, 0x56718a, 0xe8bc82, 0x3e454e,
                        Hair.BUN, Outfit.CARDIGAN, Prop.TABLET, true, "Blue cardigan · tablet");
                case 2 -> look(0xd6a780, 0x302b28, 0x9d694d, 0xf1d9a8, 0x303c54,
                        Hair.CROP, Outfit.OVERALLS, Prop.KEYS, false, "Canvas overalls · campus keys");
                case 3 -> look(0xc59679, 0x332727, 0x706684, 0xeecdad, 0x343e55,
                        Hair.BOB, Outfit.HOODIE, Prop.BOOK, false, "Plum hoodie · paperback");
                default -> look(0xedc6a5, 0x4c382c, 0x627957, 0xe6d3a8, 0x3f4955,
                        Hair.CURLS, Outfit.VARSITY, Prop.BOTTLE, true, "Sage jacket · water bottle");
            };
        }
        return switch (id) {
            case "conference_1" -> look(0xefc7ab, 0x50372d, 0xd3a052, 0xf5e8c8, 0x354a63,
                    Hair.BOB, Outfit.HOODIE, Prop.CAMERA, false, "Honey hoodie · bob haircut · little camera");
            case "delivery_1" -> look(0xe7b491, 0x302d2c, 0x3c817e, 0xefe3c8, 0x294f57,
                    Hair.PONYTAIL, Outfit.OVERALLS, Prop.TAKEOUT, false, "Teal overalls · phone · takeaway bag");
            case "lake_1" -> look(0xc48c65, 0x302722, 0x438c7a, 0xe8d3a6, 0x3b4054,
                    Hair.CAP, Outfit.VARSITY, Prop.HEADPHONES, false, "Rust cap · headphones · striped skateboard");
            case "library_2" -> look(0xf0c5a7, 0x624339, 0x9f6d85, 0xeee3c9, 0x344b5c,
                    Hair.BOB, Outfit.CARDIGAN, Prop.BOOK, true, "Round glasses · plum cardigan · open book");
            case "security_1" -> look(0xd4a279, 0x29282b, 0x263e5b, 0xd4bc74, 0x263344,
                    Hair.UNIFORM_CAP, Outfit.UNIFORM, Prop.RADIO, false, "Peaked cap · gold badge · shoulder radio");
            case "security_south" -> look(0xe1ad86, 0x372f31, 0x2e435a, 0xe0c58d, 0x25364a,
                    Hair.UNIFORM_CAP, Outfit.UNIFORM, Prop.KEYS, true, "Round glasses · brass keys");
            case "security_west" -> look(0xbc8c6d, 0x35292b, 0x344954, 0xe1c49a, 0x273846,
                    Hair.UNIFORM_CAP, Outfit.UNIFORM, Prop.RADIO, false, "Slate uniform · shoulder radio");
            case "library_1" -> look(0xe9b593, 0x332d31, 0x467f8b, 0xe9c17c, 0x35485b,
                    Hair.BUN, Outfit.OVERALLS, Prop.TABLET, true, "Maker overalls · glasses · sketch tablet");
            case "community_west_1" -> look(0xeac2a4, 0x3f322b, 0xb56745, 0xf4dec1, 0x4c5448,
                    Hair.BUN, Outfit.CARDIGAN, Prop.COFFEE, false, "Rust cardigan · pinned bun · coffee cup");
            case "wdr_1" -> look(0x986b50, 0x2c2425, 0x4a688d, 0xe8d7b6, 0x314052,
                    Hair.LONG, Outfit.BLAZER, Prop.LAPTOP, false, "Blue blazer · long hair · laptop sleeve");
            case "innovation_1" -> look(0xd9ad8c, 0x8d9395, 0x777b79, 0xecdab6, 0x3e4a57,
                    Hair.SIDE_PART, Outfit.BLAZER, Prop.NOTES, true, "Silver hair · round frames · research notes");
            case "innovation_2" -> look(0xe7ba98, 0x292b30, 0x244b78, 0xf3deab, 0x374654,
                    Hair.SIDE_PART, Outfit.VARSITY, Prop.LAPTOP, true, "Navy varsity jacket · glasses · laptop");
            case "ccte_1" -> look(0xbe8b69, 0x382b24, 0xd28b47, 0xeee3bd, 0x354653,
                    Hair.CURLS, Outfit.HOODIE, Prop.HEADPHONES, false, "Amber hoodie · curls · over-ear headphones");
            case "academic_1" -> look(0xe5b48d, 0x5a4030, 0x69836c, 0xf3e2bd, 0x354459,
                    Hair.SIDE_PART, Outfit.VEST, Prop.BOOK, false, "Sage vest · side-parted hair · notebook");
            case "field_1" -> look(0xaf7c58, 0x29272a, 0x338a96, 0xf4e9cd, 0x293f55,
                    Hair.HEADBAND, Outfit.RUNNER, Prop.WATCH, false, "White headband · race singlet · running watch");
            case "landmark_1" -> look(0xedbd99, 0x46382c, 0x90515b, 0xe5d1b0, 0x40516b,
                    Hair.CURLS, Outfit.VARSITY, Prop.PHONE, false, "Burgundy jacket · tousled hair · phone");
            case "employee_1" -> look(0xe4b898, 0x443531, 0xd8c8aa, 0x8c566c, 0x565260,
                    Hair.BOB, Outfit.COAT, Prop.TOTE, false, "Sand coat · berry scarf · canvas tote");
            case "residence_1" -> look(0xb48469, 0x302629, 0x7a689e, 0xf0d8a3, 0x39485b,
                    Hair.PONYTAIL, Outfit.CARDIGAN, Prop.KEYS, false, "Lavender cardigan · RA lanyard · key ring");
            case "sports_1" -> look(0xc39370, 0x45312c, 0xcb7773, 0xeedbba, 0x354451,
                    Hair.BUN, Outfit.RUNNER, Prop.BOTTLE, false, "Coral training top · tied bun · water bottle");
            default -> look(0xe9bc98, 0x46352e, 0x4d7f91, 0xefdcb5, 0x354557,
                    female ? Hair.PONYTAIL : Hair.CROP, Outfit.CARDIGAN, Prop.BOOK, false,
                    "Campus casuals · notebook");
        };
    }

    private static CharacterDesign look(int skin, int hair, int top, int accent, int bottom,
                                        Hair hairstyle, Outfit outfit, Prop prop, boolean glasses, String details) {
        return new CharacterDesign(new Color(skin), new Color(hair), new Color(top), new Color(accent),
                new Color(bottom), hairstyle, outfit, prop, glasses, details);
    }
}
