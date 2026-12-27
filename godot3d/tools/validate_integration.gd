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
	var game := packed.instantiate()
	root.add_child(game)
	await process_frame
	await process_frame

	var wildlife: Array = game.get("animals_nodes")
	_check(wildlife.size() == 8, "eight centrally managed wildlife actors spawn")
	var farm = game.get("farm_system")
	_check(farm != null and farm.animated_roots.size() == 3, "three ambient birds spawn without duplicate wildlife")
	_check(farm != null and farm.boat != null, "harbor vessel is created")

	var simulation = game.get("simulation")
	var systems = game.get("kingdom_systems")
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

	var fleet_sim = load("res://scripts/settlement_simulation.gd").new()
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
