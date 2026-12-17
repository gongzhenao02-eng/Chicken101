shader_type spatial;
render_mode unshaded, cull_disabled;
global uniform vec4 touch33;
global uniform vec4 sun28;
global uniform vec4 cloud28;
global uniform vec4 era28;
global uniform vec4 walk28;
global uniform vec4 eye28;
global uniform vec4 cap28;
global uniform vec4 rim28;
uniform sampler2D vapour28 : filter_linear_mipmap,repeat_enable;
uniform sampler2D paving35 : filter_linear_mipmap,repeat_disable;
uniform sampler2D terrain28 : filter_linear_mipmap,repeat_disable;
global uniform vec4 campus_eye26;
global uniform vec4 campus_light26;
uniform sampler2D weave26 : filter_linear_mipmap_anisotropic,repeat_enable;
uniform sampler2D sun26 : filter_linear_mipmap,repeat_disable;
uniform sampler2D painted26 : source_color,filter_linear_mipmap_anisotropic,repeat_enable,hint_default_white;
uniform sampler2D aggregate26 : hint_normal,filter_linear_mipmap_anisotropic,repeat_enable;
uniform vec4 profile26;
uniform vec3 pigment26;
varying vec2 inlay26;
varying vec3 coord26;
varying vec3 face26;
varying vec3 sight26;
varying float depthJade;

void vertex(){
    inlay26=(profile26.x==20.?VERTEX.xy:VERTEX.xz)*2.;
    coord26=(MODEL_MATRIX*vec4(VERTEX,1.0)).xyz;
    vec3 world_normal=MODEL_NORMAL_MATRIX*NORMAL;
    face26=dot(world_normal,world_normal)>1e-15?normalize(world_normal):vec3(0.,1.,0.);
    depthJade=PROJECTION_MATRIX[3][3]<.5?-(VIEW_MATRIX*vec4(coord26,1.)).z:0.;
    vec3 rel=coord26-campus_eye26.xyz;
    sight26=vec3((VIEW_MATRIX*vec4(rel,0.0)).xy,dot(rel.xz,vec2(-VIEW_MATRIX[2][0],VIEW_MATRIX[0][0]))+.35);

}

// DKU_SHARED_SURFACE

void fragment(){
    vec3 dye=pigment26;
    vec2 texcoords=profile26.z>.5?UV2:UV;
    if(profile26.y>.5){
        vec3 paint=texture(painted26,texcoords).rgb;
        dye*=OUTPUT_IS_SRGB?paint:sqrt(max(paint,vec3(.0)));
    }
    vec2 detailUV=profile26.x==1.0 && profile26.w>.5?UV2:texcoords;
    if(profile26.x==15. || profile26.x==18. || profile26.x==20.)detailUV=inlay26;
    vec3 color=finish26(dye,coord26,normalize(face26),coord26.y<campus_eye26.y-.774?vec3(0.,0.,-1.):sight26,profile26,campus_light26,campus_eye26.w,detailUV);
    ALBEDO=OUTPUT_IS_SRGB?color:color*color;
}
