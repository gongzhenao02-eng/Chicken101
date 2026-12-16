shader_type spatial;
render_mode unshaded, cull_disabled, depth_draw_never;
global uniform vec4 eye28;
global uniform vec4 rim28;
global uniform vec4 cap28;
global uniform vec4 sun28;
global uniform vec4 cloud28;
varying vec3 panel33;
varying vec3 facing33;
void vertex(){
    panel33=(MODEL_MATRIX*vec4(VERTEX,1.)).xyz;
    facing33=MODEL_NORMAL_MATRIX*NORMAL;
}
// DKU_SHARED_GLASS
void fragment(){
    vec4 pane=pavilion33(panel33,facing33);
    ALBEDO=OUTPUT_IS_SRGB?pane.rgb:pane.rgb*pane.rgb;
    ALPHA=pane.a;
}
