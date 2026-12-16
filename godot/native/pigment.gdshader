shader_type spatial;
render_mode cull_disabled, diffuse_burley, specular_disabled;
uniform float fill = .17;
// Orthographic depth only. Preserve the silhouette and the original ground
// contact point over raised grass, door strips and overlapping floor decals.
uniform float local_lift = 0.;
uniform vec3 complexion=vec3(1.);
uniform vec3 hair_dye=vec3(1.);
uniform bool tailored=false;
uniform float flutter=0.;
void vertex(){
    if(tailored){
        if(abs(UV.x-.25)<.01)COLOR.rgb*=2.*complexion;
        if(abs(UV.x-.5)<.01)COLOR.rgb*=2.5*hair_dye;
        VERTEX.z+=flutter*UV.y*sin(VERTEX.x*18.+VERTEX.z*7.);
    }
    vec4 p=MODELVIEW_MATRIX*vec4(VERTEX,1.);
    if(PROJECTION_MATRIX[3][3]>.5)p.z+=local_lift;
    POSITION=PROJECTION_MATRIX*p;
}
void fragment(){
    vec3 dye=OUTPUT_IS_SRGB ? pow(max(COLOR.rgb,vec3(0.0)),vec3(.454545)) : COLOR.rgb;
    float edge=1.0-abs(dot(normalize(NORMAL),VIEW));
    float cool=1.0-smoothstep(-.35,.42,dot(NORMAL,vec3(-.51,.69,.52)));
    vec3 shade=mix(vec3(1.0),vec3(.82,.89,1.02),cool);
    ALBEDO = dye*shade*.88;
    ROUGHNESS=.93;
    float rim=smoothstep(.45,.88,edge)*max(0.,dot(NORMAL,vec3(.72,.69,0.)));
    EMISSION = dye*shade*(OUTPUT_IS_SRGB ? fill : .36*fill)+rim*vec3(.14,.115,.075);
}
