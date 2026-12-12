extends SceneTree
var app
var dest
func _initialize():
 dest=OS.get_environment("DKU_EVIDENCE")
 app=load("res://main.tscn").instantiate()
 root.add_child.call_deferred(app)
 run.call_deferred()
func photo(label):
 await RenderingServer.frame_post_draw
 var im=root.get_texture().get_image()
 print("capture ",label," ",im.get_size()," frame ",app.frame_count)
 im.save_png(dest.path_join(label+".png"))
func wait_frames(count):
 var goal=app.frame_count+count
 var timeout=Time.get_ticks_msec()+18000
 while app.frame_count<goal:
  if Time.get_ticks_msec()>timeout:
   print("FAIL ",app.error_message," ",app.frame_count)
   quit(1)
   return
  await process_frame
func key(code,pressed):
 var e=InputEventKey.new()
 e.keycode=code
 e.pressed=pressed
 app._input(e)
func run():
 await wait_frames(3)
 await photo("login")
 for down in [true,false]:
  var e=InputEventMouseButton.new()
  e.position=Vector2(910,505)
  e.button_index=MOUSE_BUTTON_LEFT
  e.pressed=down
  app._input(e)
 await wait_frames(12)
 await photo("notice")
 for i in range(2):
  key(KEY_ESCAPE,true)
  key(KEY_ESCAPE,false)
  await wait_frames(12)
 await photo("south")
 key(KEY_W,true)
 await wait_frames(14)
 key(KEY_W,false)
 await wait_frames(3)
 await photo("walk")
 for pair in [[KEY_R,"resources"],[KEY_TAB,"map"],[KEY_N,"night"]]:
  key(pair[0],true)
  key(pair[0],false)
  await wait_frames(12)
  await photo(pair[1])
  key(KEY_ESCAPE,true)
  key(KEY_ESCAPE,false)
  await wait_frames(10)
 app._notification(Node.NOTIFICATION_WM_CLOSE_REQUEST)
