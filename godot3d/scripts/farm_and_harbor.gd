extends Node3D

const PixelSpriteLibrary = preload("res://scripts/pixel_sprite_library.gd")
## Procedural low-poly farm life and harbor props for the first 3D slice.
## These meshes are original project geometry; no external asset license is required.

var animated_roots: Array[Node3D] = []
var animated_limbs: Array[Node3D] = []
var boat: Node3D
var world_generator: Node3D
var clock := 0.0
var wander_targets: Array[Vector3] = []
var wander_speeds: Array[float] = []
var managed_livestock: Dictionary = {}
var animal_animation_players: Array[AnimationPlayer] = []
var animal_animation_names: Array[String] = []
const FARM_ANIMAL_ASSETS := {"گاو":"res://assets/farm_animals/Cow.fbx", "گوسفند":"res://assets/farm_animals/Sheep.fbx", "خوک":"res://assets/farm_animals/Pig.fbx", "اسب":"res://assets/farm_animals/Horse.fbx"}
var active_ship_count := 0
var ship_destination := Vector3.ZERO
var ship_route_active := false
var ship_route_region := ""
var island_destinations: Dictionary = {}
var island_nodes: Dictionary = {}

func set_world_generator(generator: Node3D) -> void:
	world_generator = generator

func _ready() -> void:
	_spawn_farm()
	_spawn_ambient_birds()
	# Main scene owns huntable wildlife and its predator/prey AI.
	# This node only owns livestock, ambient birds and harbor visuals.
	_build_dock_and_boat()
	_build_island_destinations()

func _process(delta: float) -> void:
	clock += delta
	for i in range(animated_roots.size()):
		var actor := animated_roots[i]
		var base_y := float(actor.get_meta("base_y", actor.position.y))
		actor.position.y = base_y + sin(clock * 2.0 + float(i) * 1.7) * 0.045
		if actor.get_meta("wild_bird", false):
			var bird_cycle := fposmod(clock + float(i) * 2.7, 11.0)
			if bird_cycle < delta * 2.0:
				_set_animal_animation(i, "fly")
			elif bird_cycle > 0.8 and bird_cycle < 0.8 + delta * 2.0:
				_set_animal_animation(i, "idle")
		if bool(actor.get_meta("wild_dead", false)):
			continue
		var target := wander_targets[i]
		var role := String(actor.get_meta("wild_role", ""))
		var prey := _nearest_wild_target(actor, "prey") if role == "predator" else null
		var threat := _nearest_wild_target(actor, "predator") if role == "prey" else null
		if prey != null:
			var hunt_offset: Vector3 = prey.position - actor.position
			if hunt_offset.length() < 1.65:
				_set_animal_animation(i, "attack")
				var hp := float(prey.get_meta("wild_health", 100.0)) - delta * 24.0
				prey.set_meta("wild_health", hp)
				if hp <= 0.0:
					prey.set_meta("wild_dead", true)
					var prey_index := animated_roots.find(prey)
					if prey_index >= 0: _set_animal_animation(prey_index, "death")
				continue
			target = prey.position
		elif threat != null:
			var escape: Vector3 = actor.position - threat.position
			escape.y = 0.0
			target = actor.position + escape.normalized() * 9.0
			_set_animal_animation(i, "run")
		elif actor.get_meta("wild_bird", false):
			target = actor.position
		var offset := target - actor.position
		offset.y = 0.0
		if offset.length() < 0.45:
			var angle := clock * 0.31 + float(i) * 2.399963
			var radius := 2.0 + float((int(clock) + i * 3) % 5)
			var center: Vector3 = actor.get_meta("wander_center", actor.position)
			var center_y := float(actor.get_meta("base_y", actor.position.y))
			wander_targets[i] = Vector3(center.x + cos(angle) * radius, center_y, center.z + sin(angle) * radius)
		elif offset.length() > 0.001:
			var direction := offset.normalized()
			actor.position += direction * wander_speeds[i] * delta
			actor.rotation.y = atan2(direction.x, direction.z)
			_set_animal_animation(i, "run" if role == "predator" or (role == "prey" and threat != null) else "walk")
		else:
			actor.rotation.y = float(actor.get_meta("base_rot", 0.0)) + sin(clock * 0.7 + float(i)) * 0.035
			_set_animal_animation(i, "idle")
	for i in range(animated_limbs.size()):
		animated_limbs[i].rotation.x = sin(clock * 2.8 + float(i) * 1.15) * 0.28
	if boat != null:
		boat.position.y = -0.75 + sin(clock * 1.4) * 0.10
		if active_ship_count > 0 and ship_route_active:
			var route_offset := ship_destination - boat.position
			route_offset.y = 0.0
			var remaining_distance := route_offset.length()
			var travel_step := 7.5 * maxf(delta, 0.0)
			if remaining_distance <= maxf(1.25, travel_step):
				boat.position.x = ship_destination.x
				boat.position.z = ship_destination.z
				ship_route_active = false
			else:
				var heading := route_offset / remaining_distance
				boat.position += heading * travel_step
				boat.rotation.y = atan2(heading.x, heading.z)
		else:
			boat.rotation.y = sin(clock * 0.35) * 0.06
		boat.rotation.z = sin(clock * 1.1) * 0.025

func _material(color: Color) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = color
	m.roughness = 0.88
	return m

func _mesh(parent: Node3D, shape: PrimitiveMesh, pos: Vector3, scale_value: Vector3, color: Color) -> MeshInstance3D:
	var node := MeshInstance3D.new()
	node.mesh = shape
	node.position = pos
	node.scale = scale_value
	node.material_override = _material(color)
	parent.add_child(node)
	return node

func _cube(parent: Node3D, pos: Vector3, size: Vector3, color: Color) -> MeshInstance3D:
	var shape := BoxMesh.new()
	shape.size = size
	return _mesh(parent, shape, pos, Vector3.ONE, color)

func _sphere(parent: Node3D, pos: Vector3, size: Vector3, color: Color) -> MeshInstance3D:
	var shape := SphereMesh.new()
	shape.radial_segments = 16
	shape.rings = 10
	return _mesh(parent, shape, pos, size, color)

func spawn_animal(kind: String, pos: Vector3) -> Node3D:
	var coat := Color(0.88,0.84,0.72)
	var accent := Color(0.20,0.18,0.16)
	var size_value := 0.82
	match kind:
		"گاو":
			coat = Color(0.88,0.84,0.72)
			accent = Color(0.20,0.18,0.16)
			size_value = 1.0
		"گوسفند":
			coat = Color(0.91,0.88,0.76)
			accent = Color(0.35,0.29,0.24)
		"خوک":
			coat = Color(0.86,0.49,0.48)
			accent = Color(0.53,0.25,0.25)
		"مرغ":
			coat = Color(0.91,0.84,0.62)
			accent = Color(0.72,0.24,0.12)
			size_value = 0.48
		"اسب":
			coat = Color(0.48,0.27,0.16)
			accent = Color(0.16,0.11,0.09)
			size_value = 0.92
		"کلاغ":
			coat = Color(0.075,0.085,0.11)
			accent = Color(0.025,0.03,0.04)
			size_value = 0.72
		"مرغ":
			coat = Color(0.82,0.76,0.61)
			accent = Color(0.82,0.31,0.12)
			size_value = 0.52
		_:
			return null
	_spawn_animal(kind,pos,coat,accent,size_value)
	var actor: Node3D = animated_roots.back()
	if not managed_livestock.has(kind):
		managed_livestock[kind] = []
	var roster: Array = managed_livestock[kind]
	roster.append(actor)
	managed_livestock[kind] = roster
	return actor

func _spawn_farm() -> void:
	# The settlement roster is the source of truth for visible livestock.
	pass

func _spawn_ambient_birds() -> void:
	var perches := [Vector3(-8, 0.0, -10), Vector3(12, 0.0, -14), Vector3(-16, 0.0, 9)]
	for i in range(perches.size()):
		_spawn_animal("کلاغ", perches[i], Color.WHITE, Color.BLACK, 0.72)
		if not animated_roots.is_empty():
			animated_roots.back().set_meta("wild_bird", true)
			animated_roots.back().position.y += 1.8
			animated_roots.back().set_meta("base_y", animated_roots.back().position.y)

func _spawn_ambient_wildlife() -> void:
	var wildlife := [
		{"kind":"روباه","file":"fox","role":"predator","pos":Vector3(-24,0.0,-18),"scale":0.72},
		{"kind":"گرگ صحرایی","file":"dingo","role":"predator","pos":Vector3(26,0.0,-24),"scale":0.82},
		{"kind":"شیر","file":"lion","role":"predator","pos":Vector3(-30,0.0,28),"scale":0.92},
		{"kind":"ببر","file":"tiger","role":"predator","pos":Vector3(34,0.0,26),"scale":0.9},
		{"kind":"گراز وحشی","file":"wild_boar","role":"predator","pos":Vector3(4,0.0,-34),"scale":0.86},
		{"kind":"خرگوش صحرایی","file":"hare","role":"prey","pos":Vector3(-20,0.0,25),"scale":0.66},
		{"kind":"گوزن","file":"deer","role":"prey","pos":Vector3(20,0.0,34),"scale":0.82},
		{"kind":"مارموت","file":"marmot","role":"prey","pos":Vector3(0,0.0,30),"scale":0.7}
	]
	for data in wildlife:
		var packed := load("res://assets/wildlife/%s.glb" % data.file) as PackedScene
		if packed == null:
			push_warning("Wildlife model not imported: " + String(data.file))
			continue
		var actor := Node3D.new()
		actor.name = "Wild_" + String(data.file)
		actor.position = data.pos
		actor.scale = Vector3.ONE * float(data.scale)
		actor.set_meta("base_y", data.pos.y)
		actor.set_meta("base_rot", 0.0)
		actor.set_meta("wander_center", data.pos)
		actor.set_meta("wild_role", data.role)
		actor.set_meta("wild_species", data.kind)
		actor.set_meta("wild_health", 100.0)
		add_child(actor)
		var model := packed.instantiate() as Node3D
		if model == null:
			actor.queue_free()
			continue
		actor.add_child(model)
		animated_roots.append(actor)
		wander_targets.append(data.pos + Vector3(3.0,0,2.0))
		wander_speeds.append(1.0 if data.role == "predator" else 0.82)
		var player := _find_animation_player(model)
		animal_animation_players.append(player)
		animal_animation_names.append("")
		if player != null: _set_animal_animation(animated_roots.size() - 1, "idle")

func _nearest_wild_target(actor: Node3D, wanted_role: String) -> Node3D:
	var nearest: Node3D = null
	var best_distance := 18.0 if wanted_role == "prey" else 12.0
	for candidate in animated_roots:
		if candidate == actor or not is_instance_valid(candidate): continue
		if bool(candidate.get_meta("wild_dead", false)): continue
		if String(candidate.get_meta("wild_role", "")) != wanted_role: continue
		var distance := actor.global_position.distance_to(candidate.global_position)
		if distance < best_distance:
			best_distance = distance
			nearest = candidate
	return nearest

func sync_livestock(counts: Dictionary) -> void:
	var kinds := ["گاو","گوسفند","خوک","مرغ","اسب"]
	for kind in kinds:
		if not managed_livestock.has(kind):
			managed_livestock[kind] = []
		var roster: Array = managed_livestock[kind]
		var wanted := maxi(0,int(counts.get(kind,0)))
		while roster.size() < wanted:
			var index := roster.size()
			var angle := float(index) * 2.399963 + float(kinds.find(kind))
			var radius := 3.0 + float(index % 3)
			var pos := Vector3(14.0 + cos(angle) * radius,0.08,16.0 + sin(angle) * radius)
			if world_generator != null:
				pos.y = float(world_generator.call("get_height_at", pos.x, pos.z)) + 0.08
			spawn_animal(kind,pos)
			roster = managed_livestock[kind]
		while roster.size() > wanted:
			var actor: Node3D = roster.pop_back()
			var root_index := animated_roots.find(actor)
			if root_index >= 0:
				animated_roots.remove_at(root_index)
				wander_targets.remove_at(root_index)
				wander_speeds.remove_at(root_index)
				if root_index < animal_animation_players.size(): animal_animation_players.remove_at(root_index)
				if root_index < animal_animation_names.size(): animal_animation_names.remove_at(root_index)
			for limb in animated_limbs.duplicate():
				if actor.is_ancestor_of(limb):
					animated_limbs.erase(limb)
			actor.queue_free()
		managed_livestock[kind] = roster

func _spawn_animal(kind: String, pos: Vector3, coat: Color, accent: Color, size_value: float) -> void:
	if FARM_ANIMAL_ASSETS.has(kind):
		var packed := load(String(FARM_ANIMAL_ASSETS[kind])) as PackedScene
		if packed != null:
			var rig_root := Node3D.new()
			rig_root.name = "Livestock_" + kind
			rig_root.position = pos
			rig_root.scale = Vector3.ONE * size_value * 0.52
			rig_root.set_meta("base_y", pos.y)
			rig_root.set_meta("base_rot", 0.0)
			rig_root.set_meta("wander_center", pos)
			add_child(rig_root)
			var model := packed.instantiate() as Node3D
			if model != null:
				rig_root.add_child(model)
				var asset_stem := String(FARM_ANIMAL_ASSETS[kind]).get_file().get_basename()
				var pixel_animal: AnimatedSprite3D = PixelSpriteLibrary.create_animated_sprite(asset_stem, "walk")
				if pixel_animal != null:
					rig_root.add_child(pixel_animal)
					pixel_animal.position = Vector3(0.0, 0.65, 0.0)
					rig_root.set_meta("pixel_sprite", pixel_animal)
					_set_model_meshes_visible(model, false)
				animated_roots.append(rig_root)
				wander_targets.append(pos + Vector3(cos(float(animated_roots.size()) * 2.4) * 2.5, 0, sin(float(animated_roots.size()) * 2.4) * 2.5))
				wander_speeds.append(0.55 if kind == "اسب" else 0.38)
				var player := _find_animation_player(model)
				animal_animation_players.append(player)
				animal_animation_names.append("")
				if player != null:
					_set_animal_animation(animal_animation_players.size() - 1, "idle")
				return
	var root := Node3D.new()
	root.position = pos
	root.set_meta("base_y", pos.y)
	root.set_meta("base_rot", 0.0)
	root.set_meta("wander_center", pos)
	add_child(root)
	animated_roots.append(root)
	wander_targets.append(pos + Vector3(cos(float(animated_roots.size()) * 2.4) * 2.5, 0, sin(float(animated_roots.size()) * 2.4) * 2.5))
	wander_speeds.append(0.18 + float(animated_roots.size() % 3) * 0.05)
	animal_animation_players.append(null)
	animal_animation_names.append("")

	var body_scale := Vector3(0.72, 0.48, 0.43) * size_value
	if kind == "گوسفند":
		body_scale = Vector3(0.72, 0.60, 0.48) * size_value
	if kind == "مرغ" or kind == "کلاغ":
		body_scale = Vector3(0.43, 0.42, 0.36) * size_value
	_sphere(root, Vector3(0, 0.82 * size_value, 0), body_scale, coat)

	if kind == "گوسفند":
		for x in [-0.38, 0.0, 0.38]:
			for z in [-0.25, 0.20]:
				_sphere(root, Vector3(x * size_value, 1.05 * size_value, z * size_value), Vector3.ONE * 0.30 * size_value, coat)

	var head_pos := Vector3(0.53, 1.02, -0.04) * size_value
	if kind == "اسب":
		head_pos = Vector3(0.57, 1.35, -0.02) * size_value
	if kind == "مرغ" or kind == "کلاغ":
		head_pos = Vector3(0.28, 1.0, -0.02) * size_value
	var head_size := Vector3(0.30, 0.30, 0.29)
	if kind == "اسب":
		head_size = Vector3(0.27, 0.34, 0.25)
	elif kind == "خوک":
		head_size = Vector3(0.34, 0.30, 0.31)
	elif kind == "مرغ" or kind == "کلاغ":
		head_size = Vector3(0.23, 0.24, 0.22)
	_sphere(root, head_pos, head_size * size_value, coat)
	# Face details: muzzle, paired eyes and ears give each animal a readable silhouette.
	var muzzle_color := accent
	if kind == "گاو":
		muzzle_color = Color(0.72, 0.48, 0.43)
	elif kind == "خوک":
		muzzle_color = Color(0.94, 0.57, 0.58)
	_sphere(root, head_pos + Vector3(0.18, -0.12, 0) * size_value, Vector3(0.18, 0.13, 0.22) * size_value, muzzle_color)
	if kind == "کلاغ" or kind == "مرغ":
		_sphere(root, head_pos + Vector3(0.22, -0.10, 0) * size_value, Vector3(0.22, 0.075, 0.075) * size_value, accent)
		for side in [-1.0, 1.0]:
			var wing := _cube(root, Vector3(-0.02, 0.86 * size_value, side * 0.30 * size_value), Vector3(0.48, 0.075, 0.25) * size_value, coat)
			wing.rotation.x = side * 0.12
			animated_limbs.append(wing)
		_sphere(root, Vector3(-0.48 * size_value, 0.80 * size_value, 0), Vector3(0.25, 0.10, 0.12) * size_value, coat)
	for side in [-1.0, 1.0]:
		_sphere(root, head_pos + Vector3(0.08, 0.07, side * 0.135) * size_value, Vector3(0.045, 0.05, 0.035) * size_value, Color(0.08, 0.07, 0.06))
		var ear_color := accent if kind != "گوسفند" else coat
		_sphere(root, head_pos + Vector3(-0.02, 0.20, side * 0.19) * size_value, Vector3(0.10, 0.17, 0.07) * size_value, ear_color)
	if kind == "اسب":
		_cube(root, head_pos + Vector3(-0.17, 0.18, 0) * size_value, Vector3(0.32, 0.16, 0.34) * size_value, accent)
	if kind == "خوک":
		_sphere(root, head_pos + Vector3(0.30, -0.10, 0) * size_value, Vector3(0.055, 0.07, 0.13) * size_value, Color(0.56, 0.25, 0.25))
	if kind == "گاو":
		for side in [-1.0, 1.0]:
			_sphere(root, head_pos + Vector3(-0.02, 0.28, side * 0.12) * size_value, Vector3(0.06, 0.16, 0.06) * size_value, Color(0.90, 0.83, 0.63))

	if kind == "گاو":
		_sphere(root, Vector3(-0.15, 0.94, 0.40) * size_value, Vector3(0.28, 0.25, 0.05) * size_value, accent)
		_sphere(root, Vector3(-0.42, 0.95, -0.38) * size_value, Vector3(0.24, 0.22, 0.05) * size_value, accent)
		_sphere(root, head_pos + Vector3(0.02, 0.22, 0), Vector3(0.07, 0.18, 0.07) * size_value, Color(0.92, 0.88, 0.70))
	if kind == "اسب":
		_cube(root, Vector3(0.34, 1.55, -0.02) * size_value, Vector3(0.16, 0.48, 0.30) * size_value, accent)
		_sphere(root, Vector3(-0.67, 0.90, 0) * size_value, Vector3(0.13, 0.38, 0.13) * size_value, accent)
	if kind == "مرغ":
		_sphere(root, head_pos + Vector3(0, 0.20, 0), Vector3(0.09, 0.13, 0.09) * size_value, Color(0.78, 0.16, 0.10))

	var leg_color := accent
	if kind == "گوسفند":
		leg_color = Color(0.30, 0.25, 0.22)
	for x in [-0.38, 0.38]:
		for z in [-0.25, 0.25]:
			var pivot := Node3D.new()
			pivot.position = Vector3(x, 0.52, z) * size_value
			root.add_child(pivot)
			var leg := CylinderMesh.new()
			leg.top_radius = 0.065 * size_value
			leg.bottom_radius = 0.055 * size_value
			leg.height = 0.52 * size_value
			_mesh(pivot, leg, Vector3(0, -0.26 * size_value, 0), Vector3.ONE, leg_color)
			animated_limbs.append(pivot)
	if kind == "گاو":
		_sphere(root, Vector3(-0.75, 0.74, 0) * size_value, Vector3(0.08, 0.28, 0.08) * size_value, accent)


func _find_animation_player(root: Node) -> AnimationPlayer:
	if root is AnimationPlayer:
		return root as AnimationPlayer
	for child in root.get_children():
		var found := _find_animation_player(child)
		if found != null:
			return found
	return null

func _set_model_meshes_visible(node: Node, is_visible: bool) -> void:
	for child in node.get_children():
		if child is MeshInstance3D:
			(child as MeshInstance3D).visible = is_visible
		_set_model_meshes_visible(child, is_visible)

func _set_animal_animation(index: int, state: String) -> void:
	if index < 0 or index >= animal_animation_players.size():
		return
	if index < animated_roots.size():
		var actor := animated_roots[index]
		if is_instance_valid(actor) and actor.has_meta("pixel_sprite"):
			var pixel_sprite = actor.get_meta("pixel_sprite")
			if is_instance_valid(pixel_sprite) and pixel_sprite is AnimatedSprite3D and pixel_sprite.sprite_frames != null:
				var pixel_action := state.to_lower()
				if pixel_action in ["run", "gallop", "trot", "walk"]:
					pixel_action = "walk"
				elif pixel_action in ["death", "dead", "die"]:
					pixel_action = "death"
				elif pixel_action not in ["idle", "attack", "hit"]:
					pixel_action = "idle"
				var pixel_animation := "%s_0" % pixel_action
				if pixel_sprite.sprite_frames.has_animation(pixel_animation) and pixel_sprite.animation != pixel_animation:
					pixel_sprite.play(pixel_animation)
	var player := animal_animation_players[index]
	if player == null or not is_instance_valid(player):
		return
	var candidates := {
		"idle": ["idle", "stand", "breath"],
		"walk": ["walk", "locomotion"],
		"peck": ["peck", "eat"],
		"fly": ["fly", "flap", "takeoff"],
		"call": ["call", "sing"],
		"run": ["run", "gallop", "trot"],
		"jump": ["jump", "hop"],
		"death": ["death", "dead", "die"],
		"attack": ["attack", "bite", "charge"],
		"eat": ["eat", "graze", "feed"],
		"lie": ["lie", "sleep", "rest"]
	}
	var selected := ""
	for animation_name in player.get_animation_list():
		var normalized := String(animation_name).to_lower()
		for token in candidates.get(state.to_lower(), [state.to_lower()]):
			if normalized.contains(token):
				selected = String(animation_name)
				break
		if not selected.is_empty():
			break
	if selected.is_empty():
		return
	if animal_animation_names[index] == selected and player.is_playing():
		return
	animal_animation_names[index] = selected
	player.play(selected)

func play_livestock_action(kind: String, action: String) -> void:
	if not managed_livestock.has(kind):
		return
	for actor in managed_livestock[kind]:
		var index := animated_roots.find(actor)
		if index >= 0:
			_set_animal_animation(index, action)

func _build_dock_and_boat() -> void:
	var dock := Node3D.new()
	dock.position = Vector3(91.0, -0.65, 15.0)
	add_child(dock)
	for i in range(6):
		_cube(dock, Vector3(0, 0, float(i) * 0.85 - 2.1), Vector3(3.2, 0.22, 0.78), Color(0.38, 0.24, 0.13))
	for x in [-1.35, 1.35]:
		for z in [-2.2, 2.2]:
			var post := CylinderMesh.new()
			post.top_radius = 0.10
			post.bottom_radius = 0.13
			post.height = 1.15
			_mesh(dock, post, Vector3(x, 0.28, z), Vector3.ONE, Color(0.30, 0.19, 0.11))

	boat = Node3D.new()
	boat.position = Vector3(98.0, -0.85, 15.0)
	boat.visible = false
	add_child(boat)
	_cube(boat, Vector3.ZERO, Vector3(5.2, 0.48, 1.65), Color(0.34, 0.19, 0.10))
	_cube(boat, Vector3(0.0, 0.28, 0.0), Vector3(4.3, 0.16, 1.25), Color(0.57, 0.36, 0.19))
	_cube(boat, Vector3(-1.65, 0.62, 0), Vector3(0.9, 0.55, 1.0), Color(0.42, 0.27, 0.15))
	var mast := CylinderMesh.new()
	mast.top_radius = 0.08
	mast.bottom_radius = 0.12
	mast.height = 4.0
	_mesh(boat, mast, Vector3(0, 2.25, 0), Vector3.ONE, Color(0.27, 0.18, 0.11))
	_cube(boat, Vector3(0.78, 2.35, 0), Vector3(1.65, 2.25, 0.10), Color(0.91, 0.83, 0.64))
	_cube(boat, Vector3(0.78, 2.35, 0.09), Vector3(1.65, 2.25, 0.08), Color(0.76, 0.20, 0.13))
	_cube(boat, Vector3(0.0, 0.85, 0.0), Vector3(1.4, 0.45, 0.85), Color(0.46, 0.29, 0.16))


func _build_island_destinations() -> void:
	island_destinations = {
		"جزیره زمرد": Vector3(96.0, -0.55, -66.0),
		"دشت‌های دوردست": Vector3(-108.0, -0.55, -52.0),
		"سواحل جنوبی": Vector3(54.0, -0.55, 112.0)
	}
	for region in island_destinations:
		var island := Node3D.new()
		island.name = "Island_" + str(region)
		island.position = island_destinations[region]
		island.visible = false
		add_child(island)
		var rock := CylinderMesh.new()
		rock.top_radius = 10.0
		rock.bottom_radius = 13.0
		rock.height = 3.2
		_mesh(island, rock, Vector3(0, -0.55, 0), Vector3.ONE, Color(0.42, 0.37, 0.28))
		var grass := CylinderMesh.new()
		grass.top_radius = 9.8
		grass.bottom_radius = 9.8
		grass.height = 0.75
		_mesh(island, grass, Vector3(0, 1.35, 0), Vector3.ONE, Color(0.24, 0.43, 0.20))
		for tree_index in range(5):
			var angle := TAU * float(tree_index) / 5.0
			var trunk := CylinderMesh.new()
			trunk.top_radius = 0.22
			trunk.bottom_radius = 0.32
			trunk.height = 2.2
			_mesh(island, trunk, Vector3(cos(angle) * 4.2, 2.65, sin(angle) * 4.2), Vector3.ONE, Color(0.30, 0.19, 0.11))
			var crown := SphereMesh.new()
			_mesh(island, crown, Vector3(cos(angle) * 4.2, 4.05, sin(angle) * 4.2), Vector3(1.7, 2.0, 1.7), Color(0.16, 0.36, 0.18))
		island_nodes[region] = island

func set_ship_destination(region: String) -> bool:
	if active_ship_count <= 0 or not island_destinations.has(region) or boat == null:
		return false
	ship_route_region = region
	ship_destination = island_destinations[region]
	ship_route_active = true
	var island: Node3D = island_nodes.get(region)
	if island != null:
		island.visible = true
	return true

func is_ship_travelling() -> bool:
	return ship_route_active

func sync_fleet(ship_count: int) -> void:
	active_ship_count = maxi(0, ship_count)
	if boat != null:
		boat.visible = active_ship_count > 0
	if active_ship_count == 0:
		ship_route_active = false
