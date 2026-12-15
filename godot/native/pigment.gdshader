shader_type spatial;
render_mode cull_disabled, diffuse_burley, specular_disabled;
void fragment(){
    vec3 dye=OUTPUT_IS_SRGB ? pow(max(COLOR.rgb,vec3(0.0)),vec3(.454545)) : COLOR.rgb;
    ALBEDO = dye*.88;
    ROUGHNESS=.93;
    EMISSION = dye * (OUTPUT_IS_SRGB ? .17 : .06);
}
