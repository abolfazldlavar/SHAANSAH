extends RefCounted
## Loads the generated 8-direction animation atlases when the CI bake is present.
## The source 3D rigs remain the fallback when no generated atlas exists.

const MANIFEST_PATH := "res://generated/pixel_sprites/manifest.json"

static func create_animated_sprite(asset_stem: String, preferred_action: String = "walk") -> AnimatedSprite3D:
	if not FileAccess.file_exists(MANIFEST_PATH):
		return null
	var file := FileAccess.open(MANIFEST_PATH, FileAccess.READ)
	if file == null:
		return null
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	if typeof(parsed) != TYPE_DICTIONARY:
		return null
	var assets: Array = parsed.get("assets", [])
	var matched: Dictionary = {}
	for entry in assets:
		if typeof(entry) != TYPE_DICTIONARY:
			continue
		var source := str(entry.get("source", ""))
		if source.get_file().get_basename().to_lower() == asset_stem.to_lower():
			matched = entry
			break
	if matched.is_empty():
		return null

	var animations: Array = matched.get("animations", [])
	if animations.is_empty():
		return null
	var selected: Dictionary = {}
	for clip in animations:
		if typeof(clip) != TYPE_DICTIONARY:
			continue
		var clip_name := str(clip.get("name", "")).to_lower()
		if clip_name.contains(preferred_action.to_lower()):
			selected = clip
			break
	if selected.is_empty():
		selected = animations[0]
	var relative_path := str(selected.get("sprite_sheet", ""))
	if relative_path.is_empty():
		return null
	var texture := ResourceLoader.load("res://generated/pixel_sprites/" + relative_path) as Texture2D
	if texture == null:
		return null

	var frame_count := maxi(1, int(selected.get("frames", 1)))
	var direction_count := clampi(int(selected.get("directions", 8)), 1, 8)
	var cell_size := int(matched.get("cell_size", 192))
	var frames := SpriteFrames.new()
	frames.clear()
	for direction in range(direction_count):
		var animation_name := "%s_%d" % [_action_key(str(selected.get("name", preferred_action))), direction]
		frames.add_animation(animation_name)
		frames.set_animation_speed(animation_name, float(selected.get("fps", 8)))
		frames.set_animation_loop(animation_name, bool(selected.get("loop", true)))
		for frame_index in range(frame_count):
			var atlas := AtlasTexture.new()
			atlas.atlas = texture
			atlas.region = Rect2(frame_index * cell_size, direction * cell_size, cell_size, cell_size)
			frames.add_frame(animation_name, atlas)

	var sprite := AnimatedSprite3D.new()
	sprite.sprite_frames = frames
	sprite.billboard = BaseMaterial3D.BILLBOARD_FIXED_Y
	sprite.pixel_size = 0.01
	sprite.shaded = true
	var first_animation := frames.get_animation_names()[0]
	sprite.play(first_animation)
	return sprite

static func _action_key(value: String) -> String:
	var name := value.to_lower()
	if name.contains("walk") or name.contains("run"):
		return "walk"
	if name.contains("idle"):
		return "idle"
	if name.contains("attack"):
		return "attack"
	if name.contains("death") or name.contains("die"):
		return "death"
	if name.contains("hit"):
		return "hit"
	return "walk"
