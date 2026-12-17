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

// Filter the joints using the un-staggered footprint. A step in the
// staggered UVs is not a real change in the pixel size of the stone.
float bond26(vec2 p,float width,float stagger) {
    vec2 fp=max(fwidth(p),vec2(.00025));
    vec2 cell=p+vec2(stagger*mod(floor(p.y),2.0),0.);
    float tile=hash26(floor(cell));
    vec2 q=fract(cell+.5)-.5;
    vec2 gate=1.-smoothstep(vec2(.082),vec2(.36),fp);
    vec2 joint=(1.0-smoothstep(vec2(width*.46),fp*.72+width,abs(q)))*gate;
    vec2 lit=(1.0-smoothstep(vec2(width*.46),fp*.67+width,abs(q-width*2.1)))*gate;
    float closeUp=1.0-smoothstep(.081,.39,max(fp.x,fp.y));
    return 1.+closeUp*(tile-.5)*.105-.285*max(joint.x,joint.y)+.118*max(lit.x,lit.y);
}

float traceJade(float d,float width,float aa){
    return 1.-smoothstep(max(.0,width-aa*.48),width+aa*.66,abs(d));
}

// Fold the 5.92 metre arrival disc into eight identical sectors. This
// leaves the inscription lines smooth under zoom without a decal texture.
vec3 courtJade(vec2 local,vec3 thread,float span){
    float r=length(local);
    if(r>.994)discard;
    float aa=clamp(span/2.96,.0007,.025);
    vec2 q=abs(local);
    vec2 p=vec2(max(q.x,q.y),min(q.x,q.y));
    vec2 rot=vec2((p.x+p.y)*.70710678,(p.x-p.y)*.70710678);
    vec2 petal=p.y<rot.y?p:rot;
    vec3 celadon=vec3(.235,.428,.414);
    vec3 deep=vec3(.151,.293,.313);
    vec3 ivory=vec3(.828,.804,.709);
    vec3 bronze=vec3(.824,.659,.388);
    vec3 base=mix(ivory,celadon,smoothstep(.322,.322+aa,r));
    base=mix(base,deep,smoothstep(.856,.856+aa,r));
    base=mix(base,ivory,smoothstep(.914,.914+aa,r));
    base=mix(base,deep,smoothstep(.973,.973+aa,r));
    // Curved jade leaves on either side of each brass vein.
    float inside=length((petal-vec2(.568,-.182))*vec2(.885,1.))-.285;
    float outline=traceJade(inside,.004,aa);
    vec3 glaze=mix(vec3(.355,.574,.513),vec3(.595,.723,.616),smoothstep(.33,.804,petal.x));
    base=mix(base,glaze,1.-smoothstep(-aa,aa,inside));
    float spine=traceJade(petal.y,.0028,aa)*smoothstep(.325,.347,r)*(1.-smoothstep(.784,.81,r));
    vec2 offset=vec2(.92387953*(p.x)+.38268343*p.y,abs(.92387953*p.y-.38268343*p.x));
    float diamond=abs(offset.x-.627)+2.54*offset.y;
    base=mix(base,deep,1.-smoothstep(.131,.132+aa,diamond));
    float inlay=max(traceJade(diamond-.133,.0048,aa),max(outline,spine));
    float dots=traceJade(length(offset-vec2(.632,0.))-.029,.006,aa);
    float rings=max(traceJade(r-.302,.005,aa),traceJade(r-.329,.01,aa));
    rings=max(rings,max(traceJade(r-.849,.008,aa),traceJade(r-.915,.005,aa)));
    rings=max(rings,max(traceJade(r-.979,.006,aa),traceJade(r-.799,.0027,aa)));
    float ticks=min(petal.y,offset.y);
    float tick=traceJade(ticks,.006,aa)*traceJade(r-.942,.021,aa);
    float mark=traceJade(abs(petal.y)+.5*abs(r-.888),.014,aa);
    base=mix(base,bronze+thread.g*.181,max(max(rings,dots),max(inlay,mark)));
    base=mix(base,deep,tick);
    float grout=bond26(local*vec2(5.,8.),.003,.5);
    return base*(1.+.248*thread.r+.092*thread.g)*mix(1.,grout,.42);
}

// Athletics field. Work in metres so a touchline remains a line from
// ground level. Radial distance continues smoothly around both bends.
vec3 stadium31(vec3 source,vec2 point,float px,vec3 fibres,vec3 speck){
    vec2 p=point-vec2(317.09,-140.);
    p=vec2(p.x+.017*p.y,p.y-.017*p.x)*.999711;
    vec2 a=abs(p);
    float r=length(vec2(p.x,max(0.,a.y-39.)));
    if(r>46.9)return source;
    float aa=clamp(px,.003,.177);
    float stripe=.5+.5*sin(.615*p.y+.104*fibres.g);
    vec3 grass=mix(vec3(.317,.543,.309),vec3(.426,.635,.339),stripe);
    grass+=vec3(.183,.275,.158)*(fibres.b+.43*speck.b)+.052*fibres.g;
    // Bounds, midfield, centre circle and penalty areas on the inner turf.
    float border=max(a.x-34.,a.y-52.95);
    float paint=traceJade(border,.066,aa);
    if(border<0.){
        vec2 end=vec2(a.x,52.95-a.y);
        float box=max(end.x-20.15,end.y-16.5);
        float smallBox=max(end.x-9.16,end.y-5.5);
        float spot=length(end-vec2(0.,11.));
        float circle=min(abs(length(p)-9.15),abs(spot-9.15)*step(16.5,end.y)+step(end.y,16.5));
        float line=min(min(abs(box),abs(smallBox)),min(a.y,circle));
        paint=max(paint,traceJade(line,.064,aa));
        paint=max(paint,traceJade(min(spot,length(p)),.174,aa));
    }
    grass=mix(grass,vec3(.929,.955,.811),paint*.895);
    // Eight rubber lanes with stagger marks and a chequered start.
    float lane=(r-35.94)/1.22;
    float grain=.137*fibres.r+.116*speck.g+.095*fibres.g;
    vec3 rubber=mix(vec3(.734,.295,.213),vec3(.819,.371,.269),mod(floor(lane),2.));
    rubber+=grain;
    float marking=traceJade((fract(lane+.5)-.5)*1.22,.046,aa);
    if(p.x<0. && a.y<34.){
        float start=traceJade(p.y,.084,aa);
        float offset=mod(floor(lane),8.)*3.83;
        float tick=traceJade(p.y+offset,.048,aa);
        float checkers=mod(floor(p.y*4.)+floor((r-35.94)*4.),2.);
        rubber=mix(rubber,mix(vec3(.084,.322,.314),vec3(1.,.865,.58),checkers),traceJade(p.y-.31,.25,aa));
        marking=max(marking,max(tick,start));
    }
    rubber=mix(rubber,vec3(1.,.934,.794),marking*(1.-smoothstep(.09,.35,px)));
    vec3 result=mix(grass,rubber,smoothstep(35.91-aa,35.98+aa,r));
    result=mix(result,vec3(.73,.742,.669),smoothstep(45.65-aa,45.79+aa,r));
    return mix(result,source,smoothstep(46.1,46.9,r));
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
    bool exterior=era28.z>=0.;
    bool level=side.y>.67 && point.y<1.49;
    float soak=0.;
    float lip=0.;
    if(exterior && (kind==21. || (level && point.y<.148 && (kind<=4. || kind==11.)))){
        float bank=bank28(point.xz,.0).b;
        if(bank>.59 || kind==21.)return water28(point,max(kind==21.?.61:0.,bank),span);
        lip=smoothstep(.163,.59,bank);
    }
    // At map scale the mortar would be sub-pixel. Skip both micro-normal
    // samples and the paving pattern once its band limit is reached.
    if(kind==1.0 && point.y>1.35)kind=7.0;
    if(kind==1.0 || kind==2.0){
        float luminance=dot(dye,vec3(.255,.62,.125));
        float green=dye.g-max(dye.r*.91,dye.b*1.075);
        // Reconstruct distinct turf, asphalt and stone borders at play scale.
        // Preserve authored coverage when several markings share one pixel.
        float verge=mix(.0375,min(.0375,.008+.64*fwidth(green)),fade);
        float paintEdge=mix(.10,min(.10,.018+.69*fwidth(luminance)),fade);
        float lawn=kind==2.0?1.0:smoothstep(.064-verge,.064+verge,green);
        float road=1.0-smoothstep(.59-paintEdge,.59+paintEdge,luminance);
        bool nearField=span<.102;
        vec3 mixin=vec3(0.);
        if(nearField)mixin=(texture(weave26,coord*.182).rgb-.5)*(1.0-smoothstep(.071,.101,span));
        float seed=mixin.r;
        float grit=0.;
        if(nearField && profile.w>.5)grit=(texture(aggregate26,address).r-.5)*(1.0-smoothstep(.071,.101,span));
        // A finer pass gives the broad grains a broken, flamed surface.
        // A quarter turn hides repetition on wide plazas and long roads.
        vec3 fleck=vec3(0.);
        if(span<.046)fleck=(texture(weave26,coord.yx*vec2(.582,-.413)).rgb-.5)*(1.-smoothstep(.017,.046,span));
        vec3 concrete=mix(vec3(.791,.808,.781),dye,.339);
        float courses=1.;
        if(nearField)courses=mix(bond26(coord*vec2(1.18,2.24),.006,.5),1.,smoothstep(.075,.102,span));
        concrete*=courses*(1.0+.292*seed+.106*grit+.172*fleck.r+.077*mixin.g);
        vec3 asphalt=mix(vec3(.329,.395,.413),dye,.286);
        asphalt*=1.0+.421*seed+.207*grit+.176*fleck.r;
        vec3 land=mix(concrete,asphalt,road);
        vec3 field=mix(vec3(.418,.581,.353),dye,.173);
        field+=vec3(.291,.343,.187)*mixin.b+vec3(.118,.094,.039)*seed;
        field+=vec3(.09,.122,.045)*fleck.b;
        field+=vec3(.052,.059,.017)*smoothstep(.128,.301,mixin.b);
        // Soft irregular islands break up the former regular mowing stripes.
        float grove=sin(point.x*.227+sin(point.z*.271))*cos(point.z*.398+point.x*.113);
        field+=vec3(.044,.035,-.009)*grove;
        if(era28.y==2.)field=field*vec3(1.269,.989,.813);
        if(era28.y==3.)field=mix(field,vec3(.731,.711,.592),.42);
        soak=1.-lawn;
        result=mix(land,field,lawn);
        // Preserve the saturated painted courts and athletics track.
        float painted=smoothstep(.085,.195,max(dye.r,dye.b)-min(dye.r,dye.b))*(1.0-lawn);
        result=mix(result,dye*(1.0+.103*seed),painted*.81);
        if(exterior && level && kind==1. && span<.34){
            // Survey paving keyed to the actual street raster. Two reveals
            // and a pale kerb follow bends, including the garden paths.
            vec2 fieldUV=point.xz*vec2(3./2560.,3./1920.)+.5;
            float margin=texture(paving35,fieldUV).r;
            float coverage=(1.-smoothstep(.125,.34,span))*(1.-painted)*(1.-.68*lawn);
            float chamfer=traceJade(margin-.551,.091,span*.5);
            float gutter=traceJade(margin-.398,.029,span*.5);
            float line=traceJade(margin-.708,.021,span*.5);
            result=mix(result,vec3(.814,.807,.746)*(1.+.23*seed),.87*chamfer*coverage);
            result*=1.-(.248*gutter+.148*line)*coverage;
            // Contrasting stone bands at the red projecting bays (IMG_3818).
            vec2 c35=point.xz;
            bool west35=c35.x>83. && c35.x<108. && ((c35.y> -107. && c35.y< -96.) || (c35.y> -187. && c35.y< -174.));
            bool east35=c35.x>182. && c35.x<208. && ((c35.y> -112. && c35.y< -101.) || (c35.y> -197. && c35.y< -185.));
            if(west35 || east35){
                float lane35=mod(c35.x+.31,4.8);
                float stripe=max(traceJade(lane35-.776,.372,span),traceJade(lane35-2.213,.124,span));
                vec3 tile=mix(vec3(.842,.841,.809),vec3(.313,.361,.394),stripe);
                tile*=bond26(c35.yx*vec2(.916,2.5),.008,.5)*(1.+seed*.31+grit*.11);
                result=mix(result,tile,coverage*margin*(1.-lawn));
            }
        }
        if(exterior && level && abs(point.x-317.09)<49. && abs(point.z+140.)<87.){
            result=stadium31(result,point.xz,span,mixin,fleck);
        }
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
            float paving=bond26(coord*vec2(1.24,2.28),.006,.5);
            result=mix(dye,vec3(.781,.784,.731),.23)*paving*(1.0+thread.r*.31+thread.g*.077+detail);
        }else if(kind==4.0 || kind==11.0){
            vec2 slab=coord*(kind==4.0?vec2(.786,1.57):vec2(.41,.851));
            result*=bond26(slab,.003,kind==4.0?.5:0.0);
            result*=1.0+thread.r*.183+thread.g*.103+detail;
            if(exterior && kind==4.0 && side.y<.67){
                float facet33=hash26(floor(slab));
                float bone=1.-smoothstep(.085,.36,length(dye.rg-dye.gb));
                float ash33=texture(weave26,coord*vec2(.038,.161)).r-.5;
                result=mix(result,vec3(.79,.78,.733),.19*bone);
                result*=1.+(.063*(facet33-.5)+.169*ash33)*fade;
                result+=vec3(.035,.033,.022)*seam26(slab-vec2(.005,.008),.004)*fade;
            }
        }else if(kind==5.0){
            float light=.88+.135*smoothstep(-.9,.62,face.x-face.z*.39);
            result=result*(light+.24*thread.g+detail)+vec3(.045,.062,.065);
        }else if(kind==6.0 || kind==12.0){
            vec2 board=coord*vec2(.413,2.45);
            float ring=sin(39.0*board.y+thread.g*3.72+sin(board.x*4.0)+thread.r*.993);
            result=mix(dye,vec3(.772,.52,.296),kind==12.0?.29:.18);
            result*=bond26(board,.004,.5)*(1.0+.057*ring*(1.-smoothstep(.012,.041,span))+.357*thread.g+.07*thread.r+detail);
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
            float reflection=.84+.113*sin(coord.x*.48+point.y*.62+thread.g*.074);
            float lintel=1.-smoothstep(.0,.083,1.-bay.y);
            reflection*=1.-.19*lintel*fade;
            vec3 cobalt=mix(vec3(.124,.319,.392),vec3(.563,.82,.85),.34+.64*skylight);
            cobalt*=reflection;
            float blinds=1.0-smoothstep(.05,.39,abs(bay.x-.511));
            cobalt+=vec3(.078,.077,.066)*(blinds-.39)*fade;
            result=mix(dye*.93,cobalt,.54)+vec3(.06,.064,.05)*(variation-.5);
            float streak=abs(fract((coord.x+.617*point.y)*.064)-.412);
            result+=vec3(.094,.121,.114)*(1.0-smoothstep(.0,.092,streak))*fade;
            float sash=seam26(pane,.005);
            result=mix(result,vec3(.13,.247,.269),.456*sash);
            float reveal=1.-smoothstep(.006,.022+span*.29,abs(bay.y-.275));
            result*=1.-.124*reveal*fade;
            result+=vec3(.035,.057,.056)*seam26(pane-vec2(.011,.003),.001);
            if(exterior){
                vec3 room=window28(result*mix(tint,vec3(.85,.943,1.),.77*rim28.w*(1.-night)),point,side,bay,variation,fade,night);
                return mist28(room,depthJade);
            }
        }else if(kind==10.0){
            result=mix(dye,vec3(.272,.438,.286),.56)*(1.0+.48*thread.b+.127*thread.r);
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
        }else if(kind==13.0 || kind==16.0){
            bool bridge=kind==16.0;
            vec2 stone=coord*(bridge?vec2(1.472,2.94):vec2(1.19,2.38));
            // Vary the inclusion colour and use a slightly worn stone edge.
            float faceTone=hash26(floor(stone+vec2(.5*mod(floor(stone.y),2.),0.)));
            result=mix(dye,vec3(.825,.805,.739),bridge?.29:.524);
            result+=vec3(.058,.023,-.029)*(faceTone-.5)*fade;
            float mortar=bond26(stone,.007,.5);
            float chip=smoothstep(.12,.32,-thread.r);
            float speckle=.0;
            if(span<.046)speckle=(texture(weave26,coord.yx*.422).r-.5)*(1.-smoothstep(.016,.046,span));
            result*=mortar*(1.0+.236*thread.r+.071*thread.g+.171*speckle-.086*chip);
        }else if(kind==17.0){
            result=dye*bond26(vec2(coord.x*.167,coord.y*.93),.004,0.)*(1.+.32*thread.r);
        }else if(kind==18.0){
            result=courtJade(address,thread,span);
        }else if(kind==20.0){
            // Enamelled wayfinding badge. No invented building names or directions.
            vec2 panel=address*vec2(2.07,1.);
            vec2 trim=abs(panel)-vec2(1.922,.86);
            float band=traceJade(max(trim.x,trim.y),.022,max(.009,span*4.));
            float ring=traceJade(length(panel)-.59,.037,span*4.);
            float leaf=traceJade(abs(panel.x-.39*panel.y)+.51*abs(panel.y),.238,span*3.);
            float rule=traceJade(abs(panel.x)-1.22,.398,span*2.)*traceJade(panel.y,.022,span*3.);
            result=mix(dye,vec3(.893,.755,.491),max(band,rule));
            result=mix(result,vec3(.886,.923,.798),max(ring,leaf));
            result*=1.+.127*thread.g;
        }else if(kind==19.0){
            float grain=sin(107.*coord.y+thread.g*5.3+sin(coord.x*5.3+thread.g));
            result=dye*bond26(coord*vec2(.42,5.2),.008,.5)*(1.+.36*thread.g+.072*grain*(1.-smoothstep(.012,.038,span)));
        }else{
            result*=1.0+.112*thread.r+detail;
        }
    }
    vec3 sun=normalize(sun28.xyz);
    float bright=clamp(.5+dot(face,sun)*.49,.0,1.0);
    result*=mix(vec3(.75,.815,.886),vec3(1.052,1.03,.992),bright);
    float litStone=.0;
    if((kind!=12.0 && kind!=14.0) && point.y<1.49 && side.y>.60){
        vec2 atlas=point.xz*vec2(3.5/3072.,3.5/2048.)+.5;
        vec4 baked=texture(sun26,atlas);
        vec3 shadow=baked.rgb;
        litStone=max(.0,baked.a*2.-1.004);
        float canopy=shadow.b;
        if(canopy>.015 && span<.12){
            float gaps=texture(weave26,coord*.086).b;
            canopy*=mix(.96,.54+.76*smoothstep(.243,.702,gaps),fade);
        }
        float opacity=min(1.,max(dot(shadow.rg,vec2(.58,.42)),canopy));
        if(exterior){
            if(era28.z==0. && span<.19)opacity=mix(shade28(point,sun),opacity,.152);

            opacity*=1.-.747*cloud28.x;
        }
        result*=mix(vec3(1.0),vec3(.504,.639,.754),opacity*(1.0-.84*night));
    }
    if(side.y<.6 && kind!=12.0)result*=.774+.226*smoothstep(.0,1.62,point.y);
    // Haze uses perspective depth. Map and detail lenses are orthographic.
    float air=.224*smoothstep(33.,167.,depthJade);
    if(exterior){
        float facing=max(.0,dot(face,sun));
        if(side.y<.67 && kind!=10.){
            result*=mix(vec3(.79,.876,.99),vec3(1.105,1.049,.961),facing);
            result+=vec3(.092,.049,.013)*facing*rim28.w;
        }
        if(era28.y==3. && side.y>.7 && kind!=14. && kind!=12.){
            float sift=texture(vapour28,coord*.077).g;
            float drift=smoothstep(.25,.76,sift+(kind==2.?.179:.0));
            float dust=(kind==2.? .87:(point.y>2.?.74:.52))*drift;
            result=mix(result,vec3(.882,.936,.992),dust);
        }
        if(era28.y==2.&&kind==2.)result*=vec3(1.152,1.,.85);
    }
    vec3 light35=tint;
    if(exterior)light35=mix(tint,vec3(.926,.945,1.),rim28.w*(1.-bright)*.77*(1.-night));
    result=mix(result,vec3(.713,.827,.905),air)*light35;
    float sunset=1.-smoothstep(.0,.12,abs(tint.g-.822));
    result+=vec3(.399,.251,.103)*litStone*(night+.36*sunset);
    if(exterior){
        result*=1.-.152*cloud28.x;
        if(soak==0. && kind>=3. && kind!=10.)soak=.84;
        if(level && soak>.02 && cloud28.z>.01 && eye28.w>.5)
            result=damp28(result,point,span,soak*cloud28.z);
        result=mist28(result,depthJade);
    }
    if(exterior && level && night<.5){
        // A separate contact term remains legible on the dappled paving.
        float silhouette=runner28(point,sun)*(1.-cloud28.x*.89);
        result=mix(result,result*vec3(.374,.488,.647),.8*silhouette);
    }
    if(lip>.001)result=mix(result,water28(point,.55,span),lip);
    // Fine copper cut edge. An outer blue-green half-shadow separates the
    // foreground from the usable path without a translucent sorting pass.
    result=mix(result,vec3(.092,.273,.314),edge*.79);
    result=mix(result,vec3(.986,.826,.499),smoothstep(.855,.979,edge)*.92);
    return result;
}
