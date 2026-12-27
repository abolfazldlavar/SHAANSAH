extends SceneTree

func _initialize() -> void:
	call_deferred("_capture")

func _capture() -> void:
	var packed := load("res://scenes/main.tscn") as PackedScene
	if packed == null:
		push_error("Could not load main scene")
		quit(2)
		return
	var scene := packed.instantiate()
	root.add_child(scene)
	for i in range(150):
		await process_frame
	await RenderingServer.frame_post_draw
	var image := root.get_texture().get_image()
	if image.is_empty():
		push_error("Rendered viewport image is empty")
		quit(3)
		return
	var workspace := OS.get_environment("GITHUB_WORKSPACE")
	var output_path := workspace.path_join("artifacts/shahanshah-preview.png")
	var error := image.save_png(output_path)
	if error != OK:
		push_error("Could not save preview PNG: %s" % error)
		quit(4)
		return
	print("Preview saved: %s" % output_path)
	quit(0)
