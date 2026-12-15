// Shared, camera-independent finish functions. Distances are in campus metres.
// The source maps retain road paint, art and window patterns; each field fades
// at its own pixel footprint. Dry areas use the same daylight palette in both clients.
float seam26(vec2 p,float width) {
    vec2 q=abs(fract(p+.5)-.5);
    vec2 aa=max(fwidth(p),vec2(.00025));
    vec2 joint=1.0-smoothstep(vec2(width),aa*.84+width,q);
    joint*=1.0-smoothstep(vec2(.052),vec2(.28),aa);
    return max(joint.x,joint.y);
}

float hash26(vec2 v) {
    vec3 q=fract(vec3(v.xyx)*vec3(.1031,.1030,.0973));
    q+=dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}

float bond26(vec2 p,float width,float stagger) {
    vec2 cell=p;
    cell.x+=stagger*mod(floor(p.y),2.0);
    float tile=hash26(floor(cell));
    float closeUp=1.0-smoothstep(.06,.37,max(fwidth(p.x),fwidth(p.y)));
    float joint=seam26(cell,width);
    float bevel=seam26(cell-vec2(.008,.013),width*.68);
    return 1.0+closeUp*((tile-.5)*.079-.225*joint+.083*bevel);
}

vec3 finish26(vec3 dye,vec3 point,vec3 face,vec3 sight,vec4 profile,vec4 atmosphere,float radius,vec2 address){
    // The orthographic camera looks towards -Z. Remove only material in
    // front of the local player's actual position, even with a panned lens.
    // Real floors and roofs on the far side never disappear as a whole.
    float edge=0.0;
    if(radius>0.0 && profile.x!=12.0 && point.y>.135 && sight.z>-.035) {
        vec2 lens=sight.xy*vec2(1.0,.875);
        float d2=dot(lens,lens)/(radius*radius);
        if(d2<1.0)discard;
        edge=1.0-smoothstep(1.0,1.15,d2);
    }
    float kind=profile.x;
    vec3 side=abs(face);
    vec2 coord=side.y>.675?point.xz:(side.x>side.z?point.zy:point.xy);
    float span=max(length(dFdx(coord)),length(dFdy(coord)));
    float fade=1.0-smoothstep(.038,.21,span);
    float night=atmosphere.w;
    vec3 tint=atmosphere.rgb;
    vec3 result=dye;
    // At map scale the mortar would be sub-pixel. Skip both micro-normal
    // samples and the paving pattern once its band limit is reached.
    if(kind==1.0 && point.y>1.35)kind=7.0;
    if(kind==1.0 || kind==2.0){
        float luminance=dot(dye,vec3(.255,.62,.125));
        float green=dye.g-max(dye.r*.91,dye.b*1.075);
        float lawn=kind==2.0?1.0:smoothstep(.027,.102,green);
        float road=1.0-smoothstep(.49,.69,luminance);
        bool nearField=span<.102;
        vec3 mixin=vec3(0.);
        if(nearField)mixin=(texture(weave26,coord*.182).rgb-.5)*(1.0-smoothstep(.071,.101,span));
        float seed=mixin.r;
        float grit=0.;
        if(nearField && profile.w>.5)grit=(texture(aggregate26,address).r-.5)*(1.0-smoothstep(.071,.101,span));
        vec3 concrete=mix(vec3(.805,.821,.785),dye,.435);
        float courses=1.;
        if(nearField)courses=mix(bond26(coord*vec2(.811,1.53),.003,.5),1.,smoothstep(.075,.102,span));
        concrete*=courses*(1.0+.19*seed+.055*grit);
        vec3 asphalt=mix(vec3(.32,.39,.43),dye,.39);
        asphalt*=1.0+.36*seed+.148*grit;
        asphalt*=mix(1.,courses,.33);
        vec3 land=mix(concrete,asphalt,road);
        vec3 field=mix(vec3(.411,.685,.429),dye,.231);
        field+=vec3(.264,.327,.146)*mixin.b+vec3(.048,.04,.0)*seed;
        float stripe=cos((point.x+point.z*.24)*1.44);
        field*=1.0+.037*stripe;
        result=mix(land,field,lawn);
        // Preserve the saturated painted courts and athletics track.
        float painted=smoothstep(.085,.195,max(dye.r,dye.b)-min(dye.r,dye.b))*(1.0-lawn);
        result=mix(result,dye*(1.0+.103*seed),painted*.81);
    }else{
        vec2 ripple=coord/4.7;
        if(kind==5.0)ripple=vec2(coord.y*.31,coord.x*.33);
        vec3 thread=vec3(.0);
        if(span<.102)thread=(texture(weave26,ripple).rgb-.5)*(1.-smoothstep(.071,.101,span));
        float detail=0.0;
        if(profile.w>.5 && span<.102){
            vec2 bump=texture(aggregate26,address).rg-.5;
            detail=dot(bump,vec2(.173,.132));
        }
        if(kind==3.0){
            float paving=bond26(coord*vec2(1.0,1.84),.004,.5);
            result=mix(dye,vec3(.781,.784,.731),.23)*paving*(1.0+thread.r*.24+detail);
        }else if(kind==4.0 || kind==11.0){
            vec2 slab=coord*(kind==4.0?vec2(.786,1.57):vec2(.41,.851));
            result*=bond26(slab,.003,kind==4.0?.5:0.0);
            result*=1.0+thread.r*.166+thread.g*.062+detail;
        }else if(kind==5.0){
            float light=.88+.135*smoothstep(-.9,.62,face.x-face.z*.39);
            result=result*(light+.24*thread.g+detail)+vec3(.045,.062,.065);
        }else if(kind==6.0 || kind==12.0){
            vec2 board=coord*vec2(.413,2.45);
            float ring=sin(39.0*board.y+thread.g*3.72+sin(board.x*4.0)+thread.r*.993);
            result=mix(dye,vec3(.772,.52,.296),kind==12.0?.29:.18);
            result*=bond26(board,.004,.5)*(1.0+.035*ring*fade+.273*thread.g+.07*thread.r+detail);
        }else if(kind==7.0){
            vec3 roof=mix(vec3(.622,.695,.71),dye,.06);
            vec2 seam=coord*vec2(.39,.235);
            float ridges=1.0-.089*seam26(coord*vec2(3.12,.235),.008);
            float flash=seam26(seam+vec2(.005,.007),.003);
            result=roof*bond26(seam,.003,0.0)*ridges+vec3(.066*flash);
            if(profile.x==1.0){
                // Sample the orthophoto once per module at a fixed mip.
                // Narrow silicon cells and mounting frames stay straight,
                // even where the original image only has a few pixels.
                vec2 res=vec2(textureSize(painted26,0));
                vec2 module=address*res/vec2(5.,8.);
                vec2 center=(floor(module)+.5)*vec2(5.,8.)/res;
                vec3 guide=textureLod(painted26,center,1.36).rgb;
                float signal=(guide.b-guide.r)/(.13+guide.b);
                vec2 panelUV=fract(module);
                float metal=seam26(module,.014);
                float cell=seam26(module*vec2(5.,8.),.007);
                float gloss=.5+.5*cos(module.x*.423+module.y*.87);
                vec3 silicon=mix(vec3(.154,.254,.34),vec3(.282,.462,.581),gloss);
                silicon*=.87+.13*panelUV.y;
                silicon+=vec3(.13,.168,.175)*cell;
                silicon=mix(silicon,vec3(.717,.807,.813),metal);
                float plate=smoothstep(.22,.252,signal)*smoothstep(.1,.26,guide.b);
                result=mix(result,silicon,plate*(1.-smoothstep(.10,.32,span)));
            }
            result*=1.0+.14*thread.r+.078*thread.g+detail;
        }else if(kind==8.0){
            return mix(dye,vec3(1.0,.867,.56),.56);
        }else if(kind==9.0){
            // Indigo mullions, cool reflected sky, alternating dark blinds
            // and occasional warm rooms. All patterns are fixed to the facade.
            vec2 pane=vec2(coord.x*.65,coord.y*.298);
            vec2 bay=fract(pane);
            float variation=hash26(floor(pane));
            float skylight=smoothstep(-2.0,19.0,point.y);
            float reflection=.85+.14*sin(coord.x*.48+point.y*.62+thread.g*.074);
            vec3 cobalt=mix(vec3(.124,.319,.392),vec3(.563,.82,.85),.34+.64*skylight);
            cobalt*=reflection;
            float blinds=1.0-smoothstep(.05,.39,abs(bay.x-.511));
            cobalt+=vec3(.078,.077,.066)*(blinds-.39)*fade;
            result=mix(dye*.93,cobalt,.54)+vec3(.06,.064,.05)*(variation-.5);
            float streak=abs(fract((coord.x+.617*point.y)*.064)-.412);
            result+=vec3(.094,.121,.114)*(1.0-smoothstep(.0,.092,streak))*fade;
            result*=1.0-.18*seam26(pane,.004);
            result+=vec3(.035,.057,.056)*seam26(pane-vec2(.011,.003),.001);
            if(night>.2 && variation>.621){
                vec3 lamp=mix(vec3(.88,.523,.287),vec3(1.,.882,.604),variation);
                float rooms=smoothstep(.01,.115,min(bay.x,1.-bay.x))*smoothstep(.0,.065,min(bay.y,1.0-bay.y));
                return mix(result*tint,lamp,rooms*.74*night);
            }
        }else if(kind==10.0){
            result*=1.0+.44*thread.b;
        }else if(kind==15.0){
            // Porcelain, slate and a brass four-petal compass at usable doors.
            vec2 q=abs(address);
            float margin=max(q.x,q.y);
            float rad=length(q);
            float grout=bond26(address*3.,.003,.0);
            float aa=clamp(fwidth(rad),.002,.12);
            float course=smoothstep(.802,.803+aa,margin);
            float rim=1.-smoothstep(.009,.009+aa,abs(margin-.91));
            float goldBand=1.-smoothstep(.006,.006+aa,abs(margin-.776));
            vec2 petal=vec2(max(q.x,q.y),min(q.x,q.y));
            float vein=length((petal-vec2(.325,0.))*vec2(.565,1.));
            float lotus=1.-smoothstep(.012,.012+aa,abs(vein-.144));
            vec3 ivory=vec3(.725,.78,.746);
            result=mix(ivory,dye*.87,course)*grout;
            result=mix(result,vec3(.359,.536,.524),.6*lotus);
            result=mix(result,vec3(.997,.843,.533),max(rim,goldBand));
            result*=1.+.216*thread.r;
        }else if(kind==13.0){
            result=mix(dye,vec3(.82,.812,.751),.24);
            result*=bond26(coord*vec2(.655,1.256),.004,.5)*(1.0+.18*thread.r+.032*thread.g);
        }else{
            result*=1.0+.112*thread.r+detail;
        }
    }
    float bright=clamp(.5+dot(face,vec3(.433,.804,.32))*.49,.0,1.0);
    result*=mix(vec3(.75,.815,.886),vec3(1.052,1.03,.992),bright);
    if((kind<12.0 || kind==15.0) && point.y<1.49 && side.y>.60){
        vec2 atlas=point.xz*vec2(3.5/3072.,3.5/2048.)+.5;
        vec3 shadow=texture(sun26,atlas).rgb;
        float opacity=max(dot(shadow.rg,vec2(.49,.51)),shadow.b*.81);
        result*=mix(vec3(1.0),vec3(.678,.779,.846),opacity*(1.0-.84*night));
    }
    if(side.y<.6 && kind!=12.0)result*=.81+.19*smoothstep(.0,1.75,point.y);
    result*=tint;
    // Fine copper cut edge. An outer blue-green half-shadow separates the
    // foreground from the usable path without a translucent sorting pass.
    result=mix(result,vec3(.092,.273,.314),edge*.79);
    result=mix(result,vec3(.986,.826,.499),smoothstep(.855,.979,edge)*.92);
    return result;
}
