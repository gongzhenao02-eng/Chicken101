extends RefCounted
# Keep the signed distance so backtracking cannot earn progress.
var active=false
var at=0
var travelled=0
var started=-1
var result=0

func time_label(ms):
    return "%d:%02d.%02d"%[floori(ms/60000.),floori(ms/1000.)%60,floori(ms/10.)%100]

func best_time(j):
    for value in j.progress:
        if value.begins_with("lap31:") and value.length()<=18 and value.substr(6).is_valid_int():
            return maxi(0,int(value.substr(6)))
    return 0

func near(s):
    if s.scene!="campus" or not s.data.has("startLine"):return false
    var gate=s.data.startLine
    var x=(s.x-gate.x)/s.data.meterScale
    var y=(s.y-gate.y)/s.data.meterScale
    return absf(x+.017*y)<=5.35 and absf(y-.017*x)<=4

func sample(s):
    var points=s.data.startLine.path
    var best=(5.6*s.data.meterScale)**2
    var delta=null
    for step in range(-7,8):
        var point=points[posmod(at+step,points.size())]
        var dist=(s.x-point[0])**2+(s.y-point[1])**2
        if dist<best:
            best=dist
            delta=step
    return delta

func arm(s):
    if not near(s):return false
    at=0
    var delta=sample(s)
    if delta==null:return false
    at=posmod(delta,s.data.startLine.path.size())
    active=true
    travelled=0
    started=-1
    result=0
    s.stroll=true
    return true

func tick(s,j,ms,online=false):
    if not active:return ""
    var path=s.data.startLine.path
    var d=null if online or s.scene!="campus" or not s.stroll else sample(s)
    if d==null or absi(d)>4:
        active=false
        return "trackFailed"
    if not d:return ""
    if started<0:started=ms
    at=posmod(at+d,path.size())
    travelled+=d
    if absi(travelled)<path.size():return ""
    active=false
    result=maxi(1,int(ms-started))
    var best=best_time(j)
    if not best or result<best:
        var i=j.progress.find("lap31:"+str(best))
        if i>=0:j.progress[i]="lap31:"+str(result)
        elif j.progress.size()<500:j.progress.append("lap31:"+str(result))
    return "trackFinish"

func status(s,ready,now):
    if not active:return ""
    if started<0:return ready
    return "Z   ·   %d%%   ·   "%floori(100.*absi(travelled)/s.data.startLine.path.size())+time_label(floori((now-started)/100.)*100)
