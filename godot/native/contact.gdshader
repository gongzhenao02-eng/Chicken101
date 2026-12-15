shader_type spatial;
render_mode unshaded, cull_disabled, depth_draw_never;
uniform float density = .45;
void fragment(){
    vec2 t=UV*2.-1.;
    ALBEDO=vec3(.103,.166,.217);
    ALPHA=density*(1.-smoothstep(.08,1.,dot(t,t)));
}
