shader_type spatial;
render_mode cull_disabled;
uniform sampler2D painted : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D aggregate : hint_normal, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D rough : filter_linear_mipmap_anisotropic, repeat_enable;
uniform float relief;
void fragment() {
    ALBEDO = texture(painted, UV).rgb;
    NORMAL_MAP = texture(aggregate, UV2).rgb;
    NORMAL_MAP_DEPTH = relief;
    ROUGHNESS = texture(rough, UV2).g;
    METALLIC = 0.0;
}
