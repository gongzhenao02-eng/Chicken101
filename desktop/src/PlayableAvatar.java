import java.awt.Color;
import java.util.Arrays;

/** A stable save ID, preview art and the matching animated in-world design. */
enum PlayableAvatar {
    QINGHE("01-qinghe", "青禾", "叶形发夹、青绿马甲与暖橙挎包", 0xf0bd94, 0x694030, 0x246b68, 0xe9a36a, 0x29354d,
            CharacterDesign.Hair.BOB, CharacterDesign.Outfit.VEST, CharacterDesign.Prop.SATCHEL, false),
    MONING("02-moning", "墨宁", "斜辫、深梅工装与随身相机", 0xb87449, 0x322623, 0x413b45, 0x824264, 0x613650,
            CharacterDesign.Hair.BRAID, CharacterDesign.Outfit.BLAZER, CharacterDesign.Prop.CAMERA, false),
    ZHENSHU("03-zhenshu", "榛书", "铜棕卷髻、苔绿开衫与手账", 0xeaba92, 0x8a4028, 0x657744, 0xd8a53e, 0x483447,
            CharacterDesign.Hair.CURL_BUN, CharacterDesign.Outfit.SKIRT, CharacterDesign.Prop.BOOK, false),
    XINGRAN("04-xingran", "星苒", "浅紫半扎发、星月拉链与蓝色小包", 0xe8b48b, 0x9684a3, 0x9273a2, 0x739fb5, 0xcfb797,
            CharacterDesign.Hair.HALF_BUN, CharacterDesign.Outfit.HOODIE, CharacterDesign.Prop.SATCHEL, false),
    LINYUE("05-linyue", "林越", "黑色卷发、细框眼镜与青绿结构西装", 0xd99a63, 0x3b2b28, 0x27373a, 0x4c9682, 0x2e3139,
            CharacterDesign.Hair.CURLS, CharacterDesign.Outfit.BLAZER, CharacterDesign.Prop.BACKPACK, true),
    WENCHE("06-wenche", "闻澈", "金棕侧分、暖白长外套与陶土色作品夹", 0xeac094, 0xa17746, 0xefe7d7, 0xcf765b, 0x363638,
            CharacterDesign.Hair.SIDE_PART, CharacterDesign.Outfit.COAT, CharacterDesign.Prop.PORTFOLIO, false);

    final String id;
    final String label;
    final String description;
    final CharacterDesign design;

    PlayableAvatar(String id, String label, String description, int skin, int hair, int top, int accent, int bottom,
                   CharacterDesign.Hair style, CharacterDesign.Outfit outfit, CharacterDesign.Prop prop, boolean glasses) {
        this.id = id;
        this.label = label;
        this.description = description;
        design = new CharacterDesign(new Color(skin), new Color(hair), new Color(top), new Color(accent),
                new Color(bottom), style, outfit, prop, glasses, description);
    }

    static PlayableAvatar find(String id) {
        return Arrays.stream(values()).filter(avatar -> avatar.id.equals(id)).findFirst().orElse(null);
    }
}
