// Simulation only. Calendar/lighting use Shanghai time, never server time for events.
// Both clients consume the same knots. A full local weather sequence is eight minutes.
export function resolveAir(d,p,mode,seconds,stamp,indoor,eco,still=false){
  const local=new Date((stamp+28800)*1000);
  const season=p.season==='calendar'?Math.floor((local.getUTCMonth()+10)%12/3):Math.max(0,d.seasons.indexOf(p.season));
  const key=p.weather||'clear';
  const i=Math.floor(seconds/60)%d.sequence.length;
  const a=key==='cycle'?d.sequence[i]:p.rain&&key==='clear'?'drizzle':key;
  const b=key==='cycle'?d.sequence[(i+1)%d.sequence.length]:a;
  const u=Math.min(1,Math.max(0,(seconds%60-42)/18)),mix=u*u*(3-2*u);
  const sky=(d.weather[a]||d.weather.clear).map((v,n)=>indoor?0:v+((d.weather[b]||d.weather.clear)[n]-v)*mix);
  const moon=((stamp-947182440)/2551442.9%1+1)%1;
  const sun=d.sun[mode].slice();
  const hour=local.getUTCHours()+local.getUTCMinutes()/60;
  if(p.mode==='auto'&&!indoor&&hour>=5&&hour<19){
    const theta=Math.PI*(hour-5)/14;
    sun.splice(0,3,Math.cos(theta),.115+.83*Math.sin(theta),.34+.11*Math.sin(theta));
  }
  const night=mode==='night'?1:0;
  const tint=d.modes[mode];
  return {sky,sun,season,moon,night,dusk:mode==="gold"?1:0,zenith:tint[5],rim:tint[6],clock:seconds,
    wind:still||eco||indoor?0:1+sky[1]*1.3,outdoors:indoor?-1:eco?1:0};
}

export function elements(T){
  const fields={},V=T.Vector4;
  for(const k of ['sun28','cloud28','era28','walk28','eye28','cap28','rim28'])fields[k]={value:new V()};
  fields.touch33={value:new V(0,0,100,0)};
  const color=new T.Color();
  function setTone(slot,name,factor){
    color.set(name).convertLinearToSRGB();
    fields[slot].value.set(color.r,color.g,color.b,factor);
  }
  function update(atmo,cam,cast,travel,moving){
    fields.sun28.value.set(...atmo.sun,atmo.moon);
    fields.cloud28.value.fromArray(atmo.sky);
    fields.era28.value.set(atmo.clock,atmo.season,atmo.outdoors,atmo.wind);
    fields.walk28.value.set(cast.stride.phase||0,cast.stride.yaw,moving?1:0,travel.height-travel.floor);
    const {x,y,z}=cam.position;
    fields.eye28.value.set(x,y,z,cam.isPerspectiveCamera?1:0);
    setTone('cap28',atmo.zenith,atmo.night);
    setTone('rim28',atmo.rim,atmo.dusk);
  }
  return {fields,update};
}
