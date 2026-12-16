"""One source for both skeletons, the practice lane, and server collision."""
import json
from pathlib import Path
from math import sin, pi

def pose(name,t):
    arc=sin(pi*t)
    if name=='jump':
        return {
            'Spine':[.12+.16*arc,0,-.04*arc],'Head':[-.12-.13*arc,.05*arc,0],
            'ThighL':[-.34-.94*arc,0,.045],'ShinL':[.54+1.04*arc,0,0],
            'ThighR':[.08-.26*arc,0,-.045],'ShinR':[.22+1.21*arc,0,0],
            'AnkleL':[-.24+.16*arc,0,0],'AnkleR':[.14,0,0],
            'ArmR':[-.44-.97*arc,0,-.3-.35*arc],'ArmL':[.28+.63*arc,0,.32+.36*arc],
            'ForearmL':[-.35,0,0],'ForearmR':[-.86,0,0],
            'Bag':[-.24*arc,0,.16*arc],'HairTail':[.34*arc-.17*t,0,.09*arc]}
    if name=='land':
        return {
            'Hips@':[0,-.136*arc,-.04*arc],'Spine':[.34*arc,0,0],'Head':[-.22*arc,0,0],
            'ThighL':[-.61*arc,0,0],'ThighR':[-.56*arc,0,0],
            'ShinL':[1.18*arc,0,0],'ShinR':[1.12*arc,0,0],
            'AnkleL':[-.57*arc,0,0],'AnkleR':[-.56*arc,0,0],
            'ArmL':[-.43*arc,0,.32*arc],'ArmR':[-.34*arc,0,-.36*arc],
            'HairTail':[-.28*arc,0,0]}
    return {
        'Spine':[.62,0,.085*arc],'Chest':[.035,.26,0],'Head':[-.45,-.2,.025],
        'ArmL':[.95,0,.28],'ArmR':[-.73,0,-.32],'ForearmL':[-.4,0,0],
        'ForearmR':[-1.57,0,0],'Bag':[.35,0,.18],'HairTail':[.48,0,.12]}

def compile_travel(d):
    p=json.loads(Path('shared/campus/travel.json').read_text())
    d['travel']=p
    d['travelClips']={}
    for name in ['jump','land','dash']:
        frames=[pose(name,i/24) for i in range(25)]
        d['travelClips'][name]={'frames':24,'keys':{k:[[round(x,5) for x in f[k]] for f in frames] for k in frames[0]}}
    # Low wooden training steps to the side of the main path. Keep the
    # central avenue, door triggers and the social entrance fully clear.
    boxes=d['scenes']['campus']['boxes']
    ox,oz=d['spawn']['east'],-d['spawn']['north']
    for x,z,w,l,h in p['platforms']:
        assert x+w/2 < -1.4 and 0<h<.6
        a,b=ox+x,oz+z
        for tone,parts in {
            # The top of the plinth sits underneath the wood cap. Two
            # coincident top faces shimmered on moving perspective cameras.
            '294943':[[a,(h-.052)/2,b,w-.019,h-.052,l-.012]],
            '866349':[[a+i*(w/2-.062),(h-.052)*.5,b+l*.5-.005,.071,h-.055,.016] for i in (-1,1)],
            'c3935a':[[a,.028,b,w-.031,.038,l-.008]],
            '45655d':[[a,(h-.052)*.5,b+l*.5-.017,w-.12,(h-.052)*.6,.012]],
            '966648':[[a,h-.026,b,w,.052,l]],
            'e3bd7a':[[a,h+.004,b+l*.5-.06,w-.24,.008,.065]],
            'a8cebc':[[a+i*(w/2-.075),h+.004,b,.062,.009,l-.06] for i in [-1,1]],
            'f8e4ab':[[a,h+.003,b+i*.065,.16+.17*(i+1),.006,.029] for i in [-1,0,1]]
        }.items():boxes.setdefault(tone,[]).extend(parts)
