// A single instanced curtain of world-space rain. Wrap only at the volume
// boundary, so that a rotating camera does not rotate the rain with it.
vec4 shower28(vec2 corner,float id,vec3 side){
    vec3 seed=fract((id+.97)*vec3(.618034,.389724,.147071));
    float gust=1.16+.77*sin(era28.x*.62);
    float t=era28.x*(.75+seed.x*.42);
    vec3 extent=vec3(18.,10.,19.);
    vec3 center=mix(center28.xyz,eye28.xyz,.23);
    center.y=4.;
    vec3 pos=seed*extent+vec3(t*gust,-t*11.4,t*.66);
    pos=mod(pos-center+extent*.5,extent)-extent*.5+center;
    float w=.006+.007*seed.y;
    float len=.148+cloud28.y*.137;
    float alpha=smoothstep(.2,1.8,pos.y)*(1.-smoothstep(6.,10.,distance(pos.xz,center.xz)));
    alpha*=smoothstep(1.,3.,distance(eye28.xyz,pos));
    pos+=corner.x*side*w+corner.y*len*vec3(-.088*gust,1.,-.052);
    return vec4(pos,alpha*(.31+seed.y*.28));
}
