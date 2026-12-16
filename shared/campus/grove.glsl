// Linear palette. Only green surfaces assigned to the botanical material
// change pigment. Brass fittings, uniforms and bark stay their original hue.
vec3 foliage28(vec3 pigment,vec3 p,vec3 origin,float leaf,float dist){
    vec3 c=pigment;
    if(leaf>.5 && c.g>max(c.r*.89,c.b*1.12)){
        float v=dot(c,vec3(.2,.73,.07));
        float gold=.5+.5*sin(origin.x*3.84+origin.z*2.37);
        float preserve=1.-smoothstep(.76,.955,fract(origin.x*.281+origin.z*.473));
        if(era28.y==2.){
            vec3 copper=vec3(1.77,.488,.064);
            vec3 amber=vec3(1.812,1.149,.111);
            vec3 maple=mix(copper,amber,smoothstep(.156,.78,gold+.13*sin(p.z*3.)));
            vec3 ember=mix(vec3(1.41,.152,.056),vec3(2.03,.66,.068),gold);
            maple=mix(maple,ember,1.-smoothstep(.11,.48,gold));
            c=mix(c,clamp(maple*(v+.051)*1.29,vec3(0.),vec3(1.)),(.432+.557*smoothstep(.31,2.41,p.y))*preserve);
        }else if(era28.y==1.)c*=vec3(.873,1.096,.957);
        else if(era28.y==3.)c=mix(c*vec3(.618,.749,.916),vec3(.82,.874,.965),.131+.67*smoothstep(.12,.43,v));
        else if(era28.y==0.){
            float spray=smoothstep(.56,.693,fract(origin.x*.161+origin.z*.235));
            vec3 petal=mix(vec3(.644,.234,.314),vec3(1.14,.817,.762),smoothstep(.05,.32,v));
            c=mix(c*vec3(.96,1.12,.97),petal,spray*smoothstep(1.88,3.27,p.y));
        }
        float backlight=smoothstep(-.96,1.64,dot(p.xz,normalize(sun28.xz)));
        c*=.79+.31*backlight;
        c+=vec3(.176,.132,.035)*backlight*rim28.w*smoothstep(1.86,4.58,p.y);
    }
    float humidity=cloud28.w;
    float d=max(0.,dist-3.);
    float fog=1.-exp(-d*(.00031+.0037*humidity+.020*humidity*humidity));
    vec3 sky=mix(rim28.rgb,vec3(.83,.882,.896),.51*humidity*(1.-cap28.w));
    c*=1.-cloud28.x*.26;
    return mix(c,sky*sky,fog);
}
// Offsets in local metres. The wing root stays on the body. Birds bank in
// a circle; butterflies dip over the same bed, ducks stay in their basin.
vec3 fauna28(vec3 p,vec3 origin,float specimen){
    if(era28.w<.01)return p;
    float seed=dot(origin.xz,vec2(.583,.912));
    float t=era28.x;
    float a=t*.297+seed*.053;
    if(specimen==1.){
        float bend=sin(t*19.4+seed);
        p.y+=abs(p.x)*(.62*bend+.14);
        p.x*=1.-.211*abs(bend);
        p+=vec3(.68*sin(3.2*a),.39*sin(5.3*a)+.134*sin(12.*a),.69*cos(4.*a));
    }else if(specimen==2.){
        float beat=sin(t*9.7+seed)*(.42+.39*sin(4.*a));
        p.y+=abs(p.x)*(.3+beat)+p.x*.24;
        float u=sin(a), v=cos(a);
        p.xz=vec2(p.x*v-p.z*u,p.x*u+p.z*v);
        p+=vec3(10.6*v,.91*sin(a*2.3),10.6*u);
    }else if(specimen==3.){
        float u=sin(a), v=cos(a);
        p.xz=vec2(p.x*v-p.z*u,p.x*u+p.z*v);
        p+=vec3(.866*v,.018*sin(3.2*t+seed),.866*u);
    }
    return p;
}
