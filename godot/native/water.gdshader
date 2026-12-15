shader_type spatial;
render_mode cull_disabled;
uniform vec3 tint : source_color;
uniform float phase;
uniform float rain;
varying vec2 shore;
void vertex() {
    shore = (MODEL_MATRIX*vec4(VERTEX,1.)).xz;
}
void fragment() {
    vec2 waves=vec2(sin(dot(shore,vec2(2.,1.))+phase),cos(dot(shore,vec2(-1.,4.))-phase*1.46));
    float ring=length(fract(shore*.42)-.5);
    float drops=rain*.08*sin(ring*75.-phase*6.)*smoothstep(0.,.25,.45-ring);
    NORMAL=normalize(NORMAL+vec3(waves*.064+drops,0.));
    float fresnel=pow(1.-clamp(dot(NORMAL,VIEW),0.,1.),3.);
    ALBEDO=mix(tint,vec3(.07,.34,.35),.16+.06*waves.x+fresnel*.55);
    ROUGHNESS=.24;
    METALLIC=.12;
}
