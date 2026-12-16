// Estuary field, stored north to south. One pixel represents 1/3 metre.
// R roofs, G trees, B water coverage with a shallow shelf at the bank.
vec3 bank28(vec2 xz,float lod){
    return textureLod(terrain28,xz*vec2(3./2560.,3./1920.)+.5,lod).rgb;
}
vec3 mist28(vec3 c,float d){
    float humidity=cloud28.w;
    float highFog=humidity*humidity;
    // Keep crisp roof lines at a distance on clear days. Actual fog still rolls in.
    float air32=mix(.54,1.,smoothstep(.39,.85,humidity));
    float veil=1.-exp(-max(0.,d-3.)*(.0003+.0037*humidity+.020*highFog)*air32);
    vec3 haze=mix(rim28.xyz,vec3(.83,.882,.896),.51*humidity*(1.-cap28.w));
    return mix(c,haze,veil);
}
float segment28(vec2 p,vec2 a,vec2 b,float w){
    vec2 v=b-a;
    float q=clamp(dot(p-a,v)/max(.00001,dot(v,v)),.0,1.);
    return 1.-smoothstep(w*.48,w+.047,length(p-a-v*q));
}
// A segmented projection of the silhouette follows the avatar, including
// split feet, turns and the vertical displacement of a jump.
float runner28(vec3 pos,vec3 sun){
    vec2 p=pos.xz-campus_eye26.xz;
    if(dot(p,p)>50.)return 0.;
    vec2 slope=-sun.xz/max(.405,sun.y);
    p-=slope*max(.0,campus_eye26.y-.94-pos.y);
    vec2 stepDir=vec2(sin(walk28.y),cos(walk28.y));
    vec2 shoulder=stepDir.yx*vec2(1.,-1.);
    vec2 stride=stepDir*sin(walk28.x*6.2831853)*walk28.z;
    vec2 leg=.105*shoulder+.24*stride;
    vec2 hand=.293*shoulder-.187*stride;
    float h=segment28(p,slope*1.52,slope*1.64,.157);
    h=max(h,segment28(p,slope*.79,slope*1.32,.211));
    for(int i=0;i<2;i++){
        float sign28=float(i)*2.-1.;
        h=max(h,segment28(p,leg*sign28,slope*.83+.076*sign28*shoulder,.104));
        h=max(h,segment28(p,slope*.92+sign28*hand,slope*1.31+sign28*.187*shoulder,.085));
    }
    return h/(1.+.62*walk28.w);
}
float shade28(vec3 pos,vec3 light){
    // Sample a widening cone along the sun vector. No shadow render pass.
    float occ=0.;
    float green=0.;
    for(int j=0;j<13;j++){
        float k=float(j);
        float t=.52+.542*k+.109*k*k+.020*k*k*k;
        vec2 ht=bank28(pos.xz+light.xz*t,min(3.8,t*.134)).rg*32.;
        float height=pos.y+t*light.y;
        occ=max(occ,smoothstep(.04,.7+t*.125,ht.r-height));
        green=max(green,smoothstep(.06,.61+t*.082,ht.g-height)*smoothstep(.42,2.4,t));
        if(t>7.6 && (height>32. || occ>.99))break;
    }
    if(green>.015){
        float ref=texture(vapour28,pos.xz*.056+vec2(.0017,.0009)*era28.x*min(era28.w,1.)).g;
        green*=mix(.44,.98,smoothstep(.269,.791,ref));
        green*=era28.y==3.?.43:.92;
    }
    return max(occ,green);
}
float ripple28(vec2 p){
    vec2 cell=floor(p);
    vec2 j=fract((cell.xy*13.45+cell.yx*37.431)*vec2(.2367,.4585));
    float age=fract(era28.x*1.237+dot(j,vec2(2.19,1.1)));
    float r=length(fract(p)-(.28+.44*j));
    float front=r-.275*age;
    return (1.-age)*(1.-smoothstep(.009,.036,abs(front))-.56*(1.-smoothstep(.0,.021,abs(front+.045))));
}
// Approximate the skyline behind the camera from mapped heights, with
// a softer reflection for distant objects and a simpler eco fallback.
vec3 mirror28(vec3 pos,vec3 ray,vec3 sun,float wave){
    vec3 ref=mix(rim28.rgb,cap28.rgb,smoothstep(.0,.66,ray.y));
    float grey=cloud28.x;
    ref=mix(ref,vec3(.707,.776,.807)*(1.-cap28.w*.66),grey*.69);
    float shine=clamp(dot(sun,ray),0.,1.);
    if(era28.z==0. && ray.y<.79){
        for(int j=0;j<16;j++){
            float k=float(j);
            float t=1.07+k*.652+k*k*.29;
            vec3 v=pos+ray*t;
            vec2 ht=bank28(v.xz,min(3.4,t*.052)).rg*32.;
            if(max(ht.r,ht.g)>v.y+.07){
                vec3 building=mix(vec3(.323,.482,.522),vec3(.727,.783,.805),smoothstep(.0,16.,v.y));
                float pane=dot(v.xz,vec2(.56,.64));
                float bay=step(.21,fract(v.y*.298))*step(.32,fract(pane));
                bay*=smoothstep(.25,.62,fract(sin(floor(pane)*31.556+floor(v.y*.298)*77.3)*177.3));
                vec3 glass=mix(vec3(.27,.422,.52),vec3(1.,.788,.452),cap28.w*.82+rim28.w*.37);
                building=mix(building,glass,bay*.66);
                vec3 trees=era28.y==2.?vec3(.617,.42,.187):vec3(.104,.332,.281);
                vec3 item=ht.r>v.y?building:trees+wave*.117;
                if(ht.r>v.y)item+=vec3(.814,.453,.057)*cap28.w*bay;
                ref=mix(ref,item*(1.-.48*cap28.w),.83-.0045*t);
                shine*=.65;
                break;
            }
            if(v.y>32.)break;
        }
    }
    float glint=.29*pow(shine,29.)+1.35*pow(shine,426.);
    return ref+mix(vec3(1.,.777,.416),vec3(.729,.877,1.),cap28.w)*glint*(1.-.89*grey);
}
// Keep a pair inside each occupied eddy. The mask fades towards both the
// shoreline and deep water. These marks sit under the existing reflection.
vec3 carp31(vec3 water,vec2 q,float t,float coverage){
    vec2 cell=floor(q*.16);
    float key=fract(dot(fract(cell*vec2(.1031,.1837)),vec2(19.17,7.42)));
    if(key<.38)return water;
    vec2 local=(fract(q*.16)-.5)*6.25;
    float radius=length(local);
    if(radius>2.3 || radius<.36)return water;
    for(int i=0;i<2;i++){
        float index=float(i);
        float theta=6.283*key+t*(.245+.085*key)-index*.61;
        vec2 normal=vec2(cos(theta),sin(theta));
        vec2 tangent=vec2(-normal.y,normal.x);
        float ring=1.68-.51*index+.094*sin(theta*3.);
        vec2 f=vec2(dot(local,tangent),dot(local,normal)-ring);
        if(abs(f.x)>.48 || abs(f.y)>.26)continue;
        f.y+=.063*sin(7.*t+f.x*8.)*(1.-smoothstep(-.4,.03,f.x));
        float body=1.-smoothstep(.77,1.07,length(f*vec2(3.7,10.2)));
        float tail=(1.-smoothstep(.06,.115,abs(f.x+.30)))*(1.-smoothstep(.02,.087,abs(f.y)+.52*(f.x+.30)));
        float patch31=smoothstep(.38,.62,.5+.5*sin(f.x*22.+f.y*13.+key*12.));
        vec3 scales=mix(vec3(.998,.302,.079),vec3(1.,.856,.559),patch31*(.47+.49*index));
        water=mix(water,scales,coverage*max(body,tail*.72));
    }
    return water;
}
// Intersect a reflected ray with the two visible faces of the pavilion.
 // This resolves its scallops more finely than the height atlas, without
 // another camera pass, depth buffer or a full-screen reflection texture.
vec3 arcade32(vec3 ref,vec3 p,vec3 ray){
    vec2 q=p.xz-vec2(-200.09,-15.78);
    if(era28.z!=0. || dot(q,q)>4400. || ray.y>.90)return ref;
    vec2 safe=vec2(ray.x<0.?-1.:1.,ray.z<0.?-1.:1.)*max(vec2(.0001),abs(ray.xz));
    vec2 side=vec2(10.68,6.14);
    vec2 entry=(-sign(safe)*side-q)/safe;
    float t=max(entry.x,entry.y);
    if(t<.001 || t>61.)return ref;
    vec2 hit=q+ray.xz*t;
    if(any(greaterThan(abs(hit),side+vec2(.01))))return ref;
    float up=p.y+ray.y*t;
    float u=hit.x/5.34;
    float cell=abs(fract(u)-.5)*2.;
    float y=entry.x>entry.y?5.76:4.8+1.02*cell*cell;
    if(up>y)return ref;
    float post=smoothstep(.84,.99,cell+.16*pow(clamp(up*.192,0.,1.),2.));
    vec3 panes=mix(vec3(.055,.262,.325),vec3(.19,.47,.59),smoothstep(.64,4.7,up));
    float night=cap28.w;
    panes=mix(panes,vec3(.61,.37,.14),night*.68);
    vec3 trim=mix(vec3(.91,.91,.75),vec3(.52,.59,.62),night);
    float rim=max(smoothstep(y-.53,y-.35,up),1.-smoothstep(.4,.58,up));
    float frame=max(post,rim);
    return mix(ref,mix(panes,trim,frame),.94-.007*t);
}
vec3 water28(vec3 p,float depth,float px){
    float t=era28.x;
    vec2 q=p.xz;
    vec3 sun=normalize(sun28.xyz);
    vec3 eyeRay=normalize(p-eye28.xyz);
    if(eye28.w<.5)eyeRay=vec3(0.,-.94,-.34);
    float fade=1.-smoothstep(.037,.222,px);
    vec3 a=texture(vapour28,q*vec2(.032,.097)+vec2(.011,-.012)*t).rgb-.5;
    vec3 b=texture(vapour28,q.yx*vec2(.057,.018)+vec2(.008,.006)*t).rgb-.5;
    float swell=sin(3.6*q.y+1.41*q.x+5.9*a.r+1.31*t);
    float rain=0.;
    if(cloud28.y>.04 && era28.z==0. && fade>.025)rain=cloud28.y*fade*ripple28(q*1.85);
    vec2 grad=vec2(a.g+.51*b.b,b.g+.6*a.b+.17*swell+rain);
    grad*=.106+.069*cloud28.y;
    vec3 ray=reflect(eyeRay,normalize(vec3(grad.x,1.,grad.y)));
    ray.y=abs(ray.y);
    float shelf=1.-smoothstep(.53,.947,depth);
    float fresnel=.221+.529*pow(1.-abs(eyeRay.y),2.14);
    vec3 base=mix(vec3(.056,.363,.394),vec3(.121,.585,.491),shelf)*(1.-.61*cap28.w);
    base+=vec3(.114,.156,.144)*(a.r+b.r);
    if(era28.z==0. && depthJade<25. && px<.084 && depth>.59 && depth<.99){
        float shoal=smoothstep(.59,.68,depth)*(1.-smoothstep(.85,.99,depth));
        shoal*=1.-smoothstep(15.,25.,depthJade);
        shoal*=(1.-smoothstep(.032,.084,px))*(1.-.71*cloud28.y)*(1.-.76*cap28.w);
        base=carp31(base,q+grad*.45,t,shoal*.83);
    }
    vec3 ref=mirror28(p,ray,sun,a.r+b.r);
    // Small capillary waves break up the reflection at grazing angles.
    if(q.x< -133. && abs(q.y+15.78)<70.){
        vec3 soft=reflect(eyeRay,normalize(vec3(grad.x*.27,1.,grad.y*.27)));
        soft.y=abs(soft.y);
        ref=arcade32(ref,p,soft);
        float shade=1.-smoothstep(8.,16.,length((q+vec2(200.09,15.78))*vec2(.65,1.)));
        base*=1.-.47*shade;
    }
    vec3 c=mix(base,ref,fresnel);
    c+=vec3(.278,.399,.431)*rain;
    c+=vec3(.153,.267,.234)*shelf*smoothstep(.57,.87,.5+a.g+.132*swell);
    c+=vec3(.372,.403,.37)*smoothstep(.866,1.,a.b+b.b+.37+.15*swell)*fade;
    return mist28(c,depthJade);
}
vec3 damp28(vec3 c,vec3 p,float px,float wet){
    vec3 n=texture(vapour28,p.xz*.114).rgb;
    float pool=wet*smoothstep(.42,.629,n.r+.193*(n.g-.5));
    c*=1.-wet*.18;
    if(pool>.005){
        vec3 v=normalize(p-eye28.xyz);
        float ripple=0.;
        if(px<.058 && cloud28.y>.03 && era28.z==0.)ripple=cloud28.y*ripple28(p.xz*2.4);
        vec3 ray=reflect(v,normalize(vec3(.027*(n.g-.5),1.,.063*(n.b-.5)+.046*ripple)));
        vec3 ref=mirror28(p,ray,normalize(sun28.xyz),n.r-.5);
        c=mix(c,ref,pool*(.18+.583*pow(1.-abs(v.y),2.7)));
        c+=vec3(.242,.315,.361)*pool*ripple;
    }
    return c;
}
float trim28(float q,float halfWidth){
    return 1.-smoothstep(halfWidth,halfWidth+.012,abs(q));
}
vec3 window28(vec3 glass,vec3 point,vec3 side,vec2 bay,float seed,float closeUp,float night){
    vec3 look=normalize(point-eye28.xyz);
    vec2 uv=bay+vec2(side.x>side.z?look.z:look.x,look.y)*.118*eye28.w;
    float blinds=smoothstep(.319,.342,abs(bay.x-.5)-.071*seed);
    float wood=trim28(uv.y-.271,.027)+trim28(uv.x-.48,.314)*trim28(uv.y-.181,.086);
    float chair=trim28(uv.x-.235-.49*seed,.087)*trim28(uv.y-.342,.083);
    float lampX=.207+fract(seed*4.356)*.536;
    float lampOn=smoothstep(.28,.52,seed);
    float shade=trim28(uv.x-lampX,.067+(.536-uv.y)*.25)*trim28(uv.y-.507,.049)*lampOn;
    float cord=trim28(uv.x-lampX,.009)*trim28(uv.y-.379,.09)*lampOn;
    float lamp=.047*lampOn/(.063+distance(uv,vec2(lampX,.47))*2.4);
    vec3 wall=mix(vec3(.228,.323,.366),vec3(.998,.762,.471),.27+.6*seed);
    wall*=.835+.285*uv.y;
    wall+=vec3(.443,.312,.146)*lamp;
    wall=mix(wall,vec3(.132,.192,.223),clamp(wood+chair+cord,0.,1.)*.894);
    wall+=vec3(.522,.41,.306)*shade;
    if(seed<.28 || seed>.87){
        float rail=step(.881,fract(uv.y*6.2));
        float books=step(.46,fract(12.87*uv.x))*smoothstep(.08,.41,uv.y);
        wall*=1.-.49*max(rail,books)*trim28(uv.y-.56,.31)*trim28(uv.x-.5,.244);
    }
    wall=mix(wall,vec3(.826,.704,.534)*(.932+.117*sin(85.*bay.x)),blinds);
    float opening=smoothstep(.012,.076,min(bay.x,1.-bay.x))*smoothstep(.021,.064,min(bay.y,1.-bay.y));
    // Some rooms stay lit while a few dim gradually at different times.
    float shift=.094*sin(era28.x*(.024+.018*seed)+41.*seed);
    float lit=smoothstep(.433,.631,seed+shift)*max(night,.49*rim28.w);
    return mix(glass,mix(vec3(1.,.831,.584),wall,.92*closeUp),opening*max(.178*closeUp,lit*.938));
}
