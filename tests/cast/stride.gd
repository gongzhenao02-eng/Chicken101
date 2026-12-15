extends SceneTree
# Ground-space measurement from the live imported skeleton, not just from generated key values.
const Motion=preload("res://motion.gd")
func _initialize():
    run.call_deferred()
func read(file):
    return FileAccess.get_file_as_bytes("res://pack/"+file)
func run():
    var d=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var cast=preload("res://cast.gd").new()
    root.add_child(cast)
    assert(cast.load_cast(d.cast,read))
    var masks={}
    for key in d.scenes:masks[key]=read(key+".stand")
    var s=Motion.new(d,masks)
    var chara=cast.spawn("01-qinghe")
    var rig=chara.rig
    var directions=[[0,1],[1,1],[1,0],[1,-1],[0,-1],[-1,-1],[-1,0],[-1,1]]
    for fps in [30,60,120]:
        for running in [false,true]:
            var values=[]
            var worst=[]
            var maximum=-1.0
            for dir in directions:
                s.x=1589.0
                s.y=464.0
                s.stroll=true
                var angle=atan2(dir[0],dir[1])
                var rot=Basis(Vector3.UP,angle)
                var clip="run" if running else ("diagonal" if dir[0]*dir[1] else "walk")
                var info=d.cast.clips[clip]
                var phase=0.0
                var last={}
                for f in range(1,10*fps+1):
                    var count=floori(f*60.0/fps)-floori((f-1)*60.0/fps)
                    if not count:continue
                    var a=s.world(s.x,s.y)
                    for j in range(count):s.step(dir[0],dir[1],running)
                    var b=s.world(s.x,s.y)
                    var distance=b.distance_to(a)
                    assert(distance>0)
                    phase=fposmod(phase+distance/(info.stride*chara.pivot.scale.y),1)
                    cast.paint(chara,clip,phase)
                    for side in ["L","R"]:
                        var contact=info.contact[side]
                        if phase<contact[0] or phase>=contact[1]:
                            last.erase(side)
                            continue
                        var foot=rig.get_bone_global_pose(rig.find_bone("Ankle"+side))*Vector3(0,-.082,0)
                        var pos=b+rot*(foot*chara.pivot.scale.y)
                        if not last.has(side):last[side]=pos
                        var deviation=Vector2(pos.x-last[side].x,pos.z-last[side].z).length()/.284*100
                        if deviation>maximum:
                            maximum=deviation
                            worst=[dir,f,side]
                        values.append(deviation)
            values.sort()
            var median=values[floori(values.size()*.5)]
            assert(median<=5)
            print("stride ",JSON.stringify({"fps":fps,"run":running,"n":values.size(),"median":median,"p95":values[floori(values.size()*.95)],"max":maximum,"worst":worst}))
    print("PASS 48 Godot skeleton routes")
    cast.free()
    quit()
