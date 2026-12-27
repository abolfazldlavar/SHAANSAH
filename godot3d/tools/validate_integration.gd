extends SceneTree

var failed := false
var checks := 0

func _initialize() -> void:
	call_deferred("_run")

func _check(condition: bool, label: String) -> void:
	checks += 1
	if not condition:
		failed = true
		push_error("INTEGRATION FAILED: " + label)
	else:
		print("INTEGRATION OK: " + label)

func _run() -> void:
	var packed := load("res://scenes/main.tscn") as PackedScene
	_check(packed != null, "main scene loads")
	if packed == null:
		quit(1)
		return
	var game: Variant = packed.instantiate()
	root.add_child(game)
	await process_frame
	await process_frame

	var wildlife: Array = game.get("animals_nodes")
	_check(wildlife.size() == 8, "eight centrally managed wildlife actors spawn")
	_check(game.unit_nodes.size() >= 15, "settlement spawns soldiers, citizens and specialist workers")
	var expected_roles := ["کشاورز", "چوب‌بُر", "سنگ‌بُر", "تاجر", "آسیابان", "نانوا"]
	for expected_role in expected_roles:
		var role_found := false
		for unit in game.unit_nodes:
			if str(unit.get_meta("unit_role", "")) == expected_role:
				role_found = true
				break
		_check(role_found, "visible NPC role exists: " + expected_role)
	var routine_index := -1
	for i in range(game.unit_nodes.size()):
		if str(game.unit_nodes[i].get_meta("unit_role", "")) == "کشاورز":
			routine_index = i
			break
	_check(routine_index >= 0, "a farmer is available for daily routine validation")
	if routine_index >= 0:
		var routine_worker: Node3D = game.unit_nodes[routine_index]
		game.unit_targets[routine_index] = routine_worker.position
		routine_worker.set_meta("routine_waiting", false)
		game._process(0.016)
		_check(bool(routine_worker.get_meta("routine_waiting", false)), "NPC pauses at a destination to perform its activity")
		game.world_time = float(routine_worker.get_meta("routine_wait_until", game.world_time)) + 0.1
		game._process(0.016)
		_check(not bool(routine_worker.get_meta("routine_waiting", true)), "NPC resumes its route after the activity pause")
		_check(game.unit_targets[routine_index].distance_to(routine_worker.position) > 1.0, "NPC receives a new route destination instead of orbiting one point")
	var world: Variant = game.get("world_generator")
	_check(world != null, "procedural world generator is connected")
	if world != null:
		var resource_nodes: Array = world.get("resource_nodes")
		var encounter_sites: Array = world.get("encounter_sites")
		_check(resource_nodes.size() >= 12, "world contains harvestable resource deposits")
		_check(encounter_sites.size() >= 5, "world contains faction camps and the final guardian")
		var route: Variant = world.call("find_path",Vector3(-20.0,0.0,0.0),Vector3(30.0,0.0,20.0))
		_check(typeof(route) == TYPE_PACKED_VECTOR3_ARRAY and route.size() > 2, "terrain A-star navigation returns a multi-node route")
		var water_route: PackedVector3Array = world.call("find_path",Vector3.ZERO,Vector3(100.0,0.0,100.0))
		_check(water_route.is_empty(), "A-star rejects disconnected ocean destinations instead of routing units over water")
	var weather: Variant = game.get("weather_controller")
	_check(weather != null, "biome-aware weather controller is connected")
	if weather != null:
		var weather_particles: Variant = weather.get("particles")
		_check(weather_particles is GPUParticles3D, "weather uses GPU particles supported by its process material")
		if weather_particles is GPUParticles3D:
			_check(weather_particles.process_material is ParticleProcessMaterial, "weather particle process material is assigned")
			weather.call("_apply_weather", "rain")
			_check(weather_particles.emitting, "rain enables weather particles")
			weather.call("_apply_weather", "clear")
	var audio: Variant = game.get("audio_manager")
	_check(audio != null, "music and sound manager is connected")
	if audio != null:
		_check(audio.get("music_player") is AudioStreamPlayer, "music player initializes")
		_check(audio.call("_load_audio", "res://assets/audio/music/missing_validation_track.mp3") == null, "missing optional audio is handled without loading a nonexistent resource")
		audio.call("play_music", "exploration")
		audio.call("play_sfx", "missing_validation_category")
	var farm: Variant = game.get("farm_system")
	var ambient_bird_count := 0
	if farm != null:
		for farm_actor in farm.animated_roots:
			if bool(farm_actor.get_meta("wild_bird", false)):
				ambient_bird_count += 1
	_check(farm != null and ambient_bird_count == 3, "exactly three ambient birds spawn without duplicate wildlife")
	_check(farm != null and farm.boat != null, "harbor vessel is created")

	var simulation: Variant = game.get("simulation")
	var systems: Variant = game.get("kingdom_systems")
	_check(simulation != null and systems != null, "economy and kingdom systems initialize")
	if simulation != null and systems != null and wildlife.size() == 8:
		simulation.resources["tools"] = 2
		simulation.resources["food"] = 80
		var prey: Node3D = wildlife[0]
		prey.position = game.camera_pivot + Vector3(1.0, 0.0, 0.0)
		game._hunt_wildlife_animal(prey)
		_check(bool(prey.get_meta("hunted", false)), "direct field hunt marks target as hunted")
		_check(game.wildlife_carcasses.size() == 1, "successful hunt creates a carcass visual")
		_check(int(simulation.resources.get("leather", 0)) > 0, "field hunt awards actual inventory loot")
		game.world_time += 37.0
		game._process_wildlife_respawns()
		game._process_wildlife_carcasses()
		_check(not bool(prey.get_meta("hunted", true)) and prey.visible, "hunted animal respawns after cooldown")
		_check(game.wildlife_carcasses.is_empty(), "expired carcass is cleaned up")
		_check(not game._apply_army_order("آرایش خطی").is_empty(), "army line order is accepted")
		_check(str(game.get("army_order")) == "آرایش خطی", "army formation state updates")
		var soldiers := 0
		for unit in game.unit_nodes:
			if bool(unit.get_meta("is_soldier", false)):
				soldiers += 1
		_check(soldiers >= 7, "demo garrison exposes controllable soldiers")
		game._select_all_soldiers()
		_check(game.selected_units.size() == soldiers, "select-all command selects every living friendly soldier")
		game._clear_unit_selection()
		game._apply_army_order("گشت")
		var patrol_index := -1
		for i in range(game.unit_nodes.size()):
			if bool(game.unit_nodes[i].get_meta("is_soldier", false)):
				patrol_index = i
				break
		_check(patrol_index >= 0 and game.unit_targets[patrol_index].distance_to(game.unit_nodes[patrol_index].position) > 1.0, "castle patrol order assigns a real perimeter waypoint")
		var battle_message: String = game._start_raid_battle()
		_check(game.battle_active and not battle_message.is_empty(), "raid battle spawns a live enemy wave")
		var test_soldier: Node3D = null
		var test_enemy: Node3D = null
		for unit in game.unit_nodes:
			if bool(unit.get_meta("is_enemy", false)) and test_enemy == null:
				test_enemy = unit
			elif bool(unit.get_meta("is_soldier", false)) and test_soldier == null:
				test_soldier = unit
		if test_soldier != null and test_enemy != null:
			test_enemy.position = test_soldier.position + Vector3(1.0, 0.0, 0.0)
			test_enemy.set_meta("health", 1.0)
			test_soldier.set_meta("attack_clock", 0.0)
			game._process_combat(0.1)
			_check(bool(test_enemy.get_meta("dead", false)), "soldier attacks and defeats an adjacent enemy")
		else:
			_check(false, "battle exposes both friendly and hostile actors")

		simulation.buildings["بندر و اسکله"] = 1
		simulation.ships = 1
		simulation.ship_types["تجاری"] = 1
		farm.sync_fleet(simulation.ships)
		_check(farm.boat.visible, "fleet sync makes vessel visible")
		_check(farm.set_ship_destination("جزیره زمرد"), "ship accepts discovered island destination")
		for frame in range(100):
			farm._process(0.5)
		_check(not farm.is_ship_travelling(), "ship completes route to island")
		_check(farm.boat.position.distance_to(farm.island_destinations["جزیره زمرد"]) < 2.0, "ship reaches island destination")
		_check(bool(farm.island_nodes["جزیره زمرد"].visible), "destination island is revealed")

	var fleet_sim: Variant = load("res://scripts/settlement_simulation.gd").new()
	root.add_child(fleet_sim)
	fleet_sim.buildings["بندر و اسکله"] = 1
	fleet_sim.resources["wood"] = 150
	fleet_sim.resources["stone"] = 60
	fleet_sim.resources["gold"] = 80
	fleet_sim.resources["iron"] = 30
	_check(fleet_sim.build_special_ship("ماهیگیری"), "fishing vessel can be built")
	_check(fleet_sim.build_special_ship("جنگی"), "warship can be built")
	_check(int(fleet_sim.ship_types["ماهیگیری"]) == 1 and int(fleet_sim.ship_types["جنگی"]) == 1, "specialized fleet roles are recorded")
	fleet_sim.queue_free()

	game.queue_free()
	await process_frame
	if failed:
		push_error("Integrated gameplay validation failed: %d checks." % checks)
		quit(1)
	else:
		print("Integrated gameplay validation passed: %d checks." % checks)
		quit(0)
