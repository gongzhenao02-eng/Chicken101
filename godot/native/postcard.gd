extends Control
# Draw directly in the game viewport, including for high DPI PNG capture.
var stamp=""
var title=""
const PAPER=Color("fff9e9")
const GOLD=Color("c8914e")
const INK=Color("14484b")
const SEAL=Color("b24e3b")

func text_at(x,y,sz,value,col):
    draw_string(get_theme_default_font(),Vector2(x,y),value,HORIZONTAL_ALIGNMENT_LEFT,-1,sz,col)

func _draw():
    var unit=minf(size.x/1000.,size.y/760.)
    draw_set_transform(Vector2.ZERO,0,Vector2.ONE*unit)
    var w=size.x/unit
    var h=size.y/unit
    for r in [Rect2(0,0,w,15),Rect2(0,h-56,w,56),Rect2(0,0,15,h),Rect2(w-15,0,15,h)]:
        draw_rect(r,PAPER)
    draw_rect(Rect2(7,7,w-14,h-14),GOLD,false,1.3,true)
    draw_line(Vector2(8,h-56),Vector2(w-8,h-56),GOLD,1.25,true)
    draw_rect(Rect2(40,14,168,58),INK)
    draw_colored_polygon(PackedVector2Array([Vector2(40,71),Vector2(124,86),Vector2(208,71)]),INK)
    text_at(57,42,19,"D K U   /   2 9",PAPER)
    text_at(58,64,13,"W A T E R   C O U R T",Color("ffda97"))
    text_at(43,h-25,20,title,INK)
    text_at(w-358,h-25,15,"K U N S H A N      "+stamp,INK)
    var c=Vector2(w-104,h-108)
    draw_circle(c,61,Color("fff6d9dd"),true,-1,true)
    for r in [56,50]:draw_arc(c,r,0,TAU,90,SEAL,2,true)
    for i in range(3):
        var points=PackedVector2Array()
        for j in 78:
            points.append(c+Vector2(-128+j*1.46,15+i*7+4*sin(j*.18)))
        draw_polyline(points,SEAL,1.7,true)
    for i in [-1,0,1]:
        var origin=c+Vector2(0,6)
        var p=PackedVector2Array()
        for j in 26:
            var t=j*TAU/26
            p.append(origin+Vector2(9*sin(t),-19+19*cos(t)).rotated(i*.81))
        draw_colored_polygon(p,SEAL)
    for i in [-1,1]:
        draw_line(c+Vector2(i*6,8),c+Vector2(i*24,5),SEAL,2,true)
    text_at(c.x-28,c.y+31,12,"D K U   2 9",SEAL)
    for i in range(4):
        var center=Vector2(18+(i%2)*(w-36),18+floori(i/2.)*(h-36))
        var star=PackedVector2Array()
        for k in 8:star.append(center+Vector2(11 if k%2==0 else 3,0).rotated(k*PI/4))
        draw_colored_polygon(star,GOLD)
