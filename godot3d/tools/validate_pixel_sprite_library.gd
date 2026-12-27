extends SceneTree

const PixelSpriteLibrary = preload("res://scripts/pixel_sprite_library.gd")

var failed := false
var checks := 0

func _initialize() -> void:
	call_deferred("_run")

func _check(condition: bool, label: String) -> void:
	checks += 1
	if not condition:
		failed = true
		push_error("PIXEL SPRITE VALIDATION FAILED: " + label)
	else:
		print("PIXEL SPRITE OK: " + label)

func _count_type(node: Node, wanted: Variant) -> int:
	var total := 1 if is_instance_of(node, wanted) else 0
	for child in node.get_children():
		total += _count_type(child, wanted)
	return total

func _run() -> void:
	const manifest_path := "res://generated/pixel_sprites/manifest.json"
	_check(FileAccess.file_exists(manifest_path), "generated sprite manifest is present")
	if not FileAccess.file_exists(manifest_path):
		quit(1)
		return
	var file := FileAccess.open(manifest_path, FileAccess.READ)
	_check(file != null, "manifest can be opened")
	if file == null:
		quit(1)
		return
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	_check(typeof(parsed) == TYPE_DICTIONARY, "manifest JSON parses")
	if typeof(parsed) != TYPE_DICTIONARY:
		quit(1)
		return
	var manifest: Dictionary = parsed
	_check(str(manifest.get("format", "")) == "SHAANSAH_PIXEL_SPRITES_V2", "animation-aware manifest format")
	var knight: Dictionary = {}
	for asset in manifest.get("assets", []):
		if typeof(asset) == TYPE_DICTIONARY and str(asset.get("source", "")).get_file().get_basename().to_lower() == "knight":
			knight = asset
			break
	_check(not knight.is_empty(), "rigged Knight sprite entry exists")
	if knight.is_empty():
		quit(1)
		return
	var animation_clips: Array = knight.get("animations", [])
	_check(not animation_clips.is_empty(), "Knight animation clips were baked")
	var has_walk := false
	for clip in animation_clips:
		var clip_name := str(clip.get("name", "")).to_lower()
		if clip_name.contains("walk") or clip_name.contains("run"):
			has_walk = true
		var sheet_path := "res://generated/pixel_sprites/" + str(clip.get("sprite_sheet", ""))
		_check(ResourceLoader.load(sheet_path) is Texture2D, "animation atlas imports: " + clip_name)
	_check(has_walk, "Knight has a walk or run animation atlas")
	var sprite: AnimatedSprite3D = PixelSpriteLibrary.create_animated_sprite("Knight", "walk")
	_check(sprite != null, "runtime loader builds AnimatedSprite3D from baked atlas")
	if sprite != null:
		_check(sprite.sprite_frames != null and sprite.sprite_frames.has_animation("walk_0"), "runtime walk animation is addressable")
		sprite.free()
	var castle_sprite: Sprite3D = PixelSpriteLibrary.create_static_sprite("building_castle_green")
	_check(castle_sprite != null, "runtime loader builds static building sprites")
	if castle_sprite != null:
		_check(castle_sprite.texture != null and castle_sprite.pixel_size > 0.0, "building sprite has texture and calibrated world scale")
		castle_sprite.free()
	var cow_sprite: AnimatedSprite3D = PixelSpriteLibrary.create_animated_sprite("Cow", "walk")
	_check(cow_sprite != null, "runtime loader builds animated livestock sprites")
	if cow_sprite != null:
		_check(cow_sprite.sprite_frames != null and cow_sprite.sprite_frames.get_animation_names().size() > 0, "livestock animation frames are addressable")
		cow_sprite.free()
	var main_scene := load("res://scenes/main.tscn") as PackedScene
	_check(main_scene != null, "pixel-enabled main scene imports")
	if main_scene != null:
		var game: Variant = main_scene.instantiate()
		root.add_child(game)
		await process_frame
		var pixelized_units := 0
		for unit in game.unit_nodes:
			if unit.has_meta("pixel_sprite"):
				pixelized_units += 1
		_check(pixelized_units >= 4, "four player-side rigged units use animated pixel sprites")
		_check(_count_type(game, Sprite3D) > 0, "buildings and nature use static pixel sprites")
		game.queue_free()
		await process_frame
	if failed:
		push_error("Pixel sprite validation failed: %d checks." % checks)
		quit(1)
	else:
		print("Pixel sprite validation passed: %d checks." % checks)
		quit(0)
