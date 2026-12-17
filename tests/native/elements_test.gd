extends SceneTree
const Elements=preload("res://elements.gd")
func _initialize():
    var data=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var d=data.pond
    var p={"mode":"auto","season":"calendar","weather":"cycle"}
    var t=Time.get_unix_time_from_datetime_string("2026-02-28T16:00:00")
    var winter=Elements.resolve_air(d,p,"night",12.,t-1,false,false)
    assert(winter.season==3 and winter.night==1.)
    for i in d.sequence.size():
        var air=Elements.resolve_air(d,p,"neutral",i*60.+51.,t,false,false)
        var a=d.weather[d.sequence[i]]
        var b=d.weather[d.sequence[(i+1)%d.sequence.size()]]
        assert(air.season==0)
        for k in 4:assert(is_equal_approx(air.sky[k],(a[k]+b[k])*.5))
    p.weather="downpour"
    assert(Elements.resolve_air(d,p,"neutral",40.,t,true,false).sky==Vector4.ZERO)
    assert(Elements.resolve_air(d,p,"neutral",40.,t,false,false,true).wind==0.)
    assert(Elements.resolve_air(d,p,"neutral",40.,t,false,true).wind==0.)
    assert(Elements.resolve_air(d,p,"neutral",40.,t,false,false).sky.y==1.)
    var climate=preload("res://climate.gd").new()
    for i in 20:assert(climate.budget(.06,"dynamic",false)==1.)
    assert(climate.budget(.3,"dynamic",true)==1.)
    for i in 60:assert(climate.budget(.016,"dynamic",true)==1.)
    for i in 90:climate.budget(.04,"dynamic",true)
    assert(is_equal_approx(climate.budget(.04,"dynamic",true),.70))
    for i in 80:climate.budget(.016,"dynamic",true)
    assert(is_equal_approx(climate.budget(.016,"dynamic",true),.70))
    for i in 240:climate.budget(.016,"dynamic",true)
    assert(climate.budget(.016,"dynamic",true)>.70)
    assert(climate.budget(.25,"high",true)==1.5)
    assert(climate.budget(.01,"low",true)==.68)
    print("READY Godot seasons, weather, indoor and reduced motion")
    quit()
