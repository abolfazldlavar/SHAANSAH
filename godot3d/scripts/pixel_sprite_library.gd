extends RefCounted
## Loads generated 8-direction animation atlases when the CI bake is present.
## Original 3D rigs remain visible as a safe fallback when atlases are absent.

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
	var cell_size := int(matched.get("cell_size", 192))
	var frames := SpriteFrames.new()
	frames.clear_all()
	for clip in animations:
		if typeof(clip) != TYPE_DICTIONARY:
			continue
		var clip_name := str(clip.get("name", ""))
		var action_key := _action_key(clip_name)
		var relative_path := str(clip.get("sprite_sheet", ""))
		if relative_path.is_empty():
			continue
		var texture := ResourceLoader.load("res://generated/pixel_sprites/" + relative_path) as Texture2D
		if texture == null:
			continue
		var frame_count := maxi(1, int(clip.get("frames", 1)))
		var direction_count := clampi(int(clip.get("directions", 8)), 1, 8)
		for direction in range(direction_count):
			var animation_name := "%s_%d" % [action_key, direction]
			if frames.has_animation(animation_name):
				continue
			frames.add_animation(animation_name)
			frames.set_animation_speed(animation_name, float(clip.get("fps", 8)))
			frames.set_animation_loop(animation_name, bool(clip.get("loop", true)))
			for frame_index in range(frame_count):
				var atlas := AtlasTexture.new()
				atlas.atlas = texture
				atlas.region = Rect2(frame_index * cell_size, direction * cell_size, cell_size, cell_size)
				frames.add_frame(animation_name, atlas)

	# Some KayKit character exports only include idle/combat poses. Keep
	# movement requests addressable by reusing the idle cycle as a safe fallback
	# rather than leaving the pixel unit stuck on a missing animation key.
	for direction in range(8):
		var idle_name := "idle_%d" % direction
		var walk_name := "walk_%d" % direction
		if not frames.has_animation(walk_name) and frames.has_animation(idle_name):
			frames.add_animation(walk_name)
			frames.set_animation_speed(walk_name, frames.get_animation_speed(idle_name))
			frames.set_animation_loop(walk_name, true)
			for frame_index in range(frames.get_frame_count(idle_name)):
				frames.add_frame(walk_name, frames.get_frame_texture(idle_name, frame_index),
					frames.get_frame_duration(idle_name, frame_index))

	var names := frames.get_animation_names()
	if names.is_empty():
		return null
	var sprite := AnimatedSprite3D.new()
	sprite.sprite_frames = frames
	sprite.billboard = BaseMaterial3D.BILLBOARD_FIXED_Y
	sprite.pixel_size = 0.01
	sprite.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
	sprite.alpha_cut = SpriteBase3D.ALPHA_CUT_DISCARD
	sprite.alpha_scissor_threshold = 0.45
	sprite.shaded = false
	var preferred_key := _action_key(preferred_action) + "_0"
	sprite.play(preferred_key if frames.has_animation(preferred_key) else names[0])
	return sprite

static func create_static_sprite(asset_stem: String) -> Sprite3D:
	if not FileAccess.file_exists(MANIFEST_PATH):
		return null
	var file := FileAccess.open(MANIFEST_PATH, FileAccess.READ)
	if file == null:
		return null
	var parsed: Variant = JSON.parse_string(file.get_as_text())
	if typeof(parsed) != TYPE_DICTIONARY:
		return null
	var matched: Dictionary = {}
	for entry in parsed.get("assets", []):
		if typeof(entry) != TYPE_DICTIONARY:
			continue
		var source := str(entry.get("source", ""))
		if source.get_file().get_basename().to_lower() == asset_stem.to_lower():
			matched = entry
			break
	if matched.is_empty():
		return null
	var relative_path := str(matched.get("sprite_sheet", ""))
	var texture := ResourceLoader.load("res://generated/pixel_sprites/" + relative_path) as Texture2D
	if texture == null:
		return null
	var cell_size := int(matched.get("cell_size", 192))
	var atlas := AtlasTexture.new()
	atlas.atlas = texture
	atlas.region = Rect2(0, 0, cell_size, cell_size)
	var sprite := Sprite3D.new()
	sprite.texture = atlas
	sprite.billboard = BaseMaterial3D.BILLBOARD_FIXED_Y
	sprite.pixel_size = float(matched.get("world_scale", 3.8)) / float(cell_size)
	sprite.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
	sprite.alpha_cut = SpriteBase3D.ALPHA_CUT_DISCARD
	sprite.alpha_scissor_threshold = 0.45
	sprite.position.y = float(matched.get("world_height", 2.0)) * 0.5
	sprite.shaded = false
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
