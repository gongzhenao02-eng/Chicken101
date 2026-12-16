from pathlib import Path
import json
def publish(d):
    out={k:d[k] for k in ('motion','bounds','spawn','contentRevision','meterScale','travel')}
    out['gaits']={k:v*d['meterScale'] for k,v in d['cast']['gaits'].items()}
    out['targets']={k:True for k,v in d['targets'].items() if v['kind'] in ['PLACE','POINT','DOOR']}
    out['scenes']={k:{f:v[f] for f in ('w','h','doors')} for k,v in d['scenes'].items()}
    out['doors']=[{k:v[k] for k in ('id','dx','dy','width','trigger','inside','outside','scene')} for v in d['doors'] if v['active']]
    assert all(i in {v['id'] for v in out['doors']} for s in out['scenes'].values() for i in s['doors'])
    Path('server/src/main/resources/geometry/pond.json').write_text(json.dumps(out,separators=(',',':'))+'\n')
if __name__=='__main__':publish(json.load(open('dku-online/native/pack/campus.json')))

def soundbank(pack):
    """Generate original, seamless mono textures using a seeded noise filter."""
    import random,math,struct,wave
    rng=random.Random(21)
    for i,name in enumerate(['path','grass','water','sports','indoor','key','stone','wood','turf','hall']):
        rate=22050
        buf=bytearray()
        slow=0
        length=4 if i<5 else .22
        for k in range(int(rate*length)):
            t=k/rate
            slow+=([.05,.15,.24,.04,.02,.11,.63,.35,.24,.3][i])*(rng.uniform(-1,1)-slow)
            sine=lambda hz:math.sin(2*math.pi*hz*t)
            if i<5:
                v=slow*(.62+.27*sine(.5))
                if name=='water':v+=.042*sine(320+11*sine(.25))*max(0,sine(1))**6
                if name=='sports':v+=.27*sine(92)*math.exp(-18*(t%1))
                v*=min(1,t*12,(length-t)*12)
            else:
                v=(slow*.6+.23*sine([880,126,234,66,168][i-5]))*math.exp(-22*t)*min(1,t*400)
            buf+=struct.pack('<h',round(21500*v))
        with wave.open(str(pack/('pond-'+name+'.wav')),'wb') as out:
            out.setparams((1,2,rate,0,'NONE',''))
            out.writeframes(buf)
