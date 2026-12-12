const {chromium}=require('playwright'),fs=require('fs'),{PNG}=require('pngjs'),path=require('path');
const [signals,dir,ref,mode]=process.argv.slice(2);
fs.mkdirSync(dir,{recursive:true});
const names=process.env.DKU_SUPPLEMENT?Array.from({length:6},(_,i)=>"extra-"+(i+1)):['01-south','02-plaza','03-library','04-innovation','05-sports','06-residence','07-water','08-waterfront'];
function compare(name){
 const a=PNG.sync.read(fs.readFileSync(path.join(ref,name+'.png'))),b=PNG.sync.read(fs.readFileSync(path.join(dir,name+'.png')));
 if(a.width!==b.width||a.height!==b.height)throw Error('Dimensions differ');
 let different=0,max=0;
 for(let i=0;i<a.data.length;i+=4){let diff=0;for(let j=0;j<3;j++)diff=Math.max(diff,Math.abs(a.data[i+j]-b.data[i+j]));if(diff)different++;max=Math.max(max,diff)}
 console.log([name,a.width,a.height,different,max].join('\t'));return different
}
(async()=>{
 let browser;
 if(mode!=='compare')browser=await chromium.launch();
 try{
  let p;if(browser){
   p=await browser.newPage({viewport:{width:1200,height:760}});
   await p.goto('http://127.0.0.1:4173/walk.html');await p.waitForFunction(()=>document.querySelector('#state').hidden)
  }
  console.log('scene\twidth\theight\tdifferentPixels\tmaxChannelDelta');
  for(const [i,name] of names.entries()){
   if(p){
    for(let j=0;!fs.existsSync(signals+'/ready'+(i+1));j++){if(j>160)throw Error('No live camera');await p.waitForTimeout(150)}
    for(let j=0;j<5;j++)await p.waitForResponse(r=>r.url().endsWith('/frame'));
    await p.screenshot({path:dir+'/'+name+'.png'});
    fs.writeFileSync(signals+'/next'+(i+1),'')
   }
   compare(name)
  }
 }finally{await browser?.close()}
})()
