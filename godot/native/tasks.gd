extends RefCounted
static func held(data,j,code):
    for id in j.saved:
        var r=data.targets[id].get("resource",{})
        if code=="favorite:study" and (r.get("category")=="学习与教务" or "Library" in r.get("places","")):
            return true
        if code=="favorite:club" and "met/"+id in j.progress:
            return true
    return false

static func once(logbook,key):
    if key not in logbook and logbook.size()<495:logbook.append(key)

static func progress(data,j,event):
    if event.begins_with("talk:club:") and data.targets.get(event.substr(5),{}).get("kind")=="CLUB":
        once(j.progress,"met/"+event.substr(5))
    for q in data.tasks:
        for step in q.steps:
            if step[0]==event:once(j.progress,"v17/"+event)
    var clubs={}
    for k in j.progress:
        if k.begins_with("met/") and data.targets.get(k.substr(4),{}).get("kind")=="CLUB":clubs[k]=true
    for q in data.tasks:
        if q.id not in j.progress or "pause/"+q.id in j.progress or q.reward in j.stamps:continue
        var done=true
        for step in q.steps:
            var code=step[0]
            var key=q.id+"/"+code
            if key not in j.progress:
                if "v17/"+code in j.progress or held(data,j,code) or (code=="clubs:3" and clubs.size()>=3):
                    once(j.progress,key)
                if key not in j.progress:
                    done=false
                    break
        if done:j.stamps.append(q.reward)
