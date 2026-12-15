shader_type spatial;
render_mode unshaded, blend_mix, depth_draw_never, cull_disabled;

uniform vec4 gold : source_color = vec4(1.0, .83, .51, .82);
uniform vec4 mint : source_color = vec4(.48, .92, .76, .62);
uniform float phase = 0.0;

void fragment(){
    vec2 p=UV*2.0-1.0;
    float d=length(p);
    float a=sin(phase*2.1)*.5+.5;
    float inner=smoothstep(.42,.455,d)*(1.0-smoothstep(.47+.012*a,.505+.012*a,d));
    float outer=smoothstep(.735-.018*a,.765-.018*a,d)*(1.0-smoothstep(.78,.81,d));
    ALBEDO=mix(gold.rgb,mint.rgb,outer/(inner+outer+.001));
    ALPHA=gold.a*inner+mint.a*outer;
}
