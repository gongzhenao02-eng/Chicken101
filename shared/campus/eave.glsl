// Vertex paint separates ceramic columns, metal fins and teak inside the
// existing four arches. Downlights stay under the soffit in every season.
vec3 frame33(vec3 raw,vec3 n,vec3 p){
    vec3 c=pow(max(vec3(.0),raw),vec3(.454545));
    float sun=max(0.,dot(n,normalize(sun28.xyz)));
    float day=.81+.26*sun+.044*n.y;
    float high=smoothstep(3.47,5.79,p.y);
    float low=exp(-.75*abs(p.y-.509));
    float edge=smoothstep(.46,.873,c.g);
    float glass33=abs(sin((p.x+.431*p.z)*3.11));
    float crest=1.-smoothstep(.06,.433,abs(n.y+.86));
    vec3 noon=c*day*mix(vec3(.926,1.032,1.04),vec3(1.09,.842,.643),rim28.w);
    noon+=vec3(.056,.051,.018)*(edge*glass33*.43+high*.34);
    vec3 blue=c*vec3(.339,.488,.641)*(.84+.19*sun+.069*n.y);
    float lamp=edge*(.17+.635*high+.482*low+.14*crest);
    float inset=1.-smoothstep(.049,.268,abs(p.y-4.41));
    vec3 warm=vec3(1.,.701,.335)*lamp;
    vec3 night=blue+warm+.084*inset*vec3(1.,.8,.62);
    vec3 out33=mix(noon,night,cap28.w);
    return out33*(1.-.114*cloud28.x)+vec3(.077,.045,.014)*rim28.w*high;
}
