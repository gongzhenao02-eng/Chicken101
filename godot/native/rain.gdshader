shader_type spatial;
render_mode unshaded,cull_disabled,depth_draw_never;
global uniform vec4 era28;
global uniform vec4 eye28;
global uniform vec4 cloud28;
uniform vec4 center28;
varying float opacity28;
// DKU_SHARED_RAIN
void vertex(){
    vec4 drop=shower28(VERTEX.xy,float(INSTANCE_ID),INV_VIEW_MATRIX[0].xyz);
    POSITION=PROJECTION_MATRIX*VIEW_MATRIX*vec4(drop.xyz,1.);
    opacity28=drop.w;
}
void fragment(){
    ALBEDO=vec3(.774,.91,.981);
    ALPHA=opacity28;
}
