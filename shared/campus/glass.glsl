// Schlick edge reflection on the original laminated panels. Geometry behind
// these panes remains visible (including the ribs under the four barrel bays).
vec4 pavilion33(vec3 p, vec3 normal33){
    vec3 v=normalize(p-eye28.xyz);
    vec3 n=normalize(normal33);
    vec3 ray=reflect(v,n);
    float k=pow(1.-clamp(abs(dot(v,n)),0.,1.),3.);
    float dusk=rim28.w;
    float night=cap28.w;
    float band=sin(p.y*.73+dot(p.xz,vec2(.295,.34))+.46*sin(p.x*.97+p.z*.56));
    float sky=smoothstep(-.16,.36,-ray.y+.063*band);
    vec3 cool=mix(vec3(.038,.173,.214),vec3(.49,.794,.857),sky);
    vec3 warm=mix(vec3(.153,.218,.285),vec3(1.,.611,.31),sky);
    vec3 film=mix(mix(cool,warm,dusk),vec3(.075,.158,.252)+.096*sky,night);
    float rim=pow(max(dot(ray,normalize(sun28.xyz)),0.),32.);
    film+=vec3(.987,.773,.512)*rim*(1.-cloud28.x);
    float frame=fract((abs(n.x)>.6?p.z:p.x)*.705);
    film+=.042*smoothstep(.78,.98,frame);
    return vec4(film,.263+.35*k+.117*sky+.15*rim);
}
