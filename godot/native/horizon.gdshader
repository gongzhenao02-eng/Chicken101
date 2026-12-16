shader_type spatial;
render_mode unshaded, cull_disabled, depth_draw_never;
global uniform vec4 sun28;
global uniform vec4 cloud28;
global uniform vec4 era28;
global uniform vec4 walk28;
global uniform vec4 eye28;
global uniform vec4 cap28;
global uniform vec4 rim28;
uniform sampler2D vapour28 : filter_linear_mipmap,repeat_enable;
uniform vec3 zenith;
uniform vec3 horizon;
uniform vec3 sun_axis;
varying vec3 direction;
void vertex(){direction=VERTEX;}
// DKU_SHARED_HORIZON
void fragment(){
    vec3 color=daylight(direction,zenith,horizon,sun_axis);
    ALBEDO=OUTPUT_IS_SRGB?color:color*color;
}
