shader_type spatial;
render_mode unshaded, blend_add, depth_draw_never, cull_disabled;
void fragment(){
    vec2 p=UV*2.-1.;
    float halo=max(0.,1.-dot(p,p));
    ALBEDO=vec3(1.,.65,.26);
    ALPHA=.37*halo*halo*halo;
}
