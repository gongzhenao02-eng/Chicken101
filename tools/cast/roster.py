"""Read identity and appearance from the authored character sheets, never from user profiles."""
import csv,json,re
from pathlib import Path

def hashcode(s):
    n=0
    for c in s:n=(31*n+ord(c))&0xffffffff
    return n-(1<<32) if n>=1<<31 else n

def recipe(chunk):
    colors=re.findall('0x([0-9a-fA-F]{6})',chunk)
    hair,outfit,prop=re.findall(r'(?:Hair|Outfit|Prop)\.([A-Z_]+)',chunk)[:3]
    return [*colors,hair,outfit,prop,'true' in chunk]

def roster(d):
    result={}
    def entry(id,kind,style,role=''):
        result[id]=dict(code='C%03d'%len(result),kind=kind,style=style,role=role)
    raw=Path('desktop/src/PlayableAvatar.java').read_text()
    for id in d['avatars']:
        if id!='legacy':entry(id,'player',recipe(raw.split('"'+id+'"')[1].split(')')[0]))
    raw=Path('desktop/src/CharacterDesign.java').read_text()
    entry('legacy','player',recipe(raw.split('AGNES = look(')[1].split(')')[0]))
    old={key:recipe(line) for key,line in re.findall(r'case "([^"]+)" -> look\((.*?)\);',raw,re.S)}
    indoor=[recipe(x) for x in re.findall(r'-> look\((.*?)\);',raw.split('if (id.startsWith')[1],re.S)[:5]]
    clubs={r['id']:r for r in csv.DictReader(open('data/clubs.tsv'),delimiter='\t')}
    tables=Path('desktop/src/ClubRepresentative.java').read_text()
    themes={a.lower():(b,c,e) for a,b,c,e in re.findall(r'(\w+)\(0x(\w+), CharacterDesign.Outfit.(\w+), CharacterDesign.Prop.(\w+)\)',tables)}
    aliases={v:k for k,v in d['aliases'].items()}
    for id,t in d['targets'].items():
        if t['kind']=='CAT':
            j=int(id[-1])
            entry(id,'cat',[['e6a968','4c4654','f8ead6','353043'][j],['fff2dc','b9a795','ceb6a1','fff5e0'][j]],'cat')
        if t['kind']=='CLUB':
            key=id[5:];seed=hashcode(key)
            theme=clubs[key]['theme'].lower()
            color,cut,prop=themes[theme]
            style=[['f0c4a8','d9a47e','a97654','e2b894','bf8c73'][seed%5],['352b2e','514033','6e4838','282831'][int(seed/13)%4],
                   color,'f2daa2','304051',['CROP','BOB','BUN','CURLS','PONYTAIL','SIDE_PART'][int(seed/7)%6],cut,prop,seed&3==0]
            entry(id,'club',style,theme)
        if t['kind']=='NPC':
            key=aliases.get(id,id)[4:]
            style=list(old.get(key,indoor[hashcode(key)%5]))
            role='student'
            title=t['title']
            if 'security' in key:role='duty'
            elif '志愿' in title or '导览' in title:role='guide';style[7]='NOTES'
            elif '馆员' in title:role='librarian';style[7]='BOOK'
            elif '运动' in title or key in ('field_1','sports_1'):role='sport'
            elif re.search('员|服务|助理|接待|导师',title):role='duty'
            elif key=='lake_1':role='skater'
            entry(id,'npc',style,role)
    # Offsets in local XYZ radians. Keep the hands holding props and both
    # ankle contacts intact. All clients consume these same six poses.
    poses=[
        (.978,{'Head':[.01,-.08,.04], 'ArmR':[-.191,.239,.010], 'ForearmR':[-2.175,0,.41],
               'ThighL':[-.04,.014,.043], 'AnkleL':[.04,-.03,-.043]}),
        (1.006,{'Head':[.045,-.13,-.041], 'Spine':[0,.14,.023], 'ThighR':[.032,-.035,-.083], 'AnkleR':[-.032,-.076,.083]}),
        (.954,{'Head':[.052,.072,-.037], 'Spine':[.019,-.071,.054], 'ArmR':[.20,-.12,.012], 'ForearmR':[-.21,0,.056]}),
        (.986,{'Head':[-.008,.14,.062], 'ArmR':[.595,.242,-.4], 'ForearmR':[-1.371,-.07,.43],
               'ThighR':[.076,-.035,-.141], 'AnkleR':[-.076,-.09,.141]}),
        (1.041,{'Head':[.017,.125,-.015], 'Spine':[.05,.059,.035], 'ArmR':[.039,.171,-.232], 'ForearmR':[-2.21,-.059,.298],
                'ThighL':[.053,0,.086], 'AnkleL':[-.053,.085,-.086]}),
        (1.03,{'Head':[-.025,-.085,.018], 'Spine':[0,.102,.026], 'ArmR':[.34,0,-.012], 'ForearmR':[-.39,.04,.21],
               'ThighR':[.049,-.05,-.112], 'AnkleR':[-.049,-.035,.112]}),
        (1.,{'Head':[0,.058,-.03], 'ArmR':[-.085,0,.02]})]
    for i,item in enumerate(result.values()):
        if item['kind']=='cat':continue
        height,pose=poses[i] if i<len(poses) else (1.+((i*11)%13-6)*.006,{'Head':[0,((i*7)%11-5)*.022,((i*3)%7-3)*.013]})
        item.update(heightScale=height,idlePose=pose)
    return result

if __name__=='__main__':
    d=json.load(open('dku-online/native/pack/campus.json'))
    cast=roster(d);print(len(cast),cast['01-qinghe'],cast['npc:south-guard'])
