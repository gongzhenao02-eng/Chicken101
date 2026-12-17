shader_type spatial;
render_mode unshaded, cull_back;
uniform vec3 season : source_color = vec3(1.0);
global uniform vec4 era28;
global uniform vec4 sun28;
uniform sampler2D branch_field : filter_linear_mipmap,repeat_disable;
global uniform vec4 cloud28;
global uniform vec4 cap28;
global uniform vec4 rim28;
uniform float species;
uniform vec2 breeze;
uniform float bulb;
uniform float evening;
uniform bool botanical;
uniform bool masonry;
global uniform vec4 campus_eye26;
varying vec4 focus35;
uniform sampler2D botanical_grain : filter_linear_mipmap_anisotropic,repeat_enable;
varying vec2 fibres;
varying float radiance;
// DKU_SHARED_GROVE
void vertex(){
    vec3 base28=MODEL_MATRIX[3].xyz;
    if(species>.5)VERTEX=fauna28(VERTEX,base28,species);
    fibres=vec2(VERTEX.x+.437*VERTEX.z,VERTEX.y-.347*VERTEX.z);
    if(COLOR.r>COLOR.g)fibres=vec2(fibres.y*.074,fibres.x*.53);
    else fibres*=.093;
    vec3 pos=(MODEL_MATRIX*vec4(VERTEX,1.)).xyz;
    focus35=vec4(0.);
    if(masonry){
        vec3 rel=pos-campus_eye26.xyz;
        focus35=vec4((VIEW_MATRIX*vec4(rel,0.)).xy,dot(rel.xz,vec2(-VIEW_MATRIX[2][0],VIEW_MATRIX[0][0]))+.35,rel.y);
    }
    if(breeze.y>.5){
        float t=breeze.x*1.42+dot(pos.xz,vec2(.63,.31));
        VERTEX.x+=min(4.,max(0.,VERTEX.y-.12))*breeze.y*(.012*sin(t)+.005*sin(t*2.4+VERTEX.y));
    }
    // The palette is constant across instances. Convert linear light at
    // the vertices so that dense flower beds do not repeat it per pixel.
    if(PROJECTION_MATRIX[3][3]<.5){
        float mist=.47*smoothstep(28.,178.,-(VIEW_MATRIX*vec4(pos,1.)).z);
        COLOR.rgb=mix(COLOR.rgb,vec3(.644,.778,.801),mist);
    }
    float dist=PROJECTION_MATRIX[3][3]<.5?-(VIEW_MATRIX*vec4(pos,1.)).z:0.;
    COLOR.rgb=foliage28(COLOR.rgb,VERTEX,base28,botanical?1.:0.,dist);
    radiance=bulb*evening*smoothstep(.17,.42,COLOR.g)*smoothstep(2.66,2.71,VERTEX.y);
    if(OUTPUT_IS_SRGB) COLOR.rgb = pow(max(COLOR.rgb,vec3(0.)),vec3(.454545));
}
void fragment(){
    if(masonry && campus_eye26.w>0. && focus35.w>=-.774 && focus35.z>-.035){
        vec2 lens=focus35.xy*vec2(1.,.875);
        if(dot(lens,lens)<campus_eye26.w*campus_eye26.w)discard;
    }
    ALBEDO=mix(COLOR.rgb*season,OUTPUT_IS_SRGB?vec3(1.,.854,.603):vec3(1.,.709,.331),radiance);
    if(botanical){
        if(UV.x>.004){
            vec3 blade=texture(branch_field,UV).rgb;
            if(blade.r<.38)discard;
            ALBEDO*=.728+.462*blade.g+.125*blade.b;
        }
        vec3 fleck=texture(botanical_grain,fibres).rgb-.5;
        ALBEDO*=1.+dot(fleck,vec3(.046,.153,.197));
    }
}
