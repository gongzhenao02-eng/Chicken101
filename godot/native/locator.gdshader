shader_type spatial;
render_mode unshaded, cull_disabled, depth_test_disabled, depth_draw_never, shadows_disabled;
void fragment(){
    vec2 p=vec2(abs(UV.x-.5),.5-UV.y);
    vec2 v=vec2(.281,.174);
    vec2 w=p+vec2(.0,.125);
    float d=length(w-v*clamp(dot(w,v)/dot(v,v),.0,1.));
    vec3 color=mix(vec3(1.,.847,.438),vec3(.029,.159,.196),smoothstep(.047,.083,d));
    ALBEDO=OUTPUT_IS_SRGB?color:color*color;
    ALPHA=1.-smoothstep(.108,.145,d);
}
