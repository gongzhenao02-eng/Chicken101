shader_type spatial;
render_mode unshaded,cull_disabled;
global uniform vec4 sun28;
global uniform vec4 rim28;
global uniform vec4 cap28;
global uniform vec4 cloud28;
varying vec3 wood33;
varying vec3 normal33;
void vertex(){
    wood33=(MODEL_MATRIX*vec4(VERTEX,1.)).xyz;
    normal33=MODEL_NORMAL_MATRIX*NORMAL;
}
// DKU_SHARED_EAVE
void fragment(){
    vec3 film=frame33(COLOR.rgb,normalize(normal33),wood33);
    ALBEDO=OUTPUT_IS_SRGB?film:film*film;
}
