// Pool nozzles share a phase, but each jet has its own fall time. Expand
// the fine outer droplets into a spray and keep the inner stream narrow.
vec3 fountain33(vec3 p){
    vec2 id=vec2(floor((p.x-369.53)/1.2+.5),step(-.32,p.z));
    vec2 root=vec2(369.53,-.98)+id*vec2(1.2,1.3);
    float theta=id.x*1.42+id.y*2.91;
    float t=era28.x;
    float pulse=exp(-.76*max(0.,touch33.z))*max(0.,touch33.w);
    vec2 radial=p.xz-root;
    float r=length(radial);
    float h=max(0.,p.y-.21);
    float lift=2.68+.7*sin(theta+1.12*t)+.259*sin(3.57*t+theta)+pulse*4.2;
    float mist=smoothstep(.063,.124,r);
    float f=.79+.16*sin(t*5.+theta+h*15.);
    p.xz=root+radial*mix(.62,1.49+f*.53+1.28*pulse,mist);
    p.xz+=h*h*vec2(.525+.194*sin(theta+t),.214*cos(theta+t*.78));
    p.y=.21+h*lift*(1.-.42*mist)+mist*.076*f;
    return p;
}
vec4 spray33(vec3 p){
    float a=sin(p.y*34.-era28.x*16.+p.z*107.);
    float b=sin(168.*p.z+p.y*55.+era28.x*9.+p.x*53.);
    float gleam=smoothstep(.53,.95,a*b);
    vec3 c=mix(mix(vec3(.346,.706,.84),vec3(.194,.49,.812),cap28.w),vec3(.993,.992,1.),.39+.183*a+.191*b+.32*gleam);
    return vec4(c,.41+.13*a+.11*b+.29*gleam);
}
