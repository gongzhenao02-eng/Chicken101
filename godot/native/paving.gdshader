shader_type spatial;
render_mode unshaded, cull_disabled;
uniform sampler2D painted : source_color, filter_linear_mipmap, repeat_enable;
uniform sampler2D aggregate : hint_normal, filter_linear_mipmap, repeat_enable;
uniform sampler2D rough : filter_linear_mipmap, repeat_enable;
uniform float relief;
uniform vec3 tint : source_color = vec3(1.);
void fragment() {
    vec3 base=texture(painted,UV).rgb;
    float grass=smoothstep(.012,.137,base.g-max(base.r*.834,base.b));
    base=mix(base*vec3(.93,.98,1.)+.035,base*vec3(.92,1.066,.95)+vec3(.025,.074,.057),grass);
    // UV2 is only useful while the aggregate is resolvable. Avoid three
    // anisotropic samples and a BRDF across the entire distant ground.
    float detail=1.-smoothstep(.02,.095,length(fwidth(UV2)));
    if(detail>.001){
        float grain=dot(texture(aggregate,UV2).rg-.5,vec2(.28,.22))*relief;
        base*=1.+detail*(grain+.04*(texture(rough,UV2).g-.5));
    }
    ALBEDO=base*tint;
}
