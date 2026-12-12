extends SceneTree
var app
func _initialize():
 app=load("res://main.tscn").instantiate()
 root.add_child.call_deferred(app)
 run.call_deferred()
func run():
 var dest=OS.get_environment("DKU_EVIDENCE")
 var base=OS.get_environment("DKU_SIGNALS")
 var i=0
 var labels=["01-south","02-plaza","03-library","04-innovation","05-sports","06-residence","07-water","08-waterfront"]
 if OS.has_environment("DKU_SUPPLEMENT"):
  labels=["extra-1","extra-2","extra-3","extra-4","extra-5","extra-6"]
 for label in labels:
  i+=1
  var limit=Time.get_ticks_msec()+30000
  var goal=app.frame_count+4
  while not FileAccess.file_exists(base+"/ready"+str(i)) or app.frame_count<goal:
   if Time.get_ticks_msec()>limit:
    print("Camera timeout ",label)
    quit(1)
    return
   await process_frame
  RenderingServer.force_draw()
  root.get_texture().get_image().save_png(dest.path_join(label+".png"))
  print("capture ",label," frame ",app.frame_count)
  var f=FileAccess.open(base+"/next"+str(i),FileAccess.WRITE)
  f.close()
  await process_frame
 app._notification(Node.NOTIFICATION_WM_CLOSE_REQUEST)
