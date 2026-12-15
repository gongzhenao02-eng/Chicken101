extends Control
# A single planar texture receives the original panel's unscaled RGBA back buffer.
const SIZE := 1200 * 760 * 4 + 3
const KEYS := {KEY_UP:38, KEY_DOWN:40, KEY_LEFT:37, KEY_RIGHT:39, KEY_TAB:9,
 KEY_SHIFT:16, KEY_ENTER:10, KEY_KP_ENTER:10, KEY_ESCAPE:27, KEY_BACKSPACE:8,
 KEY_DELETE:127, KEY_PAGEUP:33, KEY_PAGEDOWN:34, KEY_HOME:36, KEY_END:35,
 KEY_F2:113, KEY_F3:114, KEY_F4:115, KEY_F6:117, KEY_F7:118, KEY_F8:119}
var process_info: Dictionary
var reader := Thread.new()
var lock := Mutex.new()
var wake := Semaphore.new()
var queue := PackedStringArray()
var latest := PackedByteArray()
var waiting := false
var finished := false
var editing := false
var frame_count := 0
var poster: ImageTexture
var closing := false
var deadline := 0
var error_message := ""

var book = preload("res://fieldbook.gd").new()

func _ready():
 add_child(book)
 book.selected.connect(func(id):
  enqueue("clear")
  enqueue("journal "+str(id))
 )
 get_tree().auto_accept_quit=false
 var base := OS.get_executable_path().get_base_dir()
 if OS.get_name()=="macOS":
  base = base.path_join("../Resources/campus").simplify_path()
 var jar := base.path_join("game/DKU-Online.jar")
 var java := base.path_join("runtime/bin/java.exe" if OS.get_name()=="Windows" else "runtime/bin/java")
 if OS.has_feature("editor"):
  jar=ProjectSettings.globalize_path("res://../build/flat/game/DKU-Online.jar").simplify_path()
  java=OS.get_environment("JAVA_HOME").path_join("bin/java")
 if not FileAccess.file_exists(java) or not FileAccess.file_exists(jar):
  $Status.text="DKU Online · Missing local Java runtime or game/DKU-Online.jar"
  return
 var profile := OS.get_user_data_dir() if not OS.has_feature("editor") else OS.get_cache_dir().path_join("dku-online-test")
 var classpath := jar
 if OS.get_environment("DKU_CHANNELS")=="1":
  var online := jar.get_base_dir().path_join("channels.jar")
  if OS.has_feature("editor"):
   online=ProjectSettings.globalize_path("res://../build/flat/online/channels.jar").simplify_path()
  if not FileAccess.file_exists(online):
   $Status.text="Missing game/channels.jar"
   return
  classpath=online+(";" if OS.get_name()=="Windows" else ":")+jar
 var args := PackedStringArray(["-Xmx1200m","-Dsun.java2d.uiScale=1","-Dapple.awt.UIElement=true","-Duser.home="+profile,"-cp",classpath,"FrameHost","godot","journal1"])
 if OS.get_environment("DKU_SERVER_ORIGIN")=="":
  OS.set_environment("DKU_SERVER_ORIGIN","http://127.0.0.1:8080")
 process_info=OS.execute_with_pipe(java,args,true)
 if process_info.is_empty():
  $Status.text="Unable to start DKU Online"
  return
 reader.start(_read)
 wake.post()

func _read():
 var stream: FileAccess=process_info.stdio
 while true:
  wake.wait()
  lock.lock()
  var stop := finished
  var line := ";".join(queue)
  queue.clear()
  lock.unlock()
  if stop:
   stream.store_line("quit")
   stream.flush()
   break
  stream.store_line(line)
  stream.flush()
  var bytes := PackedByteArray()
  while bytes.size()<SIZE:
   var block := stream.get_buffer(mini(65536,SIZE-bytes.size()))
   if block.is_empty():
    call_deferred("_fail","Local game stopped. Reopen the application.")
    return
   bytes.append_array(block)
  lock.lock()
  latest=bytes
  waiting=true
  lock.unlock()

func _fail(msg):
 error_message=msg
 $Status.text=msg
 $Status.show()

func _process(_delta):
 if closing:
  if process_info.is_empty() or not OS.is_process_running(process_info.pid) or Time.get_ticks_msec()>deadline:
   get_tree().quit()
  return
 lock.lock()
 if not waiting:
  lock.unlock()
  return
 var bytes := latest
 latest=PackedByteArray()
 waiting=false
 lock.unlock()
 if bytes[-2]!=1:
  _fail("Unsupported journal version")
  return
 book.sync(bytes[-1])
 editing=bytes[0]!=0
 var im=Image.create_from_data(1200,760,false,Image.FORMAT_RGBA8,bytes.slice(1,SIZE-2))
 if poster==null:
  poster=ImageTexture.create_from_image(im)
  $Viewport2D.texture=poster
 else:
  poster.update(im)
 $Status.hide()
 frame_count+=1
 wake.post()

func enqueue(cmd:String):
 lock.lock()
 if cmd.begins_with("move ") and queue.size() and queue[-1].begins_with("move "):
  queue[-1]=cmd
 elif queue.size()<256:
  queue.append(cmd)
 lock.unlock()

func _input(e):
 if e is InputEventKey and e.pressed and e.keycode==KEY_F6 and book.visible:
  enqueue("clear")
  var focus = get_viewport().gui_get_focus_owner()
  if focus:
   focus.release_focus()
  else:
   book.focus_controls()
  get_viewport().set_input_as_handled()
  return
 if e is InputEventKey and get_viewport().gui_get_focus_owner():
  if e.pressed and e.keycode==KEY_ESCAPE:
   get_viewport().gui_release_focus()
   get_viewport().set_input_as_handled()
  return
 if e is InputEventMouse:
  var hovered = get_viewport().gui_get_hovered_control()
  if hovered and book.is_ancestor_of(hovered):
   return
 if e is InputEventKey:
  if e.meta_pressed or e.ctrl_pressed or e.alt_pressed:
   return
  if e.keycode==KEY_F11 and e.pressed and not e.echo:
   get_window().mode=Window.MODE_WINDOWED if get_window().mode==Window.MODE_FULLSCREEN else Window.MODE_FULLSCREEN
   return
  if editing and e.pressed and e.unicode>=32 and e.unicode!=127:
   enqueue("char "+str(e.unicode))
   return
  if e.echo and not editing:
   return
  var code=KEYS.get(e.keycode,e.keycode if e.keycode>=KEY_A and e.keycode<=KEY_Z else 0)
  if code:
   enqueue(("down " if e.pressed else "up ")+str(code))
 elif e is InputEventMouse:
  var loc="%d %d" % [int(e.position.x),int(e.position.y)]
  if e is InputEventMouseMotion:
   enqueue("move "+loc)
  elif e is InputEventMouseButton:
   if e.button_index==MOUSE_BUTTON_LEFT:
    enqueue(("press " if e.pressed else "release ")+loc)
   elif e.pressed and e.button_index in [MOUSE_BUTTON_WHEEL_UP,MOUSE_BUTTON_WHEEL_DOWN]:
    enqueue("wheel "+loc+(" -1" if e.button_index==MOUSE_BUTTON_WHEEL_UP else " 1"))

func _notification(what):
 if what==NOTIFICATION_APPLICATION_FOCUS_OUT:
  enqueue("clear")
 elif what==NOTIFICATION_WM_CLOSE_REQUEST:
  closing=true
  deadline=Time.get_ticks_msec()+10000
  _finish()

func _finish():
 lock.lock()
 finished=true
 lock.unlock()
 wake.post()

func _exit_tree():
 _finish()
 if reader.is_started():
  reader.wait_to_finish()
