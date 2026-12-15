extends RefCounted
static func held(data,j,code):
    for id in j.saved:
        var r=data.targets[id].get("resource",{})
        if code=="favorite:study" and (r.get("category")=="学习与教务" or "Library" in r.get("places","")):
            return true
        if code=="favorite:club" and "met/"+id in j.progress:
            return true
    return false

static func progress(data,j,event):
    for q in data.tasks:
        if q.id not in j.progress or q.reward in j.stamps:continue
        for i in range(q.steps.size()):
            var code=q.steps[i][0]
            var key=q.id+"/"+code
            if key in j.progress:continue
            if code=="clubs:3" and event.begins_with("talk:club:"):
                var met="met/"+event.substr(5)
                if met not in j.progress:j.progress.append(met)
            var n=j.progress.filter(func(a):return a.begins_with("met/")).size()
            if code==event or held(data,j,code) or (code=="clubs:3" and n>=3):
                j.progress.append(key)
                if i+1==q.steps.size():
                    j.stamps.append(q.reward)
                elif held(data,j,q.steps[i+1][0]):
                    j.progress.append(q.id+"/"+q.steps[i+1][0])
            break
