# Run with a fresh XDG_CACHE_HOME, a display for FrameHost, and --path godot.
extends SceneTree
var campus
var fail_at := 0
func _initialize():
    campus = load("res://main.tscn").instantiate()
    root.add_child(campus)
    fail_at = Time.get_ticks_msec()+85000
    test.call_deferred()

func until(test_state: Callable):
    while not test_state.call():
        if Time.get_ticks_msec()>fail_at or campus.error_message!="":
            push_error("Journal traversal failed at frame "+str(campus.frame_count)+": "+campus.error_message)
            quit(1)
            return
        await process_frame

func frames(count: int):
    var target = campus.frame_count+count
    await until(func():return campus.frame_count>=target)

func test():
    await frames(3)
    # Drive the actual fixed-resolution legacy login page as a visitor.
    campus.enqueue("press 906 567")
    campus.enqueue("release 906 567")
    await frames(3)
    for i in range(2):
        if campus.book.visible:
            break
        campus.enqueue("down 27")
        campus.enqueue("up 27")
        await frames(5)
    await until(func():return campus.book.visible)
    print("Visitor entered campus / native CanvasLayer visible")
    for idx in [1,0,2,3,4,5,6]:
        campus.book.buttons[idx].pressed.emit()
        await until(func():return not campus.book.visible)
        campus.enqueue("down 27")
        campus.enqueue("up 27")
        await until(func():return campus.book.visible)
        print("Open and restore: "+campus.book.buttons[idx].name)
    print("PASS: Godot native controls and real FrameHost")
    campus._notification(Node.NOTIFICATION_WM_CLOSE_REQUEST)
