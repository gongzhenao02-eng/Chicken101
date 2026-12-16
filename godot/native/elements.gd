extends RefCounted
# Shared knots and coefficients with elements.ts. The cycle is local game weather.
static func resolve_air(d,p,mode,seconds,stamp,indoor,eco,still=false):
    var local=Time.get_datetime_dict_from_unix_time(int(stamp+28800))
    var season=maxi(0,d.seasons.find(p.get("season","spring")))
    if p.get("season")=="calendar":season=floori(((local.month+9)%12)/3.0)
    var key=p.get("weather","clear")
    var i=floori(seconds/60.)%d.sequence.size()
    var a=d.sequence[i] if key=="cycle" else ("drizzle" if p.get("rain",false) and key=="clear" else key)
    var b=d.sequence[(i+1)%d.sequence.size()] if key=="cycle" else a
    var sky=Vector4.ZERO
    var alpha=smoothstep(42.,60.,fmod(seconds,60.))
    if not indoor:
        for k in 4:sky[k]=lerpf(d.weather.get(a,d.weather.clear)[k],d.weather.get(b,d.weather.clear)[k],alpha)
    var moon=fposmod((stamp-947182440.)/2551442.9,1.)
    var dir=d.sun[mode]
    var sun=Vector3(dir[0],dir[1],dir[2])
    var hour=local.hour+local.minute/60.
    if p.get("mode")=="auto" and not indoor and hour>=5 and hour<19:
        var theta=PI*(hour-5)/14.
        sun=Vector3(cos(theta),.115+.83*sin(theta),.34+.11*sin(theta))
    var tint=d.modes[mode]
    return {"sky":sky,"sun":sun,"season":season,"moon":moon,"night":1. if mode=="night" else 0.,
        "zenith":Color(tint[5]),"rim":Color(tint[6]),"dusk":1. if mode=="gold" else 0.,"clock":seconds,
        "wind":0. if still or eco or indoor else 1.+sky.y*1.3,"outdoors":-1. if indoor else (1. if eco else 0.)}

static func update(a,cam,actor,travel,moving):
    var p=cam.position
    RenderingServer.global_shader_parameter_set("sun28",Vector4(a.sun.x,a.sun.y,a.sun.z,a.moon))
    RenderingServer.global_shader_parameter_set("cloud28",a.sky)
    RenderingServer.global_shader_parameter_set("era28",Vector4(a.clock,a.season,a.outdoors,a.wind))
    RenderingServer.global_shader_parameter_set("walk28",Vector4(actor.phase,actor.yaw,1. if moving else 0.,travel.height-travel.floor_height))
    RenderingServer.global_shader_parameter_set("eye28",Vector4(p.x,p.y,p.z,1. if cam.projection==Camera3D.PROJECTION_PERSPECTIVE else 0.))
    RenderingServer.global_shader_parameter_set("cap28",Vector4(a.zenith.r,a.zenith.g,a.zenith.b,a.night))
    RenderingServer.global_shader_parameter_set("rim28",Vector4(a.rim.r,a.rim.g,a.rim.b,a.dusk))
