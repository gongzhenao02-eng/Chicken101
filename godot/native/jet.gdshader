shader_type spatial;
render_mode unshaded, cull_disabled;
global uniform vec4 era28;
global uniform vec4 cap28;
global uniform vec4 touch33;
varying vec3 jetPos;
// DKU_SHARED_JET
void vertex(){
    VERTEX=fountain33(VERTEX);
    jetPos=VERTEX;
}
void fragment(){
    vec4 jet=spray33(jetPos);
    vec3 q=jet.rgb;
    ALBEDO=OUTPUT_IS_SRGB?q:q*q;
    ALPHA=jet.a;
}
