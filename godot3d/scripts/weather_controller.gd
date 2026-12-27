extends Node3D
## Lightweight weather director for the mobile renderer.
signal weather_changed(label: String)

var world_environment: WorldEnvironment
var sun: DirectionalLight3D
var particles: GPUParticles3D
var clock := 0.0
var weather_clock := 0.0
var current_weather := "clear"
var current_label := "آسمان صاف"
var focus_position := Vector3.ZERO
var last_biome := ""
var rng := RandomNumberGenerator.new()

func _ready() -> void:
	rng.seed = 14052026
	_build_particles()
	_apply_weather("clear")

func setup(environment_node: WorldEnvironment, sun_node: DirectionalLight3D) -> void:
	world_environment = environment_node
	sun = sun_node
	_apply_weather(current_weather)

func set_focus(position: Vector3) -> void:
	focus_position = position
	if particles != null:
		particles.position = focus_position + Vector3(0.0, 20.0, 0.0)

func set_biome(biome: String) -> void:
	if biome == "قله‌های برفی" and current_weather != "snow":
		_apply_weather("snow")
	elif biome == "آتشفشانی" and current_weather != "ash":
		_apply_weather("ash")
	elif biome not in ["قله‌های برفی","آتشفشانی"] and current_weather in ["snow","ash"]:
		_apply_weather("clear")
	elif biome != last_biome and biome == "باتلاق" and current_weather == "clear" and rng.randf() < 0.42:
		_apply_weather("fog")
	last_biome = biome

func _process(delta: float) -> void:
	clock += delta
	weather_clock += delta
	if weather_clock >= 110.0:
		weather_clock = 0.0
		var choices := ["clear","clear","rain","fog","snow","ash"]
		_apply_weather(choices[rng.randi_range(0,choices.size()-1)])

func _build_particles() -> void:
	particles = GPUParticles3D.new()
	particles.name = "WeatherParticles"
	particles.amount = 240
	particles.lifetime = 3.2
	particles.emitting = false
	particles.local_coords = false
	particles.draw_order = GPUParticles3D.DRAW_ORDER_VIEW_DEPTH
	var process := ParticleProcessMaterial.new()
	process.emission_shape = ParticleProcessMaterial.EMISSION_SHAPE_BOX
	process.emission_box_extents = Vector3(88.0, 16.0, 88.0)
	process.direction = Vector3(0.0,-1.0,0.0)
	process.spread = 4.0
	process.gravity = Vector3(0.0,-18.0,0.0)
	process.initial_velocity_min = 14.0
	process.initial_velocity_max = 20.0
	process.scale_min = 0.035
	process.scale_max = 0.075
	particles.process_material = process
	var drop := BoxMesh.new()
	drop.size = Vector3(0.035,0.42,0.035)
	particles.draw_pass_1 = drop
	add_child(particles)

func _apply_weather(kind: String) -> void:
	current_weather = kind
	if particles == null:
		return
	var process := particles.process_material as ParticleProcessMaterial
	if process == null:
		push_warning("Weather particle material is unavailable; weather visuals remain disabled.")
		particles.emitting = false
		return
	var label := "آسمان صاف"
	particles.emitting = kind != "clear" and kind != "fog"
	match kind:
		"rain":
			label = "باران و رگبار"
			process.gravity = Vector3(0.0,-28.0,0.0)
			process.initial_velocity_min = 20.0
			process.initial_velocity_max = 27.0
			process.scale_min = 0.035
			process.scale_max = 0.055
			process.color = Color(0.55,0.72,0.88,0.75)
			var rain_mesh := BoxMesh.new()
			rain_mesh.size = Vector3(0.025,0.55,0.025)
			particles.draw_pass_1 = rain_mesh
		"fog":
			label = "مه غلیظ"
			particles.emitting = false
		"snow":
			label = "بارش برف"
			process.gravity = Vector3(0.0,-2.8,0.0)
			process.initial_velocity_min = 1.0
			process.initial_velocity_max = 3.0
			process.spread = 18.0
			process.scale_min = 0.06
			process.scale_max = 0.13
			process.color = Color(0.92,0.96,1.0,0.95)
			var snow_mesh := SphereMesh.new()
			snow_mesh.radius = 0.08
			snow_mesh.height = 0.16
			particles.draw_pass_1 = snow_mesh
		"ash":
			label = "بارش خاکستر آتشفشانی"
			process.gravity = Vector3(0.0,-1.4,0.0)
			process.initial_velocity_min = 1.0
			process.initial_velocity_max = 4.0
			process.spread = 22.0
			process.scale_min = 0.045
			process.scale_max = 0.10
			process.color = Color(0.34,0.29,0.24,0.82)
			var ash_mesh := SphereMesh.new()
			ash_mesh.radius = 0.07
			ash_mesh.height = 0.14
			particles.draw_pass_1 = ash_mesh
		_:
			process.gravity = Vector3(0.0,-18.0,0.0)
			process.spread = 4.0
			process.initial_velocity_min = 14.0
			process.initial_velocity_max = 20.0
	if world_environment != null and world_environment.environment != null:
		var environment := world_environment.environment
		environment.fog_enabled = kind in ["fog","rain","ash"]
		environment.fog_density = 0.018 if kind == "fog" else (0.009 if kind == "ash" else 0.0065)
		environment.fog_light_color = Color(0.55,0.61,0.64) if kind == "fog" else (Color(0.39,0.34,0.29) if kind == "ash" else Color(0.68,0.75,0.78))
	if sun != null:
		sun.light_energy = 0.56 if kind in ["rain","fog","ash"] else 0.88
		sun.light_color = Color(0.76,0.79,0.82) if kind == "snow" else (Color(0.82,0.68,0.54) if kind == "ash" else Color.WHITE)
	current_label = label
	weather_changed.emit(current_label)
