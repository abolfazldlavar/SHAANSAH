extends SceneTree

var failed := false
var checked := 0

func _initialize() -> void:
	call_deferred("_run")

func _check(condition: bool, label: String) -> void:
	checked += 1
	if not condition:
		failed = true
		push_error("ASSET VALIDATION FAILED: " + label)
	else:
		print("ASSET OK: " + label)

func _find_node_of_type(root: Node, wanted: Variant) -> Node:
	if is_instance_of(root, wanted):
		return root
	for child in root.get_children():
		var found := _find_node_of_type(child, wanted)
		if found != null:
			return found
	return null

func _run() -> void:
	var required_models := [
		"res://assets/farm_animals/Cow.fbx",
		"res://assets/farm_animals/Horse.fbx",
		"res://assets/farm_animals/Pig.fbx",
		"res://assets/farm_animals/Sheep.fbx",
		"res://assets/birds/chicken.glb",
		"res://assets/birds/hooded_crow.glb",
		"res://assets/wildlife/fox.glb",
		"res://assets/wildlife/dingo.glb",
		"res://assets/wildlife/lion.glb",
		"res://assets/wildlife/wild_boar.glb",
		"res://assets/wildlife/hare.glb",
		"res://assets/wildlife/deer.glb",
		"res://assets/wildlife/tiger.glb",
		"res://assets/wildlife/marmot.glb",
		"res://assets/adventurers/addons/kaykit_character_pack_adventures/Characters/gltf/Knight.glb",
		"res://assets/adventurers/addons/kaykit_character_pack_adventures/Characters/gltf/Barbarian.glb",
		"res://assets/adventurers/addons/kaykit_character_pack_adventures/Characters/gltf/Rogue.glb",
		"res://assets/adventurers/addons/kaykit_character_pack_adventures/Characters/gltf/Rogue_Hooded.glb",
		"res://assets/adventurers/addons/kaykit_character_pack_adventures/Characters/gltf/Mage.glb"
	]
	for path in required_models:
		var packed := load(path) as PackedScene
		_check(packed != null, "imported scene: " + path)
		if packed == null:
			continue
		var instance := packed.instantiate()
		_check(instance != null, "instance: " + path)
		if instance != null:
			var skeleton := _find_node_of_type(instance, Skeleton3D)
			var player := _find_node_of_type(instance, AnimationPlayer)
			_check(skeleton != null, "skeletal rig: " + path)
			_check(player != null, "animation player: " + path)
			if player != null:
				_check(player.get_animation_list().size() > 0, "animation clips: " + path)
				if path.contains("/wildlife/"):
					var names := PackedStringArray(player.get_animation_list())
					var all_names := " ".join(names).to_lower()
					_check(all_names.contains("idle"), "wildlife idle clip: " + path)
					_check(all_names.contains("walk"), "wildlife walk clip: " + path)
					_check(all_names.contains("attack"), "wildlife attack clip: " + path)
					_check(all_names.contains("dead"), "wildlife death clip: " + path)
				if path.contains("/birds/"):
					var names := PackedStringArray(player.get_animation_list())
					var all_names := " ".join(names).to_lower()
					_check(all_names.contains("idle"), "bird idle clip: " + path)
					_check(all_names.contains("walk") or all_names.contains("fly") or all_names.contains("run"), "bird locomotion/flight clip: " + path)
			instance.free()

	var main_scene := load("res://scenes/main.tscn") as PackedScene
	_check(main_scene != null, "main game scene import")
	if main_scene != null:
		var game := main_scene.instantiate()
		root.add_child(game)
		await process_frame
		var wildlife_value: Variant = game.get("animals_nodes")
		var wildlife: Array = []
		if wildlife_value is Array:
			wildlife = wildlife_value
		else:
			_check(false, "wildlife node registry is available as an Array")
		_check(wildlife.size() == 8, "exactly eight centrally managed wildlife species spawn")
		var farm_system = game.get("farm_system")
		var ambient_bird_count := 0
		if farm_system != null:
			for farm_actor in farm_system.animated_roots:
				if bool(farm_actor.get_meta("wild_bird", false)):
					ambient_bird_count += 1
		_check(farm_system != null and ambient_bird_count == 3, "farm system spawns exactly three ambient birds without duplicate wildlife")
		_check(game.get("wildlife_carcasses") is Array, "wildlife carcass lifecycle is initialized")
		for animal in wildlife:
			_check(animal is Node3D and _find_node_of_type(animal, Skeleton3D) != null, "wildlife actor has a 3D skeleton")
			_check(_find_node_of_type(animal, AnimationPlayer) != null, "wildlife actor has animation playback")
			_check(_find_node_of_type(animal, Area3D) != null, "wildlife actor has direct click interaction area")
		if game.has_method("_make_cavalry_unit"):
			var cavalry := game.call("_make_cavalry_unit", Vector3(6,0,6), false) as Node3D
			_check(cavalry != null, "cavalry unit instantiation")
			if cavalry != null:
				var mount := cavalry.get_node_or_null("RiggedMount")
				_check(mount != null, "cavalry uses imported horse mount")
				_check(_find_node_of_type(mount, Skeleton3D) != null, "cavalry horse skeleton")
				_check(_find_node_of_type(mount, AnimationPlayer) != null, "cavalry horse animation player")
			var scout := game.call("_make_rigged_unit", "scout", Vector3(8,0,8)) as Node3D
			var mage := game.call("_make_rigged_unit", "mage", Vector3(10,0,10)) as Node3D
			_check(scout != null and scout.get_meta("rigged_character", false), "scout variant rig")
			_check(mage != null and mage.get_meta("rigged_character", false), "specialist variant rig")
		else:
			_check(false, "main scene exposes cavalry factory")
		game.queue_free()

	if failed:
		push_error("Asset validation failed: %d checks executed." % checked)
		quit(1)
	else:
		print("Asset validation passed: %d checks executed." % checked)
		quit(0)
