extends Node3D
## SHAHANSHAH 3D - expanded mobile prototype: world, animated citizens, build/settings UI.
const CAMERA_MIN_ZOOM := 14.0
const CAMERA_MAX_ZOOM := 68.0
const KAYKIT := "res://assets/kaykit/addons/kaykit_medieval_hexagon_pack/Assets/gltf/"
const VUENA := "res://assets/vuena/"
const ADVENTURERS := "res://assets/adventurers/addons/kaykit_character_pack_adventures/Characters/gltf/"
const SettlementSimulation = preload("res://scripts/settlement_simulation.gd")
const FarmAndHarbor = preload("res://scripts/farm_and_harbor.gd")
const KingdomSystems = preload("res://scripts/kingdom_systems.gd")
const PixelSpriteLibrary = preload("res://scripts/pixel_sprite_library.gd")
const WorldGenerator = preload("res://scripts/world_generator.gd")
const SurvivalCampaign = preload("res://scripts/survival_campaign.gd")
const WeatherController = preload("res://scripts/weather_controller.gd")
const AudioManager = preload("res://scripts/audio_manager.gd")

var camera: Camera3D
var world_generator: Node3D
var survival_campaign
var survival_status_label: Label
var weather_controller
var audio_manager
var camera_pivot := Vector3.ZERO
var camera_distance := 34.0
var dragging := false
var last_pointer := Vector2.ZERO
# Touch points are tracked by finger index so Android pinch gestures do not
# depend on the optional built-in pan/scale gesture recognizer.
var touch_points: Dictionary = {}
var last_pinch_distance := 0.0
var last_pinch_center := Vector2.ZERO
var hud_label: Label
var simulation
var farm_system: Node
var kingdom_systems: Node
var unit_nodes: Array[Node3D] = []
var animals_nodes: Array[Node3D] = []
var wildlife_carcasses: Array[Node3D] = []
var wildlife_carcass_expiry: Array[float] = []
var army_order := "گشت"
var unit_legs: Array[Array] = []
var unit_targets: Array[Vector3] = []
var unit_speeds: Array[float] = []
var unit_animation_players: Array[AnimationPlayer] = []
var _shared_rig_animations: Dictionary = {}
var build_panel: PanelContainer
var settings_panel: PanelContainer
var catalog_panel: PanelContainer
var catalog_body: VBoxContainer
var catalog_title: Label
var catalog_status: Label
var build_action_button: Button
var active_catalog := "ساختمان‌ها"
var selected_catalog_item: Dictionary = {}
var selected_building := "خانه"
var build_count := 0
var placement_mode := false
var placement_preview: MeshInstance3D
var placed_building_positions: Array[Vector3] = []
var placed_building_visuals: Array[Node3D] = []
var world_time := 0.0
var day_night_light: DirectionalLight3D
var world_environment: WorldEnvironment
var battle_active := false
var battle_wave := 0
var active_encounter_index := -1
var combat_message := "نیروها آماده‌اند."
var main_layer: CanvasLayer
var selected_units: Array[Node3D] = []
var multi_select_mode := false
var move_order_mode := false
var selection_status_label: Label
var group_select_button: Button
var select_all_button: Button

func _ready() -> void:
	_build_environment()
	get_viewport().physics_object_picking = true
	_build_world()
	weather_controller = WeatherController.new()
	add_child(weather_controller)
	weather_controller.setup(world_environment, day_night_light)
	audio_manager = AudioManager.new()
	add_child(audio_manager)
	_build_camera()
	simulation = SettlementSimulation.new()
	add_child(simulation)
	simulation.state_changed.connect(_refresh_hud)
	_build_hud()
	_spawn_demo_units()
	_spawn_wildlife()
	farm_system = FarmAndHarbor.new()
	add_child(farm_system)
	farm_system.set_world_generator(world_generator)
	kingdom_systems = KingdomSystems.new()
	kingdom_systems.setup(simulation)
	add_child(kingdom_systems)
	survival_campaign = SurvivalCampaign.new()
	add_child(survival_campaign)
	survival_campaign.load_state()
	survival_campaign.state_changed.connect(_refresh_survival_hud)
	survival_campaign.story_event.connect(_on_survival_story_event)
	_refresh_survival_hud()
	simulation.state_changed.connect(_sync_livestock_visuals)
	_sync_livestock_visuals()
	_update_camera()

func _process(delta: float) -> void:
	world_time += delta
	for i in range(unit_nodes.size()):
		var unit := unit_nodes[i]
		if not is_instance_valid(unit) or bool(unit.get_meta("dead", false)):
			continue
		var final_target := unit_targets[i]
		var target := _get_navigation_target(unit,final_target)
		var to_target := target - unit.position
		to_target.y = 0.0
		if Vector2(unit.position.x-final_target.x,unit.position.z-final_target.z).length() < 0.8:
			if bool(unit.get_meta("manual_order", false)) or (bool(unit.get_meta("is_soldier", false)) and str(unit.get_meta("army_order", "")) in ["آرایش خطی", "آرایش دفاعی", "تجمع نیروها"]):
				unit_targets[i] = unit.position
			elif not bool(unit.get_meta("routine_waiting", false)):
				# Arrive, perform the role activity, then continue the daily route.
				unit.set_meta("routine_waiting", true)
				unit.set_meta("routine_wait_until", world_time + _unit_activity_duration(unit))
				unit_targets[i] = unit.position
			elif world_time >= float(unit.get_meta("routine_wait_until", world_time + 1.0)):
				unit.set_meta("routine_waiting", false)
				unit_targets[i] = _next_unit_waypoint(i)
			else:
				unit_targets[i] = unit.position
			to_target = unit_targets[i] - unit.position
			to_target.y = 0.0
		var moving := to_target.length() > 0.12
		if moving:
			var direction := to_target.normalized()
			var separation := Vector3.ZERO
			for other_index in range(unit_nodes.size()):
				if other_index == i:
					continue
				var other := unit_nodes[other_index]
				if not is_instance_valid(other) or bool(other.get_meta("dead",false)):
					continue
				var away := unit.position - other.position
				away.y = 0.0
				var distance := away.length()
				if distance > 0.01 and distance < 1.35:
					separation += away.normalized() * (1.35-distance)
			if separation.length() > 0.01:
				direction = (direction + separation.normalized() * 0.55).normalized()
			unit.position += direction * unit_speeds[i] * delta
			unit.rotation.y = lerp_angle(unit.rotation.y, atan2(direction.x, direction.z), minf(delta * 5.0, 1.0))
		var phase := world_time * (7.0 if moving else 2.0) + float(i) * 1.4
		if unit_legs[i].size() >= 4 and moving:
			unit_legs[i][0].rotation.x = sin(phase) * 0.48
			unit_legs[i][1].rotation.x = -sin(phase) * 0.48
			unit_legs[i][2].rotation.x = -sin(phase) * 0.32
			unit_legs[i][3].rotation.x = sin(phase) * 0.32
		unit.position.y = float(world_generator.call("get_walk_height_at", unit.position.x, unit.position.z)) + 0.08 + (absf(sin(phase * 2.0)) * 0.045 if moving else 0.0)
		var performing_task := bool(unit.get_meta("routine_waiting", false)) and not bool(unit.get_meta("is_soldier", false))
		if i < unit_animation_players.size() and unit_animation_players[i] != null:
			_play_unit_animation(unit_animation_players[i], moving, "work" if performing_task else "")
		_play_pixel_unit_animation(unit, moving, "idle" if performing_task else "")
		if unit.has_meta("mount_animation_player"):
			_play_mount_animation(unit.get_meta("mount_animation_player"), moving)
	_process_wildlife_respawns()
	_process_wildlife_carcasses()
	_process_wildlife_ai(delta)
	_process_combat(delta)
	_update_survival_expedition(delta)
	if weather_controller != null:
		weather_controller.set_focus(camera_pivot)
		weather_controller.set_biome(str(world_generator.call("get_biome_at",camera_pivot.x,camera_pivot.z)))
	if day_night_light != null:
		day_night_light.rotation_degrees.x = -38.0 - sin(world_time * 0.025) * 18.0

func _get_navigation_target(unit: Node3D, destination: Vector3) -> Vector3:
	var cached_target: Vector3 = unit.get_meta("navigation_target",Vector3.ZERO)
	var path: PackedVector3Array = unit.get_meta("navigation_path",PackedVector3Array())
	var path_index := int(unit.get_meta("navigation_index",0))
	if bool(unit.get_meta("navigation_failed", false)) and unit.has_meta("navigation_target") and cached_target.distance_to(destination) <= 2.0:
		return unit.position
	if path.is_empty() or not unit.has_meta("navigation_target") or cached_target.distance_to(destination) > 2.0:
		var path_result: Variant = world_generator.call("find_path",unit.position,destination)
		if typeof(path_result) == TYPE_PACKED_VECTOR3_ARRAY:
			path = path_result
		else:
			path = PackedVector3Array()
		path_index = 0
		unit.set_meta("navigation_target",destination)
		if path.is_empty():
			unit.set_meta("navigation_failed", true)
			unit.set_meta("navigation_path", path)
			unit.set_meta("navigation_index", 0)
			return unit.position
		unit.set_meta("navigation_failed", false)
	while path_index < path.size() and unit.position.distance_to(path[path_index]) < 1.5:
		path_index += 1
	unit.set_meta("navigation_path",path)
	unit.set_meta("navigation_index",path_index)
	if path_index < path.size():
		return path[path_index]
	return destination

func _mat(color: Color) -> StandardMaterial3D:
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.roughness = 0.92
	return material

func _box(parent: Node3D, size: Vector3, pos: Vector3, color: Color) -> MeshInstance3D:
	var n := MeshInstance3D.new()
	var m := BoxMesh.new()
	m.size = size
	n.mesh = m
	n.position = pos
	n.material_override = _mat(color)
	parent.add_child(n)
	return n

func _add_asset(path: String, position: Vector3, scale_value: float = 1.0) -> Node3D:
	var packed := load(path) as PackedScene
	if packed == null:
		return null
	var instance := packed.instantiate() as Node3D
	if instance == null:
		return null
	instance.position = position
	instance.scale = Vector3.ONE * scale_value
	add_child(instance)
	if path.contains("/buildings/green/") or path.contains("/decoration/nature/"):
		var pixel_prop: Sprite3D = PixelSpriteLibrary.create_static_sprite(path.get_file().get_basename())
		if pixel_prop != null:
			instance.add_child(pixel_prop)
			_set_model_meshes_visible(instance, false)
	return instance

func _build_environment() -> void:
	var world_env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_SKY
	environment.sky = Sky.new()
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	environment.ambient_light_color = Color(0.58, 0.66, 0.72)
	environment.ambient_light_energy = 0.52
	environment.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	environment.fog_enabled = true
	environment.fog_light_color = Color(0.68, 0.75, 0.78)
	environment.fog_density = 0.0065
	environment.fog_sky_affect = 0.7
	world_env.environment = environment
	add_child(world_env)
	world_environment = world_env
	day_night_light = DirectionalLight3D.new()
	day_night_light.rotation_degrees = Vector3(-48, -35, 0)
	day_night_light.light_energy = 0.88
	day_night_light.shadow_enabled = true
	add_child(day_night_light)

func _terrain_material() -> ShaderMaterial:
	# Procedural variation prevents the large island from reading as a flat green plane.
	var shader := Shader.new()
	shader.code = """
shader_type spatial;
render_mode diffuse_burley, specular_schlick_ggx;
varying vec3 world_position;
float hash21(vec2 p) {
	p = fract(p * vec2(123.34, 456.21));
	p += dot(p, p + 45.32);
	return fract(p.x * p.y);
}
float noise2(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	float a = hash21(i);
	float b = hash21(i + vec2(1.0, 0.0));
	float c = hash21(i + vec2(0.0, 1.0));
	float d = hash21(i + vec2(1.0, 1.0));
	return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
void vertex() {
	world_position = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
}
void fragment() {
	vec2 p = world_position.xz;
	float broad = noise2(p * 0.075);
	float medium = noise2(p * 0.42);
	float fine = noise2(p * 2.8);
	float patch = smoothstep(0.30, 0.78, broad * 0.68 + medium * 0.32);
	vec3 dark_grass = vec3(0.105, 0.245, 0.105);
	vec3 light_grass = vec3(0.205, 0.355, 0.145);
	vec3 grass = mix(dark_grass, light_grass, patch);
	grass *= 0.91 + fine * 0.16;
	float fleck = step(0.91, noise2(p * 7.0));
	grass = mix(grass, vec3(0.28, 0.36, 0.16), fleck * 0.16);
	ALBEDO = grass;
	ROUGHNESS = 0.98;
}
"""
	var material := ShaderMaterial.new()
	material.shader = shader
	return material

func _build_world() -> void:
	world_generator = WorldGenerator.new()
	world_generator.name = "OpenWorldContinent"
	add_child(world_generator)
	var castle_position := Vector3(0.0, float(world_generator.call("get_height_at", 0.0, 0.0)), 0.0)
	var castle := _add_asset(KAYKIT + "buildings/green/building_castle_green.gltf", castle_position, 2.2)
	placed_building_positions.append(castle_position)
	if castle == null:
		_box(self, Vector3(8, 6, 8), Vector3(0, 3, 0), Color(0.66, 0.63, 0.56))
	var paths := ["building_home_A_green.gltf","building_home_B_green.gltf","building_lumbermill_green.gltf","building_market_green.gltf","building_windmill_green.gltf","building_barracks_green.gltf","building_blacksmith_green.gltf","building_archeryrange_green.gltf"]
	var positions := [Vector3(-16,0,-13),Vector3(-8,0,-14),Vector3(10,0,-16),Vector3(18,0,-9),Vector3(17,0,5),Vector3(-17,0,12),Vector3(-8,0,17),Vector3(10,0,16)]
	for i in range(paths.size()):
		positions[i].y = float(world_generator.call("get_height_at", positions[i].x, positions[i].z))
		placed_building_positions.append(positions[i])
		if _add_asset(KAYKIT + "buildings/green/" + paths[i], positions[i], 1.8) == null:
			_box(self, Vector3(3.5,2.5,3.5), positions[i] + Vector3(0,1.25,0), Color(0.7,0.54,0.35))
	_build_paths_and_props()
	world_generator.call("spawn_external_prop","torch",Vector3(24.0,float(world_generator.call("get_height_at",24.0,8.0)),8.0),0.8)
	world_generator.call("spawn_external_prop","backpack",Vector3(26.0,float(world_generator.call("get_height_at",26.0,8.0)),8.0),0.8)

func _build_river() -> void:
	# Winding river represented by linked water segments with sandy banks.
	var points := [Vector3(-83,0.10,-35),Vector3(-62,0.10,-27),Vector3(-43,0.10,-14),Vector3(-25,0.10,0),Vector3(-8,0.10,17),Vector3(12,0.10,28),Vector3(34,0.10,34),Vector3(58,0.10,30),Vector3(83,0.10,18)]
	for i in range(points.size()-1):
		var a: Vector3 = points[i]
		var b: Vector3 = points[i+1]
		var mid := (a+b)*0.5
		var length := a.distance_to(b)
		var angle := atan2(b.z-a.z,b.x-a.x)
		var water := _box(self, Vector3(length+2.5,0.12,6.2), mid + Vector3(0.0,-0.035,0.0), Color(0.10,0.42,0.66))
		water.rotation.y = -angle
		var bank_offset := Vector3(sin(angle) * 4.0, -0.10, -cos(angle) * 4.0)
		var bank1 := _box(self, Vector3(length+3.0,0.20,1.0), mid + bank_offset, Color(0.67,0.58,0.36))
		bank1.rotation.y = -angle
		var bank2 := _box(self, Vector3(length+3.0,0.20,1.0), mid - bank_offset, Color(0.67,0.58,0.36))
		bank2.rotation.y = -angle

func _build_forest() -> void:
	for i in range(150):
		var angle := float(i)*2.399963
		var radius := 48.0 + float(i%7)*3.1
		var pos := Vector3(cos(angle)*radius,0,sin(angle)*radius)
		if pos.length() < 36.0 or (absf(pos.x)<12.0 and absf(pos.z)<24.0):
			continue
		var tree_name := "tree_single_A.gltf" if i%3==0 else "tree_single_B.gltf"
		if _add_asset(KAYKIT+"decoration/nature/"+tree_name,pos,1.8+float(i%3)*0.25)==null:
			_spawn_tree_fallback(pos,1.0+float(i%3)*0.12)
	for i in range(32):
		var angle := TAU*float(i)/32.0
		_add_asset(KAYKIT+"decoration/nature/rock_single_A.gltf",Vector3(cos(angle)*78.0,-0.1,sin(angle)*78.0),1.7)


func _build_perimeter_landscape() -> void:
	# Dense natural skyline hides the square terrain edge and frames the playable valley.
	for i in range(132):
		var angle := TAU * float(i) / 132.0
		var radius := 73.0 + float(i % 5) * 2.1
		var pos := Vector3(cos(angle) * radius, 0.0, sin(angle) * radius)
		var tree_name := "tree_single_A.gltf" if i % 4 == 0 else "tree_single_B.gltf"
		var tree_scale := 2.0 + float(i % 4) * 0.22
		if _add_asset(KAYKIT + "decoration/nature/" + tree_name, pos, tree_scale) == null:
			_spawn_tree_fallback(pos, tree_scale * 0.72)
	# Layered low-poly ridges behind the forest create a distant mountain wall.
	for i in range(24):
		var angle := TAU * (float(i) + 0.35) / 24.0
		var radius := 88.0 + float(i % 3) * 2.0
		var peak := Node3D.new()
		peak.position = Vector3(cos(angle) * radius, 7.0 + float(i % 4) * 1.4, sin(angle) * radius)
		peak.rotation.y = angle
		add_child(peak)
		var mountain := CylinderMesh.new()
		mountain.top_radius = 0.8 + float(i % 3) * 0.5
		mountain.bottom_radius = 8.0 + float(i % 4) * 1.6
		mountain.height = 18.0 + float(i % 5) * 3.0
		mountain.radial_segments = 7
		var rock := MeshInstance3D.new()
		rock.mesh = mountain
		rock.position.y = mountain.height * 0.5 - 1.0
		rock.material_override = _mat(Color(0.34 + float(i % 3) * 0.025, 0.36 + float(i % 4) * 0.018, 0.34 + float(i % 2) * 0.025))
		peak.add_child(rock)
		# Smaller foothills soften the mountain bases.
		for j in range(2):
			var boulder := MeshInstance3D.new()
			var boulder_mesh := SphereMesh.new()
			boulder.mesh = boulder_mesh
			boulder.position = Vector3((float(j) - 0.5) * 5.0, 1.0, 2.0)
			boulder.scale = Vector3(3.2, 2.2, 2.8)
			boulder.material_override = _mat(Color(0.39, 0.40, 0.36))
			peak.add_child(boulder)
	# Scattered rocks and scrub make the transition from the playable meadow natural.
	for i in range(58):
		var angle := float(i) * 2.399963
		var radius := 58.0 + float(i % 9) * 2.0
		var pos := Vector3(cos(angle) * radius, 0.0, sin(angle) * radius)
		var rock := MeshInstance3D.new()
		var mesh := SphereMesh.new()
		rock.mesh = mesh
		rock.position = pos + Vector3(0, 0.35, 0)
		rock.scale = Vector3(0.7 + float(i % 4) * 0.25, 0.45 + float(i % 3) * 0.18, 0.8 + float(i % 5) * 0.18)
		rock.material_override = _mat(Color(0.40, 0.41, 0.36))
		add_child(rock)

func _spawn_tree_fallback(pos: Vector3, size_value: float) -> void:
	var root := Node3D.new()
	root.position = pos
	add_child(root)
	_box(root,Vector3(0.6,2.8,0.6)*size_value,Vector3(0,1.4,0),Color(0.32,0.20,0.12))
	var crown := MeshInstance3D.new()
	var cone := PrismMesh.new()
	cone.size = Vector3(3.6,4.0,3.6)*size_value
	crown.mesh = cone
	crown.position = Vector3(0,3.5*size_value,0)
	crown.material_override = _mat(Color(0.13,0.36,0.19))
	root.add_child(crown)

func _build_paths_and_props() -> void:
	for i in range(7):
		var x := -18.0 + float(i)*6.0
		_box(self,Vector3(5.5,0.12,2.0),Vector3(x,0.04,3.0),Color(0.58,0.49,0.34))
	for i in range(24):
		var angle := TAU*float(i)/24.0
		var pos := Vector3(cos(angle)*40.0,0,sin(angle)*40.0)
		pos.y = float(world_generator.call("get_height_at", pos.x, pos.z))
		_box(self,Vector3(0.7,0.45,0.7),pos+Vector3(0,0.22,0),Color(0.55,0.52,0.43))

func _build_camera() -> void:
	camera = Camera3D.new()
	camera.projection = Camera3D.PROJECTION_ORTHOGONAL
	camera.size = camera_distance
	add_child(camera)

func _update_camera() -> void:
	if camera == null: return
	camera.size = camera_distance
	camera.position = camera_pivot + Vector3(camera_distance*0.72,camera_distance*0.82,camera_distance*0.72)
	camera.look_at(camera_pivot,Vector3.UP)

func _ui_panel_style() -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.105, 0.075, 0.045, 0.96)
	style.border_color = Color(0.72, 0.52, 0.25, 1.0)
	style.set_border_width_all(3)
	style.set_corner_radius_all(7)
	style.content_margin_left = 12
	style.content_margin_right = 12
	style.content_margin_top = 9
	style.content_margin_bottom = 9
	return style

func _ui_button_style(hovered: bool = false, pressed: bool = false) -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.43, 0.29, 0.13, 1.0) if pressed else (Color(0.55, 0.39, 0.19, 1.0) if hovered else Color(0.29, 0.20, 0.11, 1.0))
	style.border_color = Color(0.83, 0.68, 0.39, 1.0)
	style.set_border_width_all(1)
	style.set_corner_radius_all(4)
	style.content_margin_left = 8
	style.content_margin_right = 8
	style.content_margin_top = 5
	style.content_margin_bottom = 5
	return style

func _style_button(button: Button) -> void:
	button.add_theme_stylebox_override("normal", _ui_button_style())
	button.add_theme_stylebox_override("hover", _ui_button_style(true))
	button.add_theme_stylebox_override("pressed", _ui_button_style(false, true))
	button.add_theme_color_override("font_color", Color(0.96, 0.89, 0.70))
	button.add_theme_color_override("font_hover_color", Color(1.0, 0.96, 0.82))
	button.add_theme_font_size_override("font_size", 14)

func _build_hud() -> void:
	main_layer = CanvasLayer.new()
	add_child(main_layer)
	var top := PanelContainer.new()
	top.position = Vector2(12, 10)
	top.custom_minimum_size = Vector2(430, 146)
	top.add_theme_stylebox_override("panel", _ui_panel_style())
	main_layer.add_child(top)
	var v := VBoxContainer.new()
	top.add_child(v)
	var title := Label.new()
	title.text = "شاهنشاه  |  فرمانروایی و تدبیر"
	title.add_theme_color_override("font_color", Color(0.96, 0.79, 0.40))
	title.add_theme_font_size_override("font_size", 19)
	v.add_child(title)
	hud_label = Label.new()
	hud_label.add_theme_color_override("font_color", Color(0.94, 0.88, 0.72))
	hud_label.add_theme_font_size_override("font_size", 14)
	v.add_child(hud_label)

	var toolbar_panel := PanelContainer.new()
	toolbar_panel.position = Vector2(8, get_viewport().get_visible_rect().size.y - 96)
	toolbar_panel.size = Vector2(get_viewport().get_visible_rect().size.x - 16, 86)
	toolbar_panel.add_theme_stylebox_override("panel", _fantasy_dock_style())
	main_layer.add_child(toolbar_panel)
	var toolbar_scroll := ScrollContainer.new()
	toolbar_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_AUTO
	toolbar_scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	toolbar_panel.add_child(toolbar_scroll)
	var toolbar := HBoxContainer.new()
	toolbar.add_theme_constant_override("separation", 8)
	toolbar.size_flags_vertical = Control.SIZE_EXPAND_FILL
	toolbar_scroll.add_child(toolbar)
	for tab in ["ساختمان‌ها", "اقتصاد", "مردم", "ارتش", "دامداری", "حیوانات", "دریا و کشتی", "ماجراجویی", "بقا و داستان", "مدیریت"]:
		_add_toolbar_button(toolbar, tab, _open_catalog.bind(tab))
	_add_toolbar_button(toolbar, "تنظیمات", _toggle_settings_panel)
	_add_toolbar_button(toolbar, "ذخیره", _on_save_pressed)
	_add_toolbar_button(toolbar, "بارگذاری", _on_load_pressed)
	_add_toolbar_button(toolbar, "مرکز نقشه", _center_camera)

	_build_selection_controls()
	_build_catalog_panel()
	survival_status_label = Label.new()
	survival_status_label.position = Vector2(12, 258)
	survival_status_label.custom_minimum_size = Vector2(520, 34)
	survival_status_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	survival_status_label.add_theme_color_override("font_color", Color(0.92,0.84,0.64))
	survival_status_label.add_theme_font_size_override("font_size", 12)
	main_layer.add_child(survival_status_label)
	_refresh_survival_hud()
	_build_settings_panel()
	_build_mobile_controls()
	_refresh_hud()
	var help := Label.new()
	help.text = "لمس سرباز: انتخاب | دکمهٔ همه سربازها: انتخاب کامل | فرمان حرکت: تعیین مقصد | کشیدن صفحه: حرکت نقشه"
	help.position = Vector2(12, get_viewport().get_visible_rect().size.y - 122)
	help.add_theme_color_override("font_color", Color(0.97, 0.91, 0.76))
	main_layer.add_child(help)

func _fantasy_dock_style() -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.105, 0.065, 0.038, 0.97)
	style.border_color = Color(0.82, 0.62, 0.29, 1.0)
	style.set_border_width_all(3)
	style.set_corner_radius_all(13)
	style.shadow_color = Color(0.015, 0.01, 0.006, 0.72)
	style.shadow_size = 9
	style.shadow_offset = Vector2(0, 3)
	style.content_margin_left = 9
	style.content_margin_right = 9
	style.content_margin_top = 6
	style.content_margin_bottom = 6
	return style

func _fantasy_button_style(state: int = 0) -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.36, 0.20, 0.095, 1.0)
	if state == 1:
		style.bg_color = Color(0.54, 0.34, 0.13, 1.0)
	elif state == 2:
		style.bg_color = Color(0.22, 0.13, 0.075, 1.0)
	style.border_color = Color(0.77, 0.57, 0.27, 1.0) if state != 1 else Color(1.0, 0.82, 0.43, 1.0)
	style.set_border_width_all(2)
	style.set_corner_radius_all(9)
	style.shadow_color = Color(0.02, 0.012, 0.006, 0.65)
	style.shadow_size = 3
	style.shadow_offset = Vector2(0, 2)
	style.content_margin_left = 7
	style.content_margin_right = 7
	style.content_margin_top = 5
	style.content_margin_bottom = 5
	return style

func _toolbar_icon(tab: String) -> String:
	match tab:
		"ساختمان‌ها": return "♜"
		"اقتصاد": return "◈"
		"مردم": return "♟"
		"ارتش": return "⚔"
		"دامداری": return "♞"
		"حیوانات": return "♘"
		"دریا و کشتی": return "⚓"
		"ماجراجویی": return "✦"
		"مدیریت": return "♛"
		"تنظیمات": return "⚙"
		"ذخیره": return "▣"
		"بارگذاری": return "⇧"
		"مرکز نقشه": return "⌖"
	return "◆"

func _add_toolbar_button(parent: HBoxContainer, text_value: String, callback: Callable) -> void:
	var b := Button.new()
	b.text = _toolbar_icon(text_value) + "\n" + text_value
	b.custom_minimum_size = Vector2(91, 58)
	b.add_theme_stylebox_override("normal", _fantasy_button_style())
	b.add_theme_stylebox_override("hover", _fantasy_button_style(1))
	b.add_theme_stylebox_override("pressed", _fantasy_button_style(2))
	b.add_theme_color_override("font_color", Color(0.96, 0.86, 0.62))
	b.add_theme_color_override("font_hover_color", Color(1.0, 0.95, 0.78))
	b.add_theme_font_size_override("font_size", 12)
	b.pressed.connect(callback)
	parent.add_child(b)

func _build_mobile_controls() -> void:
	var pad := VBoxContainer.new()
	pad.position = Vector2(get_viewport().get_visible_rect().size.x - 142, get_viewport().get_visible_rect().size.y - 205)
	main_layer.add_child(pad)
	var up := Button.new()
	up.text = "▲"
	up.custom_minimum_size = Vector2(54, 42)
	_style_button(up)
	up.pressed.connect(_move_camera.bind(Vector2(0, -1)))
	pad.add_child(up)
	var row := HBoxContainer.new()
	pad.add_child(row)
	for item in [["◀", Vector2(-1, 0)], ["▼", Vector2(0, 1)], ["▶", Vector2(1, 0)]]:
		var button := Button.new()
		button.text = item[0]
		button.custom_minimum_size = Vector2(48, 42)
		_style_button(button)
		button.pressed.connect(_move_camera.bind(item[1]))
		row.add_child(button)

func _catalog_items(tab: String) -> Array:
	match tab:
		"ساختمان‌ها":
			return [
				{"name":"قلعه و دژ", "detail":"مرکز فرمانروایی و دفاع", "cost":"چوب 80 | سنگ 120"},
				{"name":"خانه", "detail":"افزایش ظرفیت جمعیت", "cost":"چوب 20 | سنگ 5"},
				{"name":"کلبه چوب‌بُر", "detail":"تولید چوب", "cost":"چوب 15"},
				{"name":"معدن سنگ", "detail":"استخراج سنگ؛ پیش‌نیاز استخدام سنگ‌بُر", "cost":"چوب 25 | سنگ 15"},
				{"name":"معدن آهن", "detail":"استخراج آهن؛ پیش‌نیاز آهنگری", "cost":"چوب 35 | سنگ 30"},
				{"name":"آغل دام", "detail":"افزایش پایداری دامداری", "cost":"چوب 30 | سنگ 10"},
				{"name":"مزرعه", "detail":"تولید غذا", "cost":"چوب 20 | سنگ 10"},
				{"name":"آسیاب", "detail":"آماده‌سازی غلات", "cost":"چوب 30 | سنگ 10"},
				{"name":"نانوایی", "detail":"تبدیل آرد به نان", "cost":"چوب 20"},
				{"name":"بازار", "detail":"خرید و فروش منابع", "cost":"چوب 30 | سنگ 10"},
				{"name":"انبار", "detail":"ذخیره منابع قلمرو", "cost":"چوب 25"},
				{"name":"انبار غذا", "detail":"مدیریت ذخیره خوراک", "cost":"چوب 20"},
				{"name":"چاه", "detail":"تأمین آب", "cost":"چوب 10 | سنگ 15"},
				{"name":"کلیسا", "detail":"خدمات و رضایت مردم", "cost":"چوب 30 | سنگ 30"},
				{"name":"مسافرخانه", "detail":"خدمات شهروندان", "cost":"چوب 25"},
				{"name":"پادگان", "detail":"آموزش و جذب نیرو", "cost":"چوب 35 | سنگ 20"},
				{"name":"میدان تیراندازی", "detail":"آموزش کمانداران", "cost":"چوب 25"},
				{"name":"کارگاه آهنگری", "detail":"تولید سلاح و زره", "cost":"چوب 20 | سنگ 20"},
				{"name":"کارگاه کمان‌سازی", "detail":"ساخت کمان", "cost":"چوب 20"},
				{"name":"کارگاه نیزه‌سازی", "detail":"ساخت نیزه", "cost":"چوب 20"},
				{"name":"کارگاه زره‌سازی", "detail":"ساخت زره", "cost":"چوب 25 | سنگ 10"},
				{"name":"برج نگهبانی", "detail":"دیده‌بانی و دفاع", "cost":"سنگ 35 | چوب 10"},
				{"name":"دیوار و دروازه", "detail":"استحکامات شهر", "cost":"سنگ 20"},
				{"name":"خندق", "detail":"مانع دفاعی پیرامون قلعه", "cost":"نیروی کار"},
				{"name":"اسطبل", "detail":"نگهداری و آماده‌سازی اسب", "cost":"چوب 35"},
				{"name":"بندر و اسکله", "detail":"ساخت و پشتیبانی کشتی", "cost":"چوب 45 | سنگ 15"}
			]
		"اقتصاد":
			return [
				{"name":"جمع‌آوری چوب", "detail":"افزودن چوب به خزانه", "cost":"اقدام فوری"},
				{"name":"فروش چوب", "detail":"تبدیل 20 چوب به 5 طلا", "cost":"چوب 20"},
				{"name":"فروش غذا", "detail":"تبدیل 20 غذا به 5 طلا", "cost":"غذا 20"},
				{"name":"ساخت مزرعه", "detail":"افزودن یک مزرعه به تولید", "cost":"چوب 20 | سنگ 10"},
				{"name":"خرید گوسفند", "detail":"افزودن دام و تولید غذا", "cost":"طلا 8 | غذا 5"},
				{"name":"ساخت کشتی", "detail":"افزودن کشتی به ناوگان", "cost":"چوب 45 | سنگ 15"}
			]
		"مردم":
			return [
				{"name":"شهروند", "detail":"نیروی انسانی و جمعیت قلمرو", "cost":"غذا و مسکن"},
				{"name":"دهقان", "detail":"کارگر مزارع و منابع", "cost":"غذا"},
				{"name":"چوب‌بُر", "detail":"کار در جنگل و تولید چوب", "cost":"ابزار"},
				{"name":"سنگ‌بُر", "detail":"استخراج سنگ", "cost":"معدن سنگ"},
				{"name":"معدن‌کار", "detail":"استخراج آهن برای ابزار و سلاح", "cost":"معدن آهن"},
				{"name":"کشاورز", "detail":"کشت و برداشت محصول", "cost":"غذا"},
				{"name":"آسیابان", "detail":"تبدیل گندم به آرد", "cost":"آسیاب + غذا"},
				{"name":"نانوا", "detail":"تولید نان", "cost":"آرد"},
				{"name":"آهنگر", "detail":"ساخت ابزار و سلاح", "cost":"مواد اولیه"},
				{"name":"تاجر", "detail":"مبادله و حمل کالا", "cost":"طلا"},
				{"name":"کشیش", "detail":"خدمات مذهبی و اجتماعی", "cost":"طلا"}
			]
		"ارتش":
			return [
				{"name":"نیزه‌دار", "detail":"پیاده‌نظام ارزان", "cost":"طلا و نیزه"},
				{"name":"کماندار", "detail":"حمله از راه دور", "cost":"طلا و کمان"},
				{"name":"کماندار پولادی", "detail":"تیرانداز زره‌پوش", "cost":"طلا و کمان پولادی"},
				{"name":"شمشیرزن", "detail":"پیاده‌نظام سنگین", "cost":"طلا و شمشیر"},
				{"name":"گرزدار", "detail":"مبارز تهاجمی", "cost":"طلا و گرز"},
				{"name":"نیزه‌دار عرب", "detail":"نیروی سبک و سریع", "cost":"طلا"},
				{"name":"کماندار عرب", "detail":"تیرانداز متحرک", "cost":"طلا و کمان"},
				{"name":"سواره‌نظام", "detail":"یورش سریع", "cost":"طلا و اسب"},
				{"name":"شوالیه", "detail":"سواره‌نظام سنگین", "cost":"طلا و اسب و زره"},
				{"name":"مهندس محاصره", "detail":"ساخت و راهبری ادوات", "cost":"طلا"},
				{"name":"آتش‌انداز", "detail":"نیروی ویژه محاصره", "cost":"طلا"},
				{"name":"فرمانده", "detail":"هدایت دسته‌های نظامی", "cost":"طلا"}
			]
		"دامداری":
			return [
				{"name":"گوسفند", "detail":"تولید پشم و گوشت", "cost":"طلا 8 | غذا 5"},
				{"name":"گاو", "detail":"تولید شیر و گوشت", "cost":"طلا"},
				{"name":"خوک", "detail":"تولید گوشت", "cost":"طلا"},
				{"name":"اسب", "detail":"سواره‌نظام و حمل‌ونقل", "cost":"طلا"},
				{"name":"مرغ", "detail":"تولید تخم‌مرغ", "cost":"غذا"},
				{"name":"گله‌داری", "detail":"مدیریت چراگاه و دام", "cost":"زمین"}
			]
		"حیوانات":
			return [
				{"name":"گاو", "detail":"حیوان اهلی مزرعه", "cost":"دامداری"},
				{"name":"گوسفند", "detail":"حیوان اهلی مزرعه", "cost":"دامداری"},
				{"name":"خوک", "detail":"حیوان اهلی مزرعه", "cost":"دامداری"},
				{"name":"اسب", "detail":"حیوان سواری و بارکش", "cost":"اسطبل"},
				{"name":"مرغ", "detail":"پرنده اهلی", "cost":"مرغداری"},
				{"name":"روباه", "detail":"حیات‌وحش جنگل", "cost":"زیستگاه طبیعی"},
				{"name":"گربه", "detail":"حیوان شهری", "cost":"زیستگاه طبیعی"},
				{"name":"جغد", "detail":"پرنده حیات‌وحش", "cost":"زیستگاه طبیعی"},
				{"name":"گوزن", "detail":"حیات‌وحش قابل شکار", "cost":"جنگل"},
				{"name":"خرگوش", "detail":"حیات‌وحش کوچک", "cost":"جنگل"}
			]
		"دریا و کشتی":
			return [
				{"name":"کشتی تجاری", "detail":"حمل کالا و تجارت دریایی", "cost":"چوب 45 | سنگ 15"},
				{"name":"کشتی ماهیگیری", "detail":"تأمین غذا از دریا", "cost":"چوب"},
				{"name":"کشتی جنگی", "detail":"دفاع از آبراه‌ها", "cost":"چوب و طلا"},
				{"name":"ملوان", "detail":"خدمه کشتی", "cost":"غذا"},
				{"name":"سوار کردن مسافر", "detail":"افزودن مسافر به کشتی", "cost":"ظرفیت آزاد"},
				{"name":"پیاده کردن مسافر", "detail":"کاهش تعداد مسافران", "cost":"اقدام فوری"}
			]
		"ماجراجویی":
			return [
				{"name":"شکار حیوان نزدیک", "detail":"شکار روباه در صحنه با نزدیک شدن دوربین؛ احیای زیستگاه پس از ۳۵ ثانیه", "cost":"محدوده ۱۸ متر + ابزار/سلاح"},
				{"name":"شکار گوزن", "detail":"شکار در جنگل؛ دریافت گوشت و پوست", "cost":"ابزار/سلاح + ۱ غذا"},
				{"name":"شکار خرگوش", "detail":"شکار کوچک و کم‌هزینه", "cost":"ابزار/سلاح + ۱ غذا"},
				{"name":"شکار گراز وحشی", "detail":"شکار دشوار در دشت‌های کشف‌شده", "cost":"ابزار/سلاح + ۱ غذا"},
				{"name":"ساخت ابزار", "detail":"تولید ابزار در آهنگری", "cost":"۲ آهن + ۲ چوب"},
				{"name":"ساخت سلاح", "detail":"تولید سلاح در آهنگری", "cost":"۳ آهن + ۲ چوب"},
				{"name":"ساخت زره", "detail":"تولید زره در زره‌سازی", "cost":"۴ آهن + ۲ پوست"},
				{"name":"هدیه به اتحاد شمال", "detail":"بهبود رابطه دیپلماتیک", "cost":"۱۲ طلا"},
				{"name":"تجارت با امارت ساحلی", "detail":"اعزام هیئت تجاری", "cost":"۵ غذا"},
				{"name":"پیمان با قبیله کوهستان", "detail":"نیازمند رابطه مثبت", "cost":"رابطه ۳۵+"},
				{"name":"اکتشاف جزیره زمرد", "detail":"کشف جزیره و یافتن یادگار کمیاب", "cost":"کشتی + ۱۸ طلا + ۱۲ غذا"},
				{"name":"اکتشاف دشت‌های دوردست", "detail":"گشودن زیستگاه جانوران بزرگ", "cost":"کشتی + ۱۲ طلا + ۸ غذا"},
				{"name":"اکتشاف سواحل جنوبی", "detail":"گسترش نقشه دریایی", "cost":"کشتی + ۱۵ طلا + ۱۰ غذا"},
				{"name":"دریافت پاداش شکارچی ماهر", "detail":"۳ شکار موفق", "cost":"مأموریت"},
				{"name":"دریافت پاداش بازرگان جوان", "detail":"۳ معامله موفق", "cost":"مأموریت"},
				{"name":"دریافت پاداش کاوشگر", "detail":"کشف یک منطقه", "cost":"مأموریت"}
			]
		"بقا و داستان":
			return [
				{"name":"آغاز سفر اکتشافی","detail":"فعال‌سازی نیازهای بقا و پیشرفت داستان بر اساس موقعیت گروه","cost":"اعزام گروه"},
				{"name":"پایان سفر و بازگشت","detail":"خاتمه سفر اکتشافی","cost":"اقدام فوری"},
				{"name":"خوردن جیره","detail":"افزایش سطح گرسنگی","cost":"یک غذا"},
				{"name":"نوشیدن آب","detail":"افزایش سطح تشنگی","cost":"یک آب"},
				{"name":"برپایی اردوگاه","detail":"ساخت سرپناه و آتش در محل گروه","cost":"چادر یا کیت آتش"},
				{"name":"استراحت در اردوگاه","detail":"بازیابی توان، سلامت و گرما","cost":"ابتدا اردوگاه برپا کن"},
				{"name":"درمان زخم","detail":"بازیابی سلامت","cost":"یک بانداژ"},
				{"name":"برداشت چوب از طبیعت","detail":"جمع‌آوری مواد ساخت از محیط","cost":"محدوده جنگلی"},
				{"name":"استخراج سنگ از طبیعت","detail":"استخراج سنگ از زمین","cost":"محدوده کوهستانی"},
				{"name":"برداشت الیاف","detail":"برداشت الیاف گیاهی","cost":"چمنزار و جنگل"},
				{"name":"برداشت گیاه دارویی","detail":"مواد اولیه پادزهر و درمان","cost":"جنگل و مرداب"},
				{"name":"برداشت قارچ","detail":"خوراک و مواد دارویی","cost":"جنگل کهن"},
				{"name":"برداشت آب","detail":"پر کردن ذخیره آب گروه","cost":"کنار آب"},
				{"name":"ماهیگیری","detail":"صید ماهی در رودخانه و ساحل","cost":"چوب ماهیگیری + نزدیک آب"},
				{"name":"استخراج سنگ آهن","detail":"ماده اولیه ساخت سلاح و زره","cost":"کلنگ سنگی + معدن"},
				{"name":"جمع‌آوری بلور","detail":"بلور اسرارآمیز غار برای داستان","cost":"کلنگ سنگی + غار"},
				{"name":"ساخت تبر سنگی","detail":"ابزار برداشت چوب","cost":"۳ چوب، ۳ سنگ، ۲ الیاف"},
				{"name":"ساخت کلنگ سنگی","detail":"ابزار استخراج سنگ و معدن","cost":"۳ چوب، ۴ سنگ، ۲ الیاف"},
				{"name":"ساخت نیزه شکار","detail":"سلاح دفاع و شکار","cost":"۳ چوب، ۲ سنگ، ۱ الیاف"},
				{"name":"ساخت کمان ساده","detail":"سلاح دوربرد","cost":"۴ چوب، ۳ الیاف"},
				{"name":"ساخت تیر","detail":"پنج تیر برای کمان","cost":"چوب، سنگ، الیاف"},
				{"name":"ساخت مشعل","detail":"نور غار و تاریکی","cost":"چوب و الیاف"},
				{"name":"ساخت بانداژ","detail":"درمان زخم‌ها","cost":"گیاه دارویی و الیاف"},
				{"name":"ساخت پادزهر","detail":"مقابله با سم مرداب","cost":"گیاه و قارچ"},
				{"name":"ساخت شنل گرم","detail":"کاهش اثر سرمای قله‌های برفی","cost":"پوست و الیاف"},
				{"name":"ساخت چادر","detail":"سرپناه استراحت گروه","cost":"چوب، الیاف و پوست"},
				{"name":"ساخت کیت آتش","detail":"برپایی آتش اردوگاه","cost":"چوب و سنگ"},
				{"name":"ساخت قمقمه","detail":"ظرف حمل آب","cost":"چرم و الیاف"},
				{"name":"ساخت چوب ماهیگیری","detail":"ابزار صید ماهی","cost":"۳ چوب، ۲ الیاف"},
				{"name":"پخت ماهی","detail":"تبدیل ماهی خام به دو وعده غذا","cost":"ماهی + چوب"},
				{"name":"ساخت شمشیر آهنی","detail":"سلاح قدرتمندتر برای جنگ","cost":"۲ سنگ آهن، چوب و الیاف"},
				{"name":"ساخت زره آهنی","detail":"افزایش مقاومت نیروها","cost":"۴ سنگ آهن و ۲ پوست"}
			]
		"مدیریت":
			return [
				{"name":"نمای کلی قلمرو", "detail":"جمعیت، منابع و تولید", "cost":"اطلاعات"},
				{"name":"مالیات و محبوبیت", "detail":"تنظیم مالیات و رضایت مردم", "cost":"در حال توسعه"},
				{"name":"اولویت کشاورزان", "detail":"تغییر اولویت تولید گندم", "cost":"۰ تا ۳"},
				{"name":"اولویت چوب‌بُرها", "detail":"تغییر اولویت تولید چوب", "cost":"۰ تا ۳"},
				{"name":"اولویت سنگ‌بُرها", "detail":"تغییر اولویت استخراج سنگ", "cost":"۰ تا ۳"},
				{"name":"اولویت آسیابان‌ها", "detail":"تغییر اولویت تبدیل گندم به آرد", "cost":"۰ تا ۳"},
				{"name":"اولویت نانواها", "detail":"تغییر اولویت تولید نان", "cost":"۰ تا ۳"},
				{"name":"تغییر نرخ مالیات", "detail":"افزایش مالیات از ۰ تا ۵", "cost":"رضایت مردم را کاهش می‌دهد"},
				{"name":"فعال‌سازی تجارت دریایی", "detail":"هر ۳۰ ثانیه مبادله خودکار با کشتی", "cost":"۲ غذا ← ۸ طلا"},
				{"name":"توقف تجارت دریایی", "detail":"توقف مسیر تجاری فعال", "cost":"اقدام فوری"},
				{"name":"آرایش خطی", "detail":"صف‌آرایی نیروهای پیاده و سواره", "cost":"فرمان نظامی"},
				{"name":"آرایش دفاعی", "detail":"استقرار نیروها پیرامون مرکز قلمرو", "cost":"فرمان نظامی"},
				{"name":"گشت پیرامون قلعه", "detail":"بازگشت نیروها به گشت خودکار", "cost":"فرمان نظامی"},
				{"name":"تجمع نیروها", "detail":"فراخواندن سربازان به مرکز فرماندهی", "cost":"فرمان نظامی"},
				{"name":"دفع یورش دشمن", "detail":"آزمون دفاع قلمرو بر اساس ارتش و استحکامات", "cost":"آمادگی نظامی"},
				{"name":"ذخیره و بارگذاری", "detail":"ذخیره وضعیت فعلی بازی", "cost":"اقدام فوری"},
				{"name":"تنظیمات", "detail":"تنظیم زوم دوربین", "cost":"اقدام فوری"}
			]
	return []

func _build_catalog_panel() -> void:
	catalog_panel = PanelContainer.new()
	var viewport_size := get_viewport().get_visible_rect().size
	catalog_panel.position = Vector2(12, 72)
	catalog_panel.size = Vector2(maxf(260.0, viewport_size.x - 24.0), maxf(190.0, viewport_size.y - 158.0))
	catalog_panel.custom_minimum_size = Vector2(260, 190)
	catalog_panel.anchor_right = 0.0
	catalog_panel.anchor_bottom = 0.0
	catalog_panel.add_theme_stylebox_override("panel", _ui_panel_style())
	main_layer.add_child(catalog_panel)
	var outer := VBoxContainer.new()
	outer.add_theme_constant_override("separation", 7)
	catalog_panel.add_child(outer)
	catalog_title = Label.new()
	catalog_title.add_theme_color_override("font_color", Color(0.96, 0.79, 0.40))
	catalog_title.add_theme_font_size_override("font_size", 20)
	outer.add_child(catalog_title)
	var hint := Label.new()
	hint.text = "دفتر فرمانروا  •  انتخاب دسته و سپس انتخاب فرمان"
	hint.add_theme_color_override("font_color", Color(0.82, 0.75, 0.60))
	hint.add_theme_font_size_override("font_size", 12)
	outer.add_child(hint)
	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	outer.add_child(scroll)
	catalog_body = VBoxContainer.new()
	catalog_body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	catalog_body.add_theme_constant_override("separation", 5)
	scroll.add_child(catalog_body)
	build_action_button = Button.new()
	build_action_button.text = "انتخاب محل ساخت روی نقشه"
	_style_button(build_action_button)
	build_action_button.pressed.connect(_begin_building_placement)
	outer.add_child(build_action_button)
	catalog_status = Label.new()
	catalog_status.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	catalog_status.add_theme_color_override("font_color", Color(0.96, 0.83, 0.56))
	outer.add_child(catalog_status)
	var close := Button.new()
	close.text = "بستن دفتر"
	_style_button(close)
	close.pressed.connect(_cancel_building_placement)
	outer.add_child(close)
	catalog_panel.visible = false

func _open_catalog(tab: String) -> void:
	active_catalog = tab
	build_panel = catalog_panel
	settings_panel.visible = false
	catalog_panel.visible = true
	_refresh_catalog()

func _catalog_building_asset(item_name: String) -> String:
	var paths := {
		"قلعه و دژ": "building_castle_green.gltf",
		"خانه": "building_home_A_green.gltf",
		"کلبه چوب‌بُر": "building_lumbermill_green.gltf",
		"بازار": "building_market_green.gltf",
		"آسیاب": "building_windmill_green.gltf",
		"پادگان": "building_barracks_green.gltf",
		"کارگاه آهنگری": "building_blacksmith_green.gltf",
		"میدان تیراندازی": "building_archeryrange_green.gltf"
	}
	if paths.has(item_name):
		return KAYKIT + "buildings/green/" + str(paths[item_name])
	return ""

func _make_catalog_preview(item_name: String) -> SubViewportContainer:
	var holder := SubViewportContainer.new()
	holder.custom_minimum_size = Vector2(92, 68)
	holder.stretch = true
	var preview := SubViewport.new()
	preview.size = Vector2i(128, 96)
	preview.own_world_3d = true
	preview.transparent_bg = false
	preview.render_target_update_mode = SubViewport.UPDATE_ONCE
	holder.add_child(preview)
	var world := Node3D.new()
	preview.add_child(world)
	var model_path := _catalog_building_asset(item_name)
	var packed := load(model_path) as PackedScene if not model_path.is_empty() else null
	if packed != null:
		var model := packed.instantiate() as Node3D
		if model != null:
			model.scale = Vector3.ONE * 1.45
			world.add_child(model)
	else:
		var body := MeshInstance3D.new()
		var body_mesh := BoxMesh.new()
		body_mesh.size = Vector3(3.4, 2.0, 3.0)
		body.mesh = body_mesh
		body.position.y = 1.0
		body.material_override = _mat(Color(0.58, 0.43, 0.27))
		world.add_child(body)
		var roof := MeshInstance3D.new()
		var roof_mesh := PrismMesh.new()
		roof_mesh.size = Vector3(4.0, 1.5, 3.6)
		roof.mesh = roof_mesh
		roof.position.y = 2.65
		roof.material_override = _mat(Color(0.30, 0.18, 0.12))
		world.add_child(roof)
	var floor := MeshInstance3D.new()
	var floor_mesh := PlaneMesh.new()
	floor_mesh.size = Vector2(7.0, 7.0)
	floor.mesh = floor_mesh
	floor.position.y = -0.08
	floor.material_override = _mat(Color(0.25, 0.34, 0.20))
	world.add_child(floor)
	var light := DirectionalLight3D.new()
	light.rotation_degrees = Vector3(-48, -32, 0)
	light.light_energy = 1.2
	world.add_child(light)
	var cam := Camera3D.new()
	cam.projection = Camera3D.PROJECTION_ORTHOGONAL
	cam.size = 7.2
	cam.position = Vector3(7.0, 5.8, 7.0)
	cam.look_at(Vector3(0, 1.0, 0), Vector3.UP)
	world.add_child(cam)
	cam.current = true
	return holder

func _refresh_catalog() -> void:
	if catalog_body == null:
		return
	for child in catalog_body.get_children():
		child.queue_free()
	catalog_title.text = "دفتر فرمانروا  |  " + active_catalog
	build_action_button.visible = active_catalog == "ساختمان‌ها"
	for item in _catalog_items(active_catalog):
		var row := PanelContainer.new()
		row.add_theme_stylebox_override("panel", _ui_button_style())
		catalog_body.add_child(row)
		var line := HBoxContainer.new()
		row.add_child(line)
		if active_catalog == "ساختمان‌ها":
			line.add_child(_make_catalog_preview(str(item.name)))
		var info := VBoxContainer.new()
		info.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		line.add_child(info)
		var name_label := Label.new()
		name_label.text = str(item.name)
		name_label.add_theme_color_override("font_color", Color(0.98, 0.88, 0.66))
		name_label.add_theme_font_size_override("font_size", 15)
		info.add_child(name_label)
		var detail := Label.new()
		detail.text = str(item.detail) + "  |  " + str(item.cost)
		detail.add_theme_color_override("font_color", Color(0.78, 0.74, 0.65))
		detail.add_theme_font_size_override("font_size", 11)
		info.add_child(detail)
		var choose := Button.new()
		choose.text = "انتخاب"
		choose.custom_minimum_size = Vector2(72, 38)
		_style_button(choose)
		choose.pressed.connect(_on_catalog_item_pressed.bind(item))
		line.add_child(choose)
	catalog_status.text = "فرمان انتخاب‌شده: " + str(selected_catalog_item.get("name", "هیچ‌کدام"))

func _on_catalog_item_pressed(item: Dictionary) -> void:
	if audio_manager != null:
		audio_manager.play_sfx("ui")
	selected_catalog_item = item
	var item_name := str(item.get("name", ""))
	var message := item_name + ": "
	if active_catalog == "بقا و داستان":
		catalog_status.text = _handle_survival_catalog_action(item_name)
		_refresh_survival_hud()
		return
	if active_catalog == "ساختمان‌ها":
		selected_building = item_name
		message += "برای ساخت، دکمهٔ «ساخت ساختمان انتخاب‌شده» را بزنید."
		catalog_status.text = message
		return
	match item_name:
		"جمع‌آوری چوب":
			simulation.gather_wood(10)
			message += "۱۰ چوب به انبار افزوده شد."
		"فروش چوب":
			message += "معامله انجام شد." if simulation.trade_wood_for_gold() else "چوب کافی نیست."
		"فروش غذا":
			message += "معامله انجام شد." if simulation.trade_food_for_gold() else "غذای کافی نیست."
		"ساخت مزرعه", "مزرعه":
			message += "مزرعه ثبت شد." if simulation.build_farm() else "منابع کافی نیست."
		"خرید گوسفند", "گوسفند":
			message += "گوسفند به دامداری اضافه شد." if simulation.buy_sheep() else "طلا یا غذا کافی نیست."
		"ساخت کشتی", "کشتی تجاری":
			message += "کشتی تجاری به ناوگان اضافه شد." if simulation.build_ship() else "برای ساخت کشتی به بندر و منابع کافی نیاز دارید."
		"کشتی ماهیگیری", "کشتی جنگی":
			var ship_kind := "ماهیگیری" if item_name == "کشتی ماهیگیری" else "جنگی"
			if simulation.build_special_ship(ship_kind):
				message += "کشتی %s ساخته شد و به ناوگان پیوست." % ship_kind
			else:
				message += "برای ساخت این کشتی به بندر و منابع کافی نیاز دارید."
		"سوار کردن مسافر":
			message += "مسافر سوار شد." if simulation.board_passenger() else "کشتی یا ظرفیت آزاد وجود ندارد."
		"پیاده کردن مسافر":
			message += "مسافر پیاده شد." if simulation.disembark_passenger() else "مسافری در کشتی نیست."
		"ذخیره و بارگذاری":
			_on_save_pressed()
			message += "درخواست ذخیره اجرا شد."
		"تنظیمات":
			_toggle_settings_panel()
			message += "پنل تنظیمات باز شد."
		"شهروند", "دهقان", "چوب‌بُر", "سنگ‌بُر", "معدن‌کار", "کشاورز", "آسیابان", "نانوا", "آهنگر", "تاجر", "کشیش", "ملوان":
			if simulation.hire_worker(item_name):
				_spawn_hired_unit(item_name, false)
				message += "استخدام شد و جمعیت افزایش یافت."
			else:
				message += "غذا یا ظرفیت/شرایط استخدام کافی نیست."
		"نیزه‌دار", "کماندار", "کماندار پولادی", "شمشیرزن", "گرزدار", "نیزه‌دار عرب", "کماندار عرب", "سواره‌نظام", "شوالیه", "مهندس محاصره", "آتش‌انداز", "فرمانده":
			if simulation.recruit_unit(item_name):
				_spawn_hired_unit(item_name, true)
				message += "نیرو جذب شد و هزینه از خزانه پرداخت شد."
			else:
				message += "پادگان یا منابع کافی برای جذب این نیرو وجود ندارد."
		"گوسفند", "گاو", "خوک", "اسب", "مرغ":
			if simulation.buy_animal(item_name):
				_spawn_catalog_animal(item_name)
				message += "به دامداری اضافه شد."
			else:
				message += "طلا یا غذا کافی نیست."
		"اولویت کشاورزان", "اولویت چوب‌بُرها", "اولویت سنگ‌بُرها", "اولویت آسیابان‌ها", "اولویت نانواها":
			var priority_role: String = str({"اولویت کشاورزان":"کشاورز","اولویت چوب‌بُرها":"چوب‌بُر","اولویت سنگ‌بُرها":"سنگ‌بُر","اولویت آسیابان‌ها":"آسیابان","اولویت نانواها":"نانوا"}.get(item_name, ""))
			var next_priority := (int(simulation.worker_priority.get(priority_role,1)) + 1) % 4
			simulation.set_worker_priority(priority_role,next_priority)
			message += "اولویت %s روی %d تنظیم شد." % [priority_role,next_priority]
		"تغییر نرخ مالیات":
			var next_tax: int = (int(simulation.tax_rate) + 1) % 6
			simulation.set_tax_rate(next_tax)
			message += "نرخ مالیات اکنون %d از ۵ است." % next_tax
		"فعال‌سازی تجارت دریایی":
			message += "مسیر تجاری فعال شد." if simulation.set_trade_route_active(true) else "برای تجارت دریایی به بندر و کشتی نیاز دارید."
		"توقف تجارت دریایی":
			simulation.set_trade_route_active(false)
			message += "مسیر تجاری متوقف شد."
		"دفع یورش دشمن":
			message += _start_raid_battle()
		"نمای کلی قلمرو":
			message += "جمعیت: %d | مزرعه: %d | گوسفند: %d | گاو: %d | کشتی: %d" % [unit_nodes.size(), simulation.farms, simulation.sheep, simulation.cows, simulation.ships]
		"شکار حیوان نزدیک":
			message += _hunt_nearest_wildlife()
		"آرایش خطی", "آرایش دفاعی", "گشت پیرامون قلعه", "تجمع نیروها":
			var order_map := {"آرایش خطی":"آرایش خطی", "آرایش دفاعی":"آرایش دفاعی", "گشت پیرامون قلعه":"گشت", "تجمع نیروها":"تجمع نیروها"}
			message += _apply_army_order(str(order_map[item_name]))
		"شکار گوزن", "شکار خرگوش", "شکار گراز وحشی":
			var species: String = str({"شکار گوزن":"گوزن","شکار خرگوش":"خرگوش","شکار گراز وحشی":"گراز وحشی"}[item_name])
			var result: Dictionary = kingdom_systems.hunt(species)
			message += str(result.get("message", ""))
		"ساخت ابزار", "ساخت سلاح", "ساخت زره":
			var equipment: String = str({"ساخت ابزار":"ابزار","ساخت سلاح":"سلاح","ساخت زره":"زره"}[item_name])
			var craft_result: Dictionary = kingdom_systems.craft_equipment(equipment)
			message += str(craft_result.get("message", ""))
		"هدیه به اتحاد شمال", "تجارت با امارت ساحلی", "پیمان با قبیله کوهستان":
			var faction: String = str({"هدیه به اتحاد شمال":"اتحاد شمال","تجارت با امارت ساحلی":"امارت ساحلی","پیمان با قبیله کوهستان":"قبیله کوهستان"}[item_name])
			var action: String = str({"هدیه به اتحاد شمال":"هدیه","تجارت با امارت ساحلی":"تجارت","پیمان با قبیله کوهستان":"پیمان"}[item_name])
			var diplomacy_result: Dictionary = kingdom_systems.negotiate(faction, action)
			message += str(diplomacy_result.get("message", ""))
		"اکتشاف جزیره زمرد", "اکتشاف دشت‌های دوردست", "اکتشاف سواحل جنوبی":
			var region: String = str({"اکتشاف جزیره زمرد":"جزیره زمرد","اکتشاف دشت‌های دوردست":"دشت‌های دوردست","اکتشاف سواحل جنوبی":"سواحل جنوبی"}[item_name])
			var explore_result: Dictionary = kingdom_systems.explore(region)
			message += str(explore_result.get("message", ""))
			if bool(explore_result.get("ok", false)) and farm_system != null:
				if farm_system.set_ship_destination(region):
					message += " ناوگان به‌سوی منطقهٔ تازه‌کشف‌شده حرکت کرد."
		"دریافت پاداش شکارچی ماهر", "دریافت پاداش بازرگان جوان", "دریافت پاداش کاوشگر":
			var quest := item_name.replace("دریافت پاداش ", "")
			var quest_result: Dictionary = kingdom_systems.claim_quest(quest)
			message += str(quest_result.get("message", ""))
		_:
			message += "در فهرست شاهنشاه ثبت شد؛ عملکرد کامل این مورد هنوز باید توسعه یابد."
	catalog_status.text = message
	_refresh_hud()

func _start_raid_battle() -> String:
	if battle_active:
		return "نبرد جاری است؛ نیروها درگیر هستند."
	if simulation.raid_cooldown_days > 0:
		return "نیروهای دیده‌بانی گزارش می‌دهند که هنوز %d روز تا امکان یورش بعدی باقی مانده است." % simulation.raid_cooldown_days
	battle_active = true
	battle_wave += 1
	var enemy_count := mini(4 + battle_wave, 8)
	for i in range(enemy_count):
		var pos := Vector3(30.0 + float(i % 3) * 1.8, 0.08, -26.0 + float(i / 3) * 1.8)
		var enemy := _make_rigged_unit("enemy", pos)
		if enemy == null:
			enemy = _make_raider(pos, i)
		enemy.name = "مهاجم زره‌پوش"
		enemy.set_meta("is_soldier", false)
		enemy.set_meta("is_enemy", true)
		enemy.set_meta("health", 78.0 + float(battle_wave) * 9.0 + float(i % 3) * 12.0)
		enemy.set_meta("attack_clock", 0.0)
		unit_nodes.append(enemy)
		unit_targets.append(pos)
		unit_speeds.append(0.78 if i % 3 == 2 else 0.88)
		unit_legs.append([])
		var enemy_player := _find_animation_player(enemy)
		unit_animation_players.append(enemy_player)
		if enemy_player != null:
			_play_unit_animation(enemy_player, false)
	combat_message = "موج %d: %d مهاجم وارد قلمرو شدند!" % [battle_wave, enemy_count]
	return combat_message

func _process_combat(delta: float) -> void:
	if not battle_active:
		return
	var enemies_alive := 0
	var enemy_indices: Array[int] = []
	var friendly_indices: Array[int] = []
	for i in range(unit_nodes.size()):
		var actor := unit_nodes[i]
		if not is_instance_valid(actor) or bool(actor.get_meta("dead", false)):
			continue
		if bool(actor.get_meta("is_enemy", false)):
			enemies_alive += 1
			enemy_indices.append(i)
		elif bool(actor.get_meta("is_soldier", false)):
			friendly_indices.append(i)
	for enemy_index in enemy_indices:
		var enemy := unit_nodes[enemy_index]
		var target_index := -1
		var best_distance := INF
		for friendly_index in friendly_indices:
			var candidate := unit_nodes[friendly_index]
			if not is_instance_valid(candidate) or bool(candidate.get_meta("dead", false)):
				continue
			var distance := enemy.position.distance_to(candidate.position)
			if distance < best_distance:
				best_distance = distance
				target_index = friendly_index
		if target_index < 0:
			continue
		var target := unit_nodes[target_index]
		var direction := target.position - enemy.position
		direction.y = 0.0
		if best_distance > 1.55:
			unit_targets[enemy_index] = target.position
		else:
			var cooldown := float(enemy.get_meta("attack_clock", 0.0)) - delta
			if cooldown <= 0.0:
				var incoming_damage := 12.0
				if survival_campaign != null and int(survival_campaign.inventory.get("iron_armor",0)) > 0:
					incoming_damage *= 0.68
				target.set_meta("health", float(target.get_meta("health",100.0)) - incoming_damage)
				if survival_campaign != null:
					survival_campaign.apply_combat_damage(incoming_damage)
				_play_unit_animation(_find_animation_player(enemy), false, "attack")
				_play_unit_animation(_find_animation_player(target), false, "hit")
				enemy.set_meta("attack_clock", 1.15)
				if float(target.get_meta("health",0.0)) <= 0.0:
					target.set_meta("dead", true)
					_play_unit_animation(_find_animation_player(target), false, "death")
			else:
				enemy.set_meta("attack_clock", cooldown)
	for friendly_index in friendly_indices:
		var soldier := unit_nodes[friendly_index]
		if not is_instance_valid(soldier) or bool(soldier.get_meta("dead", false)):
			continue
		var nearest_index := -1
		var nearest_distance := INF
		for enemy_index in enemy_indices:
			var enemy := unit_nodes[enemy_index]
			if not is_instance_valid(enemy) or bool(enemy.get_meta("dead", false)):
				continue
			var distance := soldier.position.distance_to(enemy.position)
			if distance < nearest_distance:
				nearest_distance = distance
				nearest_index = enemy_index
		if nearest_index < 0:
			continue
		var target_enemy := unit_nodes[nearest_index]
		var attack_range := float(soldier.get_meta("attack_range",1.65))
		var has_bow := survival_campaign != null and int(survival_campaign.inventory.get("simple_bow",0)) > 0 and int(survival_campaign.inventory.get("arrows",0)) > 0
		var has_spear := survival_campaign != null and int(survival_campaign.inventory.get("hunting_spear",0)) > 0
		if has_bow:
			attack_range = maxf(attack_range,5.5)
		elif has_spear:
			attack_range = maxf(attack_range,2.4)
		if nearest_distance > attack_range:
			unit_targets[friendly_index] = target_enemy.position
		else:
			var cooldown := float(soldier.get_meta("attack_clock",0.0)) - delta
			if cooldown <= 0.0:
				var damage := float(soldier.get_meta("attack_damage",22.0))
				if survival_campaign != null and (survival_campaign.hunger < 25.0 or survival_campaign.thirst < 25.0):
					damage *= 0.78
				if survival_campaign != null and survival_campaign.stamina < 20.0:
					damage *= 0.88
				if survival_campaign != null:
					if int(survival_campaign.inventory.get("iron_sword",0)) > 0:
						damage += 12.0
					elif has_spear:
						damage += 5.0
					if has_bow:
						damage += 3.0
						survival_campaign.inventory["arrows"] = maxi(0,int(survival_campaign.inventory.get("arrows",0))-1)
				target_enemy.set_meta("health",float(target_enemy.get_meta("health",65.0)) - damage)
				_play_unit_animation(_find_animation_player(soldier), false, "attack")
				_play_unit_animation(_find_animation_player(target_enemy), false, "hit")
				soldier.set_meta("attack_clock",0.95 if attack_range > 2.0 else 0.85)
				if float(target_enemy.get_meta("health",0.0)) <= 0.0:
					target_enemy.set_meta("dead",true)
					_play_unit_animation(_find_animation_player(target_enemy), false, "death")
				if friendly_index < unit_legs.size() and unit_legs[friendly_index].size() >= 4:
					unit_legs[friendly_index][3].rotation.x = -0.85 if attack_range > 2.0 else -1.15
			else:
				soldier.set_meta("attack_clock",cooldown)
	var living_defenders := 0
	for friendly_index in friendly_indices:
		var defender := unit_nodes[friendly_index]
		if is_instance_valid(defender) and not bool(defender.get_meta("dead", false)):
			living_defenders += 1
	if enemies_alive == 0 or living_defenders == 0:
		battle_active = false
		if enemies_alive == 0:
			if audio_manager != null:
				audio_manager.play_music("exploration")
				audio_manager.play_sfx("victory")
			var result: Dictionary = simulation.resolve_battle_result(true, 6 + battle_wave * 2)
			combat_message = "موج دشمن دفع شد؛ %s" % str(result.get("message",""))
			if active_encounter_index >= 0:
				var sites: Array = world_generator.get("encounter_sites")
				var cleared_site: Dictionary = {}
				if active_encounter_index < sites.size():
					cleared_site = sites[active_encounter_index]
					cleared_site["cleared"] = true
					sites[active_encounter_index] = cleared_site
					combat_message += " | اردوگاه %s پاکسازی شد." % str(cleared_site.get("name",""))
				active_encounter_index = -1
				if survival_campaign != null and not cleared_site.is_empty():
					survival_campaign.record_encounter_cleared(str(cleared_site.get("name","")),bool(cleared_site.get("boss",false)))
					survival_campaign.story_event.emit(combat_message)
		else:
			if audio_manager != null:
				audio_manager.play_music("exploration")
				audio_manager.play_sfx("defeat")
			var defeat_result: Dictionary = simulation.resolve_battle_result(false, 30 + battle_wave * 5)
			combat_message = "نیروهای مدافع شکست خوردند؛ %s" % str(defeat_result.get("message",""))
			if active_encounter_index >= 0:
				var sites: Array = world_generator.get("encounter_sites")
				if active_encounter_index < sites.size():
					var failed_site: Dictionary = sites[active_encounter_index]
					failed_site["triggered"] = false
					sites[active_encounter_index] = failed_site
				active_encounter_index = -1
		if catalog_status != null:
			catalog_status.text = combat_message
	_refresh_hud()

func _spawn_hired_unit(role: String, soldier: bool) -> void:
	var index := unit_nodes.size()
	var pos := camera_pivot + Vector3(4.0 + float(index % 5) * 1.5, 0.08, 4.0 + float(index / 5) * 1.5)
	pos.y = float(world_generator.call("get_height_at", pos.x, pos.z)) + 0.08
	var unit := _make_recruited_unit(role, pos)
	unit.set_meta("is_soldier", soldier)
	unit.set_meta("is_enemy", false)
	unit.set_meta("health", 145.0 if role in ["سواره‌نظام","شوالیه"] else (125.0 if role == "فرمانده" else 100.0))
	unit.set_meta("attack_clock", 0.0)
	unit.set_meta("attack_range", 7.0 if role in ["کماندار","کماندار پولادی","کماندار عرب"] else (2.5 if role in ["سواره‌نظام","شوالیه"] else 1.8))
	unit.set_meta("attack_damage", 18.0 if role in ["کماندار","کماندار پولادی","کماندار عرب"] else (30.0 if role in ["سواره‌نظام","شوالیه"] else (26.0 if role == "فرمانده" else 22.0)))
	unit.set_meta("unit_role", role)
	unit.name = role
	unit.set_meta("work_cycle", 0)
	unit.set_meta("manual_order", soldier)
	unit.set_meta("army_order", "گشت")
	unit.set_meta("patrol_slot", index % 8)
	unit.set_meta("patrol_cycle", 0)
	unit_nodes.append(unit)
	_add_unit_pick_area(unit)
	unit_targets.append(pos if soldier else _next_unit_waypoint(index))
	unit_speeds.append(1.05 if role in ["سواره‌نظام","شوالیه"] else (0.72 if soldier else 0.5))
	unit_legs.append(_make_limb_animation_rig(unit))
	var recruited_player := _find_animation_player(unit)
	unit_animation_players.append(recruited_player)
	if recruited_player != null:
		_play_unit_animation(recruited_player, false)

func _load_shared_rig_animations() -> void:
	if not _shared_rig_animations.is_empty():
		return
	var animation_files := [
		"Rig_Medium_CombatMelee.glb",
		"Rig_Medium_CombatRanged.glb",
		"Rig_Medium_General.glb",
		"Rig_Medium_MovementBasic.glb",
		"Rig_Medium_MovementAdvanced.glb"
	]
	for file_name in animation_files:
		var packed := load("res://assets/character_animations/" + file_name) as PackedScene
		if packed == null:
			push_warning("Animation library could not be loaded: " + file_name)
			continue
		var source_root := packed.instantiate()
		var source_player := _find_animation_player(source_root)
		if source_player != null:
			for animation_name in source_player.get_animation_list():
				if String(animation_name) == "RESET":
					continue
				_shared_rig_animations[String(animation_name)] = source_player.get_animation(animation_name).duplicate(true)
		source_root.free()

func _attach_shared_rig_animations(model: Node3D) -> void:
	# Some KayKit character GLBs omit their own AnimationPlayer or expose a
	# different node path for the same Rig_Medium skeleton. Create a player
	# when needed and retarget shared clips to the actual skeleton path.
	var player := _find_animation_player(model)
	if player == null:
		player = AnimationPlayer.new()
		player.name = "AnimationPlayer"
		model.add_child(player)
		player.root_node = NodePath("..")
	_load_shared_rig_animations()
	if _shared_rig_animations.is_empty():
		return
	var animation_root := player.get_node_or_null(player.root_node)
	if animation_root == null:
		animation_root = model
	var skeleton := _find_skeleton(model)
	var library := AnimationLibrary.new()
	for animation_name in _shared_rig_animations:
		var animation: Animation = _shared_rig_animations[animation_name].duplicate(true)
		_retarget_shared_animation(animation, animation_root, skeleton)
		library.add_animation(String(animation_name), animation)
	if player.has_animation_library("battle"):
		player.remove_animation_library("battle")
	player.add_animation_library("battle", library)
	model.set_meta("shared_combat_animations", true)

func _find_skeleton(node: Node) -> Skeleton3D:
	if node is Skeleton3D:
		return node as Skeleton3D
	for child in node.get_children():
		var found := _find_skeleton(child)
		if found != null:
			return found
	return null

func _retarget_shared_animation(animation: Animation, animation_root: Node, skeleton: Skeleton3D) -> void:
	if skeleton == null:
		return
	var target_skeleton_path := animation_root.get_path_to(skeleton)
	# Bone tracks use paths such as Rig_Medium/Skeleton3D:upperarm.r.
	# Resolve them against the destination model rather than assuming every
	# character GLB has the exact same imported hierarchy.
	for track_index in range(animation.get_track_count() - 1, -1, -1):
		var track_path := animation.track_get_path(track_index)
		var path_text := str(track_path)
		var separator := path_text.find(":")
		if separator < 0:
			continue
		var node_path_text := path_text.substr(0, separator)
		var bone_name := path_text.substr(separator + 1)
		var resolved_node := animation_root.get_node_or_null(NodePath(node_path_text))
		if resolved_node is Skeleton3D and (resolved_node as Skeleton3D).find_bone(bone_name) >= 0:
			continue
		if skeleton.find_bone(bone_name) >= 0:
			animation.track_set_path(track_index, NodePath(str(target_skeleton_path) + ":" + bone_name))
		else:
			# An absent optional bone should not invalidate the entire clip.
			animation.remove_track(track_index)

func _make_rigged_unit(kind: String, pos: Vector3) -> Node3D:
	var model_file := "Knight.glb"
	match kind:
		"enemy":
			model_file = "Barbarian.glb"
		"archer":
			model_file = "Rogue.glb"
		"scout":
			model_file = "Rogue_Hooded.glb"
		"mage":
			model_file = "Mage.glb"
		"commander":
			model_file = "Knight.glb"
	var model := _add_asset(ADVENTURERS + model_file, pos, 0.95)
	if model == null:
		return null
	_attach_shared_rig_animations(model)
	model.set_meta("rigged_character", true)
	return model

func _make_recruited_unit(role: String, pos: Vector3) -> Node3D:
	if role in ["سواره‌نظام","شوالیه"]:
		return _make_cavalry_unit(pos, role == "شوالیه")
	var model_kind := "archer" if role in ["کماندار","کماندار پولادی","کماندار عرب"] else ("commander" if role == "فرمانده" else ("scout" if role in ["نیزه‌دار","نیزه‌دار عرب"] else ("mage" if role in ["آتش‌انداز","مهندس محاصره"] else "knight")))
	var unit := _make_rigged_unit(model_kind, pos)
	if unit == null:
		unit = _make_humanoid(pos, true)
	if role in ["کماندار","کماندار پولادی","کماندار عرب"]:
		var bow_color := Color(0.42,0.24,0.12) if role != "کماندار پولادی" else Color(0.55,0.58,0.62)
		var bow := TorusMesh.new()
		bow.inner_radius = 0.15
		bow.outer_radius = 0.19
		_add_raider_part(unit,bow,Vector3(0.40,1.30,0.12),bow_color,Vector3(0.72,1.45,0.45),Vector3(0,0,0.18))
		var quiver := BoxMesh.new()
		quiver.size = Vector3(0.16,0.48,0.13)
		_add_raider_part(unit,quiver,Vector3(-0.25,1.35,-0.19),Color(0.28,0.16,0.08),Vector3.ONE,Vector3(0,0,-0.15))
		for arrow_index in range(3):
			var arrow := CylinderMesh.new()
			arrow.top_radius = 0.012
			arrow.bottom_radius = 0.012
			arrow.height = 0.42
			_add_raider_part(unit,arrow,Vector3(-0.25 + float(arrow_index)*0.045,1.62,-0.18),Color(0.78,0.72,0.56),Vector3.ONE,Vector3(0,0,-0.12))
	elif role == "فرمانده":
		var crown := CylinderMesh.new()
		crown.top_radius = 0.16
		crown.bottom_radius = 0.21
		crown.height = 0.13
		_add_raider_part(unit,crown,Vector3(0,1.96,0),Color(0.82,0.61,0.19))
		var plume := SphereMesh.new()
		_add_raider_part(unit,plume,Vector3(0,2.13,-0.02),Color(0.62,0.08,0.08),Vector3(0.10,0.20,0.10))
		var mantle := BoxMesh.new()
		mantle.size = Vector3(0.62,0.72,0.10)
		_add_raider_part(unit,mantle,Vector3(0,1.20,-0.25),Color(0.52,0.06,0.08))
	return unit

func _make_cavalry_unit(pos: Vector3, elite: bool) -> Node3D:
	var root := Node3D.new()
	root.position = pos
	root.set_meta("unit_role", "شوالیه" if elite else "سواره‌نظام")
	add_child(root)
	var horse_scene := load("res://assets/farm_animals/Horse.fbx") as PackedScene
	var horse_player: AnimationPlayer
	if horse_scene != null:
		var horse := horse_scene.instantiate() as Node3D
		if horse != null:
			horse.name = "RiggedMount"
			horse.position = Vector3(0, 0.02, 0)
			horse.scale = Vector3(0.82, 0.82, 0.82)
			root.add_child(horse)
			horse_player = _find_animation_player(horse)
			if horse_player != null:
				root.set_meta("mount_animation_player", horse_player)
	else:
		push_warning("Rigged horse asset unavailable; cavalry mount fallback is active.")
		var horse_color := Color(0.30,0.16,0.09) if elite else Color(0.48,0.28,0.15)
		var body := CapsuleMesh.new()
		body.radius = 0.28
		body.height = 1.05
		_add_raider_part(root,body,Vector3(0,0.78,0),horse_color,Vector3(1.0,1.0,1.65),Vector3(0,0,PI/2))
		var head := SphereMesh.new()
		_add_raider_part(root,head,Vector3(0,1.45,0.62),horse_color,Vector3(0.18,0.25,0.30))
	var rider_scene := load(ADVENTURERS + "Knight.glb") as PackedScene
	if rider_scene != null:
		var rider := rider_scene.instantiate() as Node3D
		rider.name = "MountedKnight"
		rider.position = Vector3(0,0.98,-0.10)
		rider.scale = Vector3.ONE * 0.52
		root.add_child(rider)
		_attach_shared_rig_animations(rider)
		root.set_meta("rider_animation_player", _find_animation_player(rider))
	else:
		var rider_torso := CapsuleMesh.new()
		rider_torso.radius = 0.22
		rider_torso.height = 0.65
		_add_raider_part(root,rider_torso,Vector3(0,1.66,-0.04),Color(0.20,0.34,0.57))
	if elite:
		var plume := SphereMesh.new()
		_add_raider_part(root,plume,Vector3(0,2.38,-0.04),Color(0.58,0.05,0.07),Vector3(0.09,0.19,0.09))
	if horse_player != null:
		_play_mount_animation(horse_player, false)
	return root

func _play_mount_animation(player: Variant, moving: bool) -> void:
	if player == null or not is_instance_valid(player) or not player is AnimationPlayer:
		return
	var candidates := ["gallop", "run", "trot", "walk"] if moving else ["idle", "stand", "breath"]
	for clip in candidates:
		for animation_name in player.get_animation_list():
			if String(animation_name).to_lower().contains(clip):
				if not player.is_playing() or player.current_animation != String(animation_name):
					player.play(String(animation_name))
				return


func _spawn_catalog_animal(_kind: String) -> void:
	_sync_livestock_visuals()

func _sync_livestock_visuals() -> void:
	if farm_system == null or simulation == null:
		return
	if farm_system.has_method("sync_livestock"):
		farm_system.sync_livestock(simulation.animals)
	if farm_system.has_method("sync_fleet"):
		farm_system.sync_fleet(simulation.ships)


func _build_settings_panel() -> void:
	settings_panel = PanelContainer.new()
	settings_panel.position = Vector2(12, 116)
	settings_panel.custom_minimum_size = Vector2(280, 150)
	settings_panel.add_theme_stylebox_override("panel", _ui_panel_style())
	main_layer.add_child(settings_panel)
	var v := VBoxContainer.new()
	settings_panel.add_child(v)
	var heading := Label.new()
	heading.text = "تنظیمات فرمانروا"
	heading.add_theme_color_override("font_color", Color(0.96, 0.79, 0.40))
	heading.add_theme_font_size_override("font_size", 18)
	v.add_child(heading)
	var zoom_hint := Label.new()
	zoom_hint.text = "زوم و بازگشت: دو انگشت را روی صفحه باز یا جمع کن."
	zoom_hint.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	v.add_child(zoom_hint)
	var pan_hint := Label.new()
	pan_hint.text = "حرکت نقشه: با یک انگشت صفحه را بکش."
	v.add_child(pan_hint)
	var close := Button.new()
	close.text = "بستن"
	_style_button(close)
	close.pressed.connect(func(): settings_panel.visible = false)
	v.add_child(close)
	settings_panel.visible = false

func _toggle_build_panel() -> void:
	_open_catalog("ساختمان‌ها")

func _toggle_settings_panel() -> void:
	settings_panel.visible = not settings_panel.visible
	catalog_panel.visible = false

func _select_building(item: String) -> void:
	selected_building = item

func _cancel_building_placement() -> void:
	catalog_panel.visible = false
	placement_mode = false
	if placement_preview != null:
		placement_preview.queue_free()
		placement_preview = null

func _begin_building_placement() -> void:
	if not SettlementSimulation.BUILDING_COSTS.has(selected_building):
		catalog_status.text = "این سازه هنوز در فهرست ساخت قابل اجرا تعریف نشده است."
		return
	placement_mode = true
	if placement_preview != null:
		placement_preview.queue_free()
	var marker := BoxMesh.new()
	marker.size = Vector3(4.2,0.12,4.2)
	placement_preview = MeshInstance3D.new()
	placement_preview.mesh = marker
	var preview_material := StandardMaterial3D.new()
	preview_material.albedo_color = Color(0.25,0.9,0.35,0.38)
	preview_material.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	preview_material.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	placement_preview.material_override = preview_material
	placement_preview.position = Vector3(camera_pivot.x,0.08,camera_pivot.z)
	add_child(placement_preview)
	catalog_status.text = "حالت ساخت فعال است؛ محل مناسب را روی زمین لمس کنید. برای لغو، دکمهٔ بستن را بزنید."

func _build_selection_controls() -> void:
	var panel := PanelContainer.new()
	panel.position = Vector2(12, 166)
	panel.custom_minimum_size = Vector2(420, 58)
	panel.add_theme_stylebox_override("panel", _fantasy_dock_style())
	main_layer.add_child(panel)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 6)
	panel.add_child(row)
	group_select_button = Button.new()
	group_select_button.text = "چندانتخابی: خاموش"
	group_select_button.custom_minimum_size = Vector2(112, 40)
	_style_button(group_select_button)
	group_select_button.pressed.connect(_toggle_group_selection)
	row.add_child(group_select_button)
	select_all_button = Button.new()
	select_all_button.text = "همه سربازها"
	select_all_button.custom_minimum_size = Vector2(88, 40)
	_style_button(select_all_button)
	select_all_button.pressed.connect(_select_all_soldiers)
	row.add_child(select_all_button)
	var move_button := Button.new()
	move_button.text = "فرمان حرکت"
	move_button.custom_minimum_size = Vector2(82, 40)
	_style_button(move_button)
	move_button.pressed.connect(_begin_move_order)
	row.add_child(move_button)
	var clear_button := Button.new()
	clear_button.text = "لغو انتخاب"
	clear_button.custom_minimum_size = Vector2(82, 40)
	_style_button(clear_button)
	clear_button.pressed.connect(_clear_unit_selection)
	row.add_child(clear_button)
	selection_status_label = Label.new()
	selection_status_label.position = Vector2(14, 228)
	selection_status_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	selection_status_label.add_theme_color_override("font_color", Color(0.98, 0.88, 0.66))
	selection_status_label.add_theme_font_size_override("font_size", 13)
	main_layer.add_child(selection_status_label)
	_refresh_selection_status()

func _add_unit_pick_area(unit: Node3D) -> void:
	var area := Area3D.new()
	area.name = "UnitSelectionArea"
	area.position = Vector3(0.0, 0.95, 0.0)
	area.input_ray_pickable = true
	area.collision_layer = 2
	area.collision_mask = 0
	var shape_node := CollisionShape3D.new()
	var shape := SphereShape3D.new()
	shape.radius = 1.55
	shape_node.shape = shape
	area.add_child(shape_node)
	area.set_meta("selectable_unit", unit)
	unit.add_child(area)
	unit.set_meta("selection_ring", null)

func _toggle_group_selection() -> void:
	multi_select_mode = not multi_select_mode
	group_select_button.text = "چندانتخابی: روشن" if multi_select_mode else "چندانتخابی: خاموش"
	_refresh_selection_status()

func _select_all_soldiers() -> void:
	_clear_unit_selection()
	var previous_multi_select := multi_select_mode
	multi_select_mode = true
	for unit in unit_nodes:
		if is_instance_valid(unit) and bool(unit.get_meta("is_soldier", false)) and not bool(unit.get_meta("is_enemy", false)) and not bool(unit.get_meta("dead", false)):
			_select_unit(unit)
	multi_select_mode = previous_multi_select
	if group_select_button != null:
		group_select_button.text = "چندانتخابی: روشن" if multi_select_mode else "چندانتخابی: خاموش"
	if selected_units.is_empty():
		selection_status_label.text = "هیچ سرباز آماده‌ای برای انتخاب وجود ندارد."
	else:
		selection_status_label.text = "همهٔ %d سرباز آماده انتخاب شدند؛ مقصد را لمس کنید." % selected_units.size()

func _begin_move_order() -> void:
	if selected_units.is_empty():
		selection_status_label.text = "ابتدا یک یا چند سرباز را انتخاب کنید."
		return
	move_order_mode = true
	selection_status_label.text = "محل مقصد را روی زمین لمس کنید."

func _clear_unit_selection() -> void:
	for unit in selected_units:
		if is_instance_valid(unit):
			var ring := unit.get_meta("selection_ring") as MeshInstance3D
			if ring != null:
				ring.visible = false
	selected_units.clear()
	move_order_mode = false
	_refresh_selection_status()

func _select_unit(unit: Node3D) -> void:
	if not is_instance_valid(unit) or bool(unit.get_meta("dead", false)) or not bool(unit.get_meta("is_soldier", false)):
		return
	if not multi_select_mode:
		_clear_unit_selection()
	if selected_units.has(unit):
		if multi_select_mode:
			selected_units.erase(unit)
			var old_ring := unit.get_meta("selection_ring") as MeshInstance3D
			if old_ring != null:
				old_ring.visible = false
	else:
		selected_units.append(unit)
		var ring := unit.get_meta("selection_ring") as MeshInstance3D
		if ring == null:
			ring = MeshInstance3D.new()
			var torus := TorusMesh.new()
			torus.inner_radius = 0.62
			torus.outer_radius = 0.82
			ring.mesh = torus
			ring.position = Vector3(0.0, 0.035, 0.0)
			ring.material_override = _mat(Color(0.96, 0.73, 0.18))
			unit.add_child(ring)
			unit.set_meta("selection_ring", ring)
		else:
			ring.visible = true
	_refresh_selection_status()

func _refresh_selection_status() -> void:
	if selection_status_label == null:
		return
	var valid_count := 0
	var health_total := 0.0
	for unit in selected_units:
		if is_instance_valid(unit) and not bool(unit.get_meta("dead", false)):
			valid_count += 1
			health_total += clampf(float(unit.get_meta("health", 100.0)), 0.0, 100.0)
	var health_text := " | سلامت میانگین: %d%%" % int(round(health_total / float(valid_count))) if valid_count > 0 else ""
	var order_text := " | مقصد را لمس کنید" if move_order_mode else ""
	selection_status_label.text = "نیروهای انتخاب‌شده: %d%s%s" % [valid_count, health_text, order_text]

func _pick_unit_at(screen_position: Vector2) -> Node3D:
	# First use the physics hit area; it gives the most accurate selection.
	var ray_origin := camera.project_ray_origin(screen_position)
	var ray_direction := camera.project_ray_normal(screen_position)
	var query := PhysicsRayQueryParameters3D.create(ray_origin, ray_origin + ray_direction * 250.0)
	query.collision_mask = 2
	query.collide_with_areas = true
	query.collide_with_bodies = false
	var hit := get_world_3d().direct_space_state.intersect_ray(query)
	if not hit.is_empty():
		var collider := hit.get("collider") as Area3D
		if collider != null and collider.has_meta("selectable_unit"):
			var picked := collider.get_meta("selectable_unit") as Node3D
			if is_instance_valid(picked) and bool(picked.get_meta("is_soldier", false)) and not bool(picked.get_meta("is_enemy", false)):
				return picked

	# Touch screens often miss small 3D collision areas. Fall back to the
	# nearest visible friendly soldier in screen space, using a generous radius.
	var best_unit: Node3D = null
	var best_distance := 54.0
	for unit in unit_nodes:
		if not is_instance_valid(unit) or not unit.visible:
			continue
		if not bool(unit.get_meta("is_soldier", false)) or bool(unit.get_meta("is_enemy", false)) or bool(unit.get_meta("dead", false)):
			continue
		var anchor := unit.global_position + Vector3.UP * 1.0
		if camera.is_position_behind(anchor):
			continue
		var projected := camera.unproject_position(anchor)
		var screen_distance := projected.distance_to(screen_position)
		if screen_distance < best_distance:
			best_distance = screen_distance
			best_unit = unit
	return best_unit

func _issue_selected_move(screen_position: Vector2) -> bool:
	var destination: Variant = _screen_to_ground(screen_position)
	if destination == null:
		selection_status_label.text = "نقطهٔ مقصد روی زمین نیست."
		return false
	var target: Vector3 = destination
	# Validate every route before issuing any order so a disconnected island
	# or water tile cannot split the selected formation.
	for i in range(selected_units.size()):
		var unit := selected_units[i]
		if not is_instance_valid(unit) or bool(unit.get_meta("dead", false)):
			continue
		var route_offset := Vector3((float(i) - float(selected_units.size() - 1) * 0.5) * 1.8, 0.08, 0.0)
		var route: PackedVector3Array = world_generator.call("find_path", unit.position, target + route_offset)
		if route.is_empty():
			selection_status_label.text = "این مقصد مسیر زمینی پیوسته ندارد؛ برای عبور از آب از ناوگان استفاده کنید."
			return false
	for i in range(selected_units.size()):
		var unit := selected_units[i]
		if not is_instance_valid(unit) or bool(unit.get_meta("dead", false)):
			continue
		var offset := Vector3((float(i) - float(selected_units.size() - 1) * 0.5) * 1.8, 0.08, 0.0)
		var index := unit_nodes.find(unit)
		if index >= 0 and index < unit_targets.size():
			unit_targets[index] = target + offset
			unit.set_meta("manual_order", true)
			unit.set_meta("army_order", "فرمان دستی")
	move_order_mode = false
	selection_status_label.text = "فرمان حرکت برای %d نیرو صادر شد." % selected_units.size()
	return true

func _handle_world_tap(screen_position: Vector2) -> bool:
	if move_order_mode:
		return _issue_selected_move(screen_position)
	var picked := _pick_unit_at(screen_position)
	if picked != null:
		_select_unit(picked)
		return true
	return false

func _screen_to_ground(screen_position: Vector2) -> Variant:
	var origin := camera.project_ray_origin(screen_position)
	var direction := camera.project_ray_normal(screen_position)
	var query := PhysicsRayQueryParameters3D.create(origin, origin + direction * 500.0)
	query.collide_with_areas = false
	query.collide_with_bodies = true
	var hit := get_world_3d().direct_space_state.intersect_ray(query)
	if hit.is_empty():
		return null
	return hit.position

func _is_build_site_valid(pos: Vector3) -> bool:
	if absf(pos.x) > 100.0 or absf(pos.z) > 100.0 or pos.y < -0.2:
		return false
	if pos.distance_to(Vector3.ZERO) < 7.0:
		return false
	for existing in placed_building_positions:
		if Vector2(pos.x,pos.z).distance_to(Vector2(existing.x,existing.z)) < 5.0:
			return false
	return true

func _try_place_building_at(screen_position: Vector2) -> void:
	var hit: Variant = _screen_to_ground(screen_position)
	if hit == null:
		catalog_status.text = "محل انتخاب‌شده روی زمین نیست."
		return
	var pos: Vector3 = hit
	pos.x = snappedf(pos.x,2.0)
	pos.z = snappedf(pos.z,2.0)
	pos.y = float(world_generator.call("get_height_at", pos.x, pos.z))
	if not _is_build_site_valid(pos):
		catalog_status.text = "این محل برای ساخت مناسب نیست؛ از قلعه و ساختمان‌های دیگر فاصله بگیرید."
		return
	if not simulation.build_structure(selected_building):
		catalog_status.text = "منابع یا پیش‌نیازهای لازم برای ساخت کافی نیست."
		return
	build_count += 1
	var placed := _create_building_visual(selected_building,pos)
	if placed != null:
		placed_building_visuals.append(placed)
	placed_building_positions.append(pos)
	simulation.register_building_placement(selected_building,pos)
	if placement_preview != null:
		placement_preview.queue_free()
		placement_preview = null
	placement_mode = false
	catalog_status.text = selected_building + " در محل انتخاب‌شده ساخته شد و هزینه کسر شد."
	catalog_panel.visible = false
	_refresh_hud()


func _create_building_visual(building_name: String, pos: Vector3) -> Node3D:
	var asset_paths := {
		"خانه":KAYKIT+"buildings/green/building_home_A_green.gltf",
		"بازار":KAYKIT+"buildings/green/building_market_green.gltf",
		"آسیاب":KAYKIT+"buildings/green/building_windmill_green.gltf",
		"پادگان":KAYKIT+"buildings/green/building_barracks_green.gltf",
		"کارگاه آهنگری":KAYKIT+"buildings/green/building_blacksmith_green.gltf",
		"کلبه چوب‌بُر":KAYKIT+"buildings/green/building_lumbermill_green.gltf"
	}
	var placed: Node3D
	if asset_paths.has(building_name):
		placed = _add_asset(asset_paths[building_name],pos,1.8)
	if placed == null:
		var colors := {"مزرعه":Color(0.35,0.58,0.25),"برج نگهبانی":Color(0.60,0.58,0.53),"کلبه چوب‌بُر":Color(0.48,0.34,0.21),"دیوار و دروازه":Color(0.52,0.52,0.49),"معدن آهن":Color(0.31,0.33,0.37),"معدن سنگ":Color(0.48,0.49,0.47),"آغل دام":Color(0.55,0.39,0.24)}
		var root := Node3D.new()
		root.position = pos
		add_child(root)
		_box(root,Vector3(4.0,2.8,4.0),Vector3(0,1.4,0),colors.get(building_name,Color(0.62,0.49,0.34)))
		_box(root,Vector3(4.6,0.45,4.6),Vector3(0,2.95,0),Color(0.35,0.19,0.12))
		placed = root
	return placed

func _restore_placed_buildings() -> void:
	for visual in placed_building_visuals:
		if is_instance_valid(visual):
			visual.queue_free()
	placed_building_visuals.clear()
	placed_building_positions.clear()
	placed_building_positions.append(Vector3.ZERO)
	for start_pos in [Vector3(-16,0,-13),Vector3(-8,0,-14),Vector3(10,0,-16),Vector3(18,0,-9),Vector3(17,0,5),Vector3(-17,0,12),Vector3(-8,0,17),Vector3(10,0,16)]:
		placed_building_positions.append(start_pos)
	build_count = 0
	for entry in simulation.building_placements:
		var building_name := str(entry.get("name",""))
		var pos := Vector3(float(entry.get("x",0.0)),0.0,float(entry.get("z",0.0)))
		var visual := _create_building_visual(building_name,pos)
		if visual != null:
			placed_building_visuals.append(visual)
		placed_building_positions.append(pos)
		build_count += 1

func _set_zoom(value: float) -> void:
	camera_distance = clampf(value, CAMERA_MIN_ZOOM, CAMERA_MAX_ZOOM)
	_update_camera()

func _move_camera(direction: Vector2) -> void:
	camera_pivot += Vector3(direction.x,0,direction.y) * camera_distance * 0.22
	camera_pivot.x = clampf(camera_pivot.x,-80,80)
	camera_pivot.z = clampf(camera_pivot.z,-80,80)
	_update_camera()
func _build_build_panel() -> void:
	build_panel = PanelContainer.new()
	build_panel.position = Vector2(12,166)
	build_panel.custom_minimum_size = Vector2(270,330)
	main_layer.add_child(build_panel)
	var v := VBoxContainer.new()
	build_panel.add_child(v)
	var heading := Label.new()
	heading.text = "انتخاب ساختمان"
	heading.add_theme_font_size_override("font_size",18)
	v.add_child(heading)
	for item in ["خانه","مزرعه","بازار","آسیاب","پادگان","کارگاه آهنگری","برج نگهبانی"]:
		var b := Button.new()
		b.text = item
		b.custom_minimum_size.y = 38
		b.pressed.connect(_select_building.bind(item))
		v.add_child(b)
	var place := Button.new()
	place.text = "قرار دادن ساختمان انتخاب‌شده"
	place.pressed.connect(_begin_building_placement)
	v.add_child(place)
	build_panel.visible = false

func _center_camera() -> void:
	camera_pivot = Vector3.ZERO
	_update_camera()

func _start_world_encounter(site_index: int) -> void:
	var sites: Array = world_generator.get("encounter_sites")
	if site_index < 0 or site_index >= sites.size() or battle_active:
		return
	var site: Dictionary = sites[site_index]
	site["triggered"] = true
	sites[site_index] = site
	active_encounter_index = site_index
	battle_active = true
	battle_wave += 1
	var center: Vector3 = site.position
	var enemy_count := int(site.get("enemy_count",4))
	for i in range(enemy_count):
		var angle := TAU * float(i) / float(maxi(enemy_count,1))
		var pos := center + Vector3(cos(angle) * 4.0,0.0,sin(angle) * 4.0)
		var enemy := _make_raider(pos,i)
		enemy.name = str(site.get("faction","دشمن"))
		enemy.set_meta("is_soldier",false)
		enemy.set_meta("is_enemy",true)
		enemy.set_meta("health",300.0 if bool(site.get("boss",false)) and i == 0 else 85.0 + float(i % 3) * 15.0)
		enemy.set_meta("attack_clock",0.0)
		enemy.set_meta("attack_damage",18.0 if bool(site.get("boss",false)) and i == 0 else 12.0)
		unit_nodes.append(enemy)
		unit_targets.append(pos)
		unit_speeds.append(0.86 if i == 0 else 0.76)
		unit_legs.append([])
		unit_animation_players.append(_find_animation_player(enemy))
	combat_message = "کمین دشمن: %s — %d جنگجو" % [str(site.get("name","اردوگاه")),enemy_count]
	if audio_manager != null:
		audio_manager.play_music("battle")
		audio_manager.play_sfx("combat")
	if catalog_status != null:
		catalog_status.text = combat_message
	if survival_campaign != null:
		survival_campaign.story_event.emit(combat_message)

func _deploy_expedition_camp() -> Dictionary:
	var party_position := Vector3.ZERO
	var party_count := 0
	for unit in selected_units:
		if is_instance_valid(unit):
			party_position += unit.global_position
			party_count += 1
	if party_count == 0 and unit_nodes.size() > 0:
		party_position = unit_nodes[0].global_position
		party_count = 1
	if party_count == 0:
		return {"ok":false,"message":"گروه اعزامی پیدا نشد."}
	party_position /= float(party_count)
	party_position.y = float(world_generator.call("get_height_at",party_position.x,party_position.z))
	var result: Dictionary = survival_campaign.deploy_camp(party_position)
	if not bool(result.get("ok",false)):
		return result
	if bool(result.get("tent",false)):
		var tent: Variant = world_generator.call("spawn_external_prop","tent",party_position,1.0)
		if tent == null:
			var tent_mesh: CylinderMesh = CylinderMesh.new()
			tent_mesh.top_radius = 0.05
			tent_mesh.bottom_radius = 2.2
			tent_mesh.height = 3.2
			tent_mesh.radial_segments = 6
			_add_mesh(world_generator,tent_mesh,party_position+Vector3(0,1.6,0),Color(0.39,0.19,0.13))
	if bool(result.get("fire",false)):
		var fire: Variant = world_generator.call("spawn_external_prop","bonfire",party_position+Vector3(3.0,0.0,0.0),0.8)
		if fire == null:
			var fire_mesh := SphereMesh.new()
			fire_mesh.radius = 0.65
			fire_mesh.height = 1.3
			_add_mesh(world_generator,fire_mesh,party_position+Vector3(3.0,0.65,0.0),Color(0.96,0.28,0.04))
	return result

func _add_mesh(parent: Node, mesh: Mesh, position: Vector3, color: Color) -> MeshInstance3D:
	var instance := MeshInstance3D.new()
	instance.mesh = mesh
	instance.position = position
	var material := _mat(color)
	instance.material_override = material
	parent.add_child(instance)
	return instance

func _handle_survival_catalog_action(item_name: String) -> String:
	var result: Dictionary = {"ok":false,"message":"فرمان ناشناخته است."}
	match item_name:
		"آغاز سفر اکتشافی": result = survival_campaign.begin_expedition()
		"پایان سفر و بازگشت":
			result = survival_campaign.end_expedition()
			survival_campaign.save_state()
		"خوردن جیره": result = survival_campaign.consume("غذا")
		"نوشیدن آب": result = survival_campaign.consume("آب")
		"برپایی اردوگاه": result = _deploy_expedition_camp()
		"استراحت در اردوگاه": result = survival_campaign.rest()
		"درمان زخم": result = survival_campaign.heal()
		"برداشت چوب از طبیعت": result = survival_campaign.gather("wood",2)
		"استخراج سنگ از طبیعت": result = survival_campaign.gather("stone",2)
		"برداشت الیاف": result = survival_campaign.gather("fiber",2)
		"برداشت گیاه دارویی": result = survival_campaign.gather("herbs",2)
		"برداشت قارچ": result = survival_campaign.gather("mushrooms",2)
		"برداشت آب": result = survival_campaign.gather("water",2)
		"ماهیگیری": result = survival_campaign.gather("fish",1)
		"استخراج سنگ آهن": result = survival_campaign.gather("iron_ore",2)
		"جمع‌آوری بلور": result = survival_campaign.gather("crystal",1)
		"ساخت تبر سنگی": result = survival_campaign.craft("تبر سنگی")
		"ساخت کلنگ سنگی": result = survival_campaign.craft("کلنگ سنگی")
		"ساخت نیزه شکار": result = survival_campaign.craft("نیزه شکار")
		"ساخت کمان ساده": result = survival_campaign.craft("کمان ساده")
		"ساخت تیر": result = survival_campaign.craft("تیر")
		"ساخت مشعل": result = survival_campaign.craft("مشعل")
		"ساخت بانداژ": result = survival_campaign.craft("بانداژ")
		"ساخت پادزهر": result = survival_campaign.craft("پادزهر")
		"ساخت شنل گرم": result = survival_campaign.craft("شنل گرم")
		"ساخت چادر": result = survival_campaign.craft("چادر")
		"ساخت کیت آتش": result = survival_campaign.craft("کیت آتش")
		"ساخت قمقمه": result = survival_campaign.craft("قمقمه")
		"ساخت چوب ماهیگیری": result = survival_campaign.craft("چوب ماهیگیری")
		"پخت ماهی": result = survival_campaign.craft("پخت ماهی")
		"ساخت شمشیر آهنی": result = survival_campaign.craft("شمشیر آهنی")
		"ساخت زره آهنی": result = survival_campaign.craft("زره آهنی")
	return str(result.get("message",""))

func _on_survival_story_event(message: String) -> void:
	if catalog_status != null:
		catalog_status.text = message
	if hud_label != null:
		hud_label.text = "شاهنشاه | " + message

func _refresh_survival_hud() -> void:
	if survival_status_label != null and survival_campaign != null:
		survival_status_label.text = survival_campaign.get_status_line() + "\n" + survival_campaign.get_chapter_line()

func _update_survival_expedition(delta: float) -> void:
	if survival_campaign == null or not bool(survival_campaign.expedition_active):
		return
	var party_position := Vector3.ZERO
	var party_count := 0
	for unit in selected_units:
		if is_instance_valid(unit):
			party_position += unit.global_position
			party_count += 1
	if party_count == 0 and unit_nodes.size() > 0 and is_instance_valid(unit_nodes[0]):
		party_position = unit_nodes[0].global_position
		party_count = 1
	if party_count == 0:
		return
	party_position /= float(party_count)
	var biome := str(world_generator.call("get_biome_at", party_position.x, party_position.z))
	var region := str(world_generator.call("get_region_at", party_position.x, party_position.z))
	var moving := false
	for i in range(unit_nodes.size()):
		if unit_nodes[i] in selected_units and unit_targets[i].distance_to(unit_nodes[i].position) > 1.0:
			moving = true
			break
	survival_campaign.update_expedition(delta, party_position, biome, region, moving, world_generator.get("resource_nodes"))
	var sites: Array = world_generator.get("encounter_sites")
	for i in range(sites.size()):
		var site: Dictionary = sites[i]
		if not bool(site.get("triggered",false)) and not bool(site.get("cleared",false)) and party_position.distance_to(site.position) < 16.0 and not battle_active:
			_start_world_encounter(i)
			break
	for poi in world_generator.get("points_of_interest"):
		if party_position.distance_to(poi.position) < 8.0:
			survival_campaign.visit_poi(str(poi.type))

func _refresh_hud() -> void:
	if hud_label == null or simulation == null: return
	var r: Dictionary = simulation.resources
	hud_label.text = "چوب %d/%d  غذا %d/%d  سنگ %d/%d  طلا %d/%d\nجمعیت %d/%d  محبوبیت %d  روز %d  کمبود غذا %d روز  فصل %s\nگندم %d  آرد %d  نان %d  پشم %d  شیر %d  تخم‌مرغ %d\nآهن %d  ابزار %d  سلاح %d  زره %d" % [int(r.get("wood",0)),simulation.storage_capacity("wood"),int(r.get("food",0)),simulation.storage_capacity("food"),int(r.get("stone",0)),simulation.storage_capacity("stone"),int(r.get("gold",0)),simulation.storage_capacity("gold"),simulation.population,simulation.housing_capacity,simulation.popularity,simulation.game_day,simulation.days_without_food,simulation.season_name(),int(r.get("wheat",0)),int(r.get("flour",0)),int(r.get("bread",0)),int(r.get("wool",0)),int(r.get("milk",0)),int(r.get("eggs",0)),int(r.get("iron",0)),int(r.get("tools",0)),int(r.get("weapons",0)),int(r.get("armor",0))]

func _on_save_pressed() -> void:
	var saved: bool = simulation.save_game()
	if survival_campaign != null:
		survival_campaign.save_state()
	if kingdom_systems != null:
		saved = kingdom_systems.save_state() and saved
	if saved: hud_label.text += "\nذخیره کامل شد."

func _on_load_pressed() -> void:
	if simulation.load_game():
		if kingdom_systems != null:
			kingdom_systems.load_state()
		if survival_campaign != null:
			survival_campaign.load_state()
			_refresh_survival_hud()
		_restore_placed_buildings()
		hud_label.text += "\nبارگذاری شد."

func _spawn_demo_units() -> void:
	var knight_path := ADVENTURERS+"Knight.glb"
	var demo_roles := [
		"نگهبان", "نگهبان", "نگهبان", "نگهبان", "نگهبان", "نگهبان", "نگهبان",
		"شهروند", "شهروند", "کشاورز", "چوب‌بُر", "سنگ‌بُر", "تاجر", "آسیابان", "نانوا"
	]
	for i in range(demo_roles.size()):
		var pos := Vector3(-15.0 + float(i % 5) * 3.0, 0.08, 7.0 + float(i / 5) * 3.0)
		if world_generator != null and world_generator.has_method("get_height_at"):
			pos.y = float(world_generator.call("get_height_at", pos.x, pos.z)) + 0.08
		var is_soldier := i < 7
		var role := str(demo_roles[i])
		var unit: Node3D
		if i < 4:
			unit = _add_asset(knight_path, pos, 0.95)
		if unit == null:
			unit = _make_humanoid(pos, is_soldier)
		if i < 4 and unit != null:
			var pixel_visual: AnimatedSprite3D = PixelSpriteLibrary.create_animated_sprite("Knight", "walk")
			if pixel_visual != null:
				unit.add_child(pixel_visual)
				pixel_visual.position = Vector3(0.0, 1.0, 0.0)
				unit.set_meta("pixel_sprite", pixel_visual)
				_set_model_meshes_visible(unit, false)
		unit.name = "سرباز" if is_soldier else role
		unit.set_meta("unit_role", role)
		unit.set_meta("is_soldier", is_soldier)
		unit.set_meta("is_enemy", false)
		unit.set_meta("health", 100.0)
		unit.set_meta("attack_clock", 0.0)
		unit.set_meta("manual_order", is_soldier)
		unit.set_meta("army_order", "گشت")
		unit.set_meta("patrol_slot", i % 8)
		unit.set_meta("patrol_cycle", 0)
		unit.set_meta("work_cycle", 0)
		unit.set_meta("routine_cycle", 0)
		unit.set_meta("routine_waiting", false)
		unit_nodes.append(unit)
		_add_unit_pick_area(unit)
		unit_targets.append(pos if is_soldier else _next_unit_waypoint(i))
		unit_speeds.append(0.75 + float(i % 4) * 0.12)
		var legs: Array = []
		if i >= 4:
			legs = _make_limb_animation_rig(unit)
		unit_legs.append(legs)
		unit_animation_players.append(_find_animation_player(unit))
		if unit_animation_players[i] != null:
			_play_unit_animation(unit_animation_players[i], true)

func _set_model_meshes_visible(node: Node, is_visible: bool) -> void:
	for child in node.get_children():
		if child is MeshInstance3D:
			(child as MeshInstance3D).visible = is_visible
		_set_model_meshes_visible(child, is_visible)

func _play_unit_animation(player: AnimationPlayer, moving: bool, action: String = "") -> void:
	if player == null:
		return
	var wanted := action.to_lower()
	if wanted == "":
		wanted = "walk" if moving else "idle"
	var aliases := [wanted]
	if wanted == "walk":
		aliases = ["walking", "walk", "running"]
	elif wanted == "idle":
		aliases = ["idle"]
	elif wanted == "attack":
		aliases = ["1h_melee_attack", "melee_attack", "attack", "hit"]
	elif wanted == "hit":
		aliases = ["hit", "block_hit"]
	elif wanted == "death":
		aliases = ["death"]
	elif wanted == "work":
		aliases = ["work", "chop", "harvest", "mine", "craft", "build"]
	for alias in aliases:
		for animation_name in player.get_animation_list():
			if String(animation_name).to_lower().contains(alias):
				if player.current_animation != animation_name:
					player.play(animation_name)
				return
	if wanted == "work":
		for animation_name in player.get_animation_list():
			if String(animation_name).to_lower().contains("idle"):
				if player.current_animation != animation_name:
					player.play(animation_name)
				return

func _play_pixel_unit_animation(unit: Node3D, moving: bool, action: String = "") -> void:
	if not unit.has_meta("pixel_sprite"):
		return
	var pixel_sprite = unit.get_meta("pixel_sprite")
	if not is_instance_valid(pixel_sprite) or not (pixel_sprite is AnimatedSprite3D):
		return
	if pixel_sprite.sprite_frames == null:
		return
	var action_key := action.to_lower()
	if action_key.is_empty():
		action_key = "walk" if moving else "idle"
	if action_key == "run":
		action_key = "walk"
	elif action_key == "dead":
		action_key = "death"
	var direction_index := 0
	if camera != null:
		var relative_angle := wrapf(unit.rotation.y - camera.rotation.y, -PI, PI)
		direction_index = posmod(int(round(relative_angle / TAU * 8.0)), 8)
	var animation_key := "%s_%d" % [action_key, direction_index]
	if pixel_sprite.sprite_frames.has_animation(animation_key) and pixel_sprite.animation != animation_key:
		pixel_sprite.play(animation_key)

func _unit_activity_duration(unit: Node3D) -> float:
	var role := str(unit.get_meta("unit_role", unit.name))
	match role:
		"کشاورز", "دهقان":
			return 5.5
		"چوب‌بُر", "سنگ‌بُر", "معدن‌کار":
			return 6.5
		"آسیابان", "نانوا", "آهنگر":
			return 5.0
		"تاجر", "ملوان":
			return 4.5
		_:
			return 3.5

func _next_unit_waypoint(index: int) -> Vector3:
	if index < 0 or index >= unit_nodes.size():
		return Vector3.ZERO
	var unit := unit_nodes[index]
	var role := str(unit.get_meta("unit_role", unit.name))
	if bool(unit.get_meta("is_soldier", false)) or role == "نگهبان":
		if str(unit.get_meta("army_order", "گشت")) != "گشت":
			return unit.position
		# Eight staggered perimeter posts make the patrol deliberate rather than
		# sending every guard to orbit the same point around the castle.
		var patrol_points: Array[Vector3] = [
			Vector3(-30.0, 0.0, -26.0), Vector3(-8.0, 0.0, -34.0),
			Vector3(18.0, 0.0, -30.0), Vector3(34.0, 0.0, -8.0),
			Vector3(30.0, 0.0, 20.0), Vector3(8.0, 0.0, 34.0),
			Vector3(-18.0, 0.0, 30.0), Vector3(-34.0, 0.0, 8.0)
		]
		var patrol_cycle := int(unit.get_meta("patrol_cycle", 0))
		var patrol_slot := int(unit.get_meta("patrol_slot", index % patrol_points.size()))
		var patrol_target: Vector3 = patrol_points[posmod(patrol_slot + patrol_cycle, patrol_points.size())]
		unit.set_meta("patrol_cycle", patrol_cycle + 1)
		patrol_target.y = float(world_generator.call("get_walk_height_at", patrol_target.x, patrol_target.z)) + 0.08
		return patrol_target

	var worksite := Vector3(-12.0, 0.08, -13.0)
	match role:
		"کشاورز", "دهقان":
			worksite = Vector3(16.0, 0.08, 22.0)
		"چوب‌بُر":
			worksite = Vector3(-54.0, 0.08, -30.0)
		"سنگ‌بُر":
			worksite = Vector3(-60.0, 0.08, 34.0)
		"معدن‌کار":
			worksite = Vector3(-58.0, 0.08, -48.0)
		"آسیابان":
			worksite = Vector3(22.0, 0.08, 8.0)
		"نانوا":
			worksite = Vector3(-13.0, 0.08, -19.0)
		"تاجر":
			worksite = Vector3(24.0, 0.08, -9.0)
		"ملوان":
			worksite = Vector3(35.0, 0.08, 0.0)
		"کشیش":
			worksite = Vector3(-13.0, 0.08, 22.0)

	var cycle := int(unit.get_meta("routine_cycle", 0))
	unit.set_meta("routine_cycle", cycle + 1)
	var lane := float(index % 4) * 0.85
	var home := Vector3(-22.0 + lane, 0.08, -13.0 + float(index % 3) * 0.75)
	var market := Vector3(24.0 - lane, 0.08, -9.0 + float(index % 3) * 0.8)
	var well := Vector3(4.0 + lane * 0.35, 0.08, -3.0 + float(index % 3) * 0.7)

	# Citizens use a short social route; workers commute directly between
	# their home and assigned workplace instead of endlessly circling the keep.
	if role in ["شهروند", "مردم"]:
		match cycle % 3:
			0: return home
			1: return well
			_: return market
	if cycle % 2 == 0:
		return home
	return worksite + Vector3(lane, 0.0, lane * 0.45)

func _find_animation_player(node: Node) -> AnimationPlayer:
	for child in node.get_children():
		if child is AnimationPlayer:
			return child as AnimationPlayer
		var found := _find_animation_player(child)
		if found != null:
			return found
	return null

func _make_humanoid(pos: Vector3, soldier: bool, enemy: bool = false) -> Node3D:
	var root := Node3D.new()
	root.position = pos
	add_child(root)
	var tunic := Color(0.62,0.16,0.12) if enemy else (Color(0.25,0.40,0.68) if soldier else Color(0.55,0.42,0.25))
	_box(root,Vector3(0.58,0.82,0.38),Vector3(0,1.0,0),tunic)
	_box(root,Vector3(0.42,0.42,0.42),Vector3(0,1.68,0),Color(0.79,0.62,0.46))
	if soldier:
		_box(root,Vector3(0.62,0.18,0.44),Vector3(0,1.95,0),Color(0.56,0.58,0.62))
		_box(root,Vector3(0.12,1.5,0.12),Vector3(0.55,1.05,0),Color(0.62,0.64,0.68))
	else:
		_box(root,Vector3(0.72,0.16,0.44),Vector3(0,1.38,0),Color(0.38,0.28,0.18))
	return root


func _add_raider_part(root: Node3D, mesh: Mesh, pos: Vector3, color: Color, scale_value: Vector3 = Vector3.ONE, rotation_value: Vector3 = Vector3.ZERO) -> MeshInstance3D:
	var part := MeshInstance3D.new()
	part.mesh = mesh
	part.position = pos
	part.scale = scale_value
	part.rotation = rotation_value
	part.material_override = _mat(color)
	root.add_child(part)
	return part

func _make_raider(pos: Vector3, variant: int) -> Node3D:
	# Smooth 3D raider with layered steel, leather, cloth and heraldry.
	var root := Node3D.new()
	pos.y = float(world_generator.call("get_height_at", pos.x, pos.z))
	root.position = pos
	add_child(root)
	var armor_colors := [Color(0.25,0.28,0.32),Color(0.34,0.25,0.20),Color(0.22,0.25,0.29)]
	var steel: Color = armor_colors[variant % armor_colors.size()]
	var dark_steel := Color(0.105,0.12,0.15)
	var red := Color(0.48,0.045,0.055) if variant % 2 == 0 else Color(0.30,0.035,0.045)
	var leather := Color(0.19,0.105,0.065)
	var gold := Color(0.72,0.49,0.18)
	var skin := Color(0.66,0.48,0.36)
	var torso := CapsuleMesh.new()
	torso.radius = 0.27
	torso.height = 0.86
	_add_raider_part(root,torso,Vector3(0,1.08,0),steel)
	var chest := SphereMesh.new()
	_add_raider_part(root,chest,Vector3(0,1.23,0.015),Color(0.39,0.40,0.41),Vector3(0.34,0.32,0.235))
	var belt := CylinderMesh.new()
	belt.top_radius = 0.27
	belt.bottom_radius = 0.27
	belt.height = 0.105
	_add_raider_part(root,belt,Vector3(0,0.83,0),leather)
	var buckle := BoxMesh.new()
	buckle.size = Vector3(0.12,0.12,0.035)
	_add_raider_part(root,buckle,Vector3(0,0.84,0.285),gold)
	var head := SphereMesh.new()
	_add_raider_part(root,head,Vector3(0,1.78,0),skin,Vector3(0.19,0.225,0.18))
	var helmet := SphereMesh.new()
	_add_raider_part(root,helmet,Vector3(0,1.91,-0.005),dark_steel,Vector3(0.235,0.17,0.22))
	var ridge := BoxMesh.new()
	ridge.size = Vector3(0.055,0.22,0.055)
	_add_raider_part(root,ridge,Vector3(0,2.055,0),gold)
	var visor := BoxMesh.new()
	visor.size = Vector3(0.27,0.075,0.045)
	_add_raider_part(root,visor,Vector3(0,1.79,0.17),dark_steel)
	var cape := BoxMesh.new()
	cape.size = Vector3(0.48,0.76,0.075)
	_add_raider_part(root,cape,Vector3(0,1.12,-0.245),red,Vector3(1,1,0.72),Vector3(-0.08,0,0))
	var shoulder := SphereMesh.new()
	_add_raider_part(root,shoulder,Vector3(-0.31,1.39,0),steel,Vector3(0.19,0.16,0.21))
	_add_raider_part(root,shoulder,Vector3(0.31,1.39,0),steel,Vector3(0.19,0.16,0.21))
	var shield := SphereMesh.new()
	_add_raider_part(root,shield,Vector3(-0.48,1.02,0.23),red,Vector3(0.30,0.40,0.105),Vector3(0,0,-0.12))
	var boss := SphereMesh.new()
	_add_raider_part(root,boss,Vector3(-0.48,1.02,0.335),gold,Vector3(0.085,0.10,0.035))
	var sword := BoxMesh.new()
	sword.size = Vector3(0.055,0.76,0.035)
	_add_raider_part(root,sword,Vector3(0.48,1.03,0.20),Color(0.78,0.81,0.84),Vector3.ONE,Vector3(0,0,-0.12))
	var guard := BoxMesh.new()
	guard.size = Vector3(0.25,0.055,0.075)
	_add_raider_part(root,guard,Vector3(0.48,0.67,0.20),gold)
	var grip := CylinderMesh.new()
	grip.top_radius = 0.035
	grip.bottom_radius = 0.035
	grip.height = 0.19
	_add_raider_part(root,grip,Vector3(0.48,0.55,0.20),leather)
	for side in [-1.0,1.0]:
		var rivet := SphereMesh.new()
		_add_raider_part(root,rivet,Vector3(side*0.19,1.26,0.225),gold,Vector3(0.035,0.035,0.025))
		var skirt := BoxMesh.new()
		skirt.size = Vector3(0.19,0.31,0.24)
		_add_raider_part(root,skirt,Vector3(side*0.13,0.63,0.015),leather,Vector3.ONE,Vector3(0,0,side*0.08))
	return root

func _make_raider_limb_animation_rig(root: Node3D) -> Array:
	var pivots: Array = []
	for x in [-0.14,0.14]:
		var leg := Node3D.new()
		leg.position = Vector3(x,0.69,0)
		root.add_child(leg)
		var leg_mesh := CapsuleMesh.new()
		leg_mesh.radius = 0.09
		leg_mesh.height = 0.62
		_add_raider_part(leg,leg_mesh,Vector3(0,-0.30,0),Color(0.20,0.21,0.23))
		var boot := SphereMesh.new()
		_add_raider_part(leg,boot,Vector3(0,-0.59,0.07),Color(0.12,0.085,0.06),Vector3(0.11,0.075,0.17))
		pivots.append(leg)
	for x in [-0.34,0.34]:
		var arm := Node3D.new()
		arm.position = Vector3(x,1.39,0)
		root.add_child(arm)
		var arm_mesh := CapsuleMesh.new()
		arm_mesh.radius = 0.085
		arm_mesh.height = 0.53
		_add_raider_part(arm,arm_mesh,Vector3(0,-0.23,0),Color(0.30,0.31,0.33))
		pivots.append(arm)
	return pivots

func _make_limb_animation_rig(root: Node3D) -> Array:
	var legs: Array = []
	for x in [-0.19,0.19]:
		var pivot := Node3D.new()
		pivot.position = Vector3(x,0.66,0)
		root.add_child(pivot)
		_box(pivot,Vector3(0.17,0.72,0.18),Vector3(0,-0.34,0),Color(0.28,0.22,0.17))
		legs.append(pivot)
		var arm := Node3D.new()
		arm.position = Vector3(x*2.0,1.28,0)
		root.add_child(arm)
		_box(arm,Vector3(0.15,0.62,0.16),Vector3(0,-0.30,0),Color(0.68,0.52,0.38))
		if legs.size() < 4: legs.append(arm)
	return legs

func _spawn_wildlife() -> void:
	# All wildlife uses the pinned, rigged GLB pack downloaded by the Android workflow.
	var wildlife := [
		{"file":"fox.glb","name":"روباه","species":"روباه","position":Vector3(34,0.1,18),"scale":1.1,"predator":false},
		{"file":"deer.glb","name":"گوزن","species":"گوزن","position":Vector3(-38,0.1,20),"scale":1.35,"predator":false},
		{"file":"hare.glb","name":"خرگوش","species":"خرگوش","position":Vector3(42,0.1,-28),"scale":0.72,"predator":false},
		{"file":"wild_boar.glb","name":"گراز وحشی","species":"گراز وحشی","position":Vector3(-42,0.1,-35),"scale":1.15,"predator":false},
		{"file":"marmot.glb","name":"مارموت","species":"مارموت","position":Vector3(50,0.1,8),"scale":0.72,"predator":false},
		{"file":"dingo.glb","name":"دینگو","species":"","position":Vector3(61,0.1,-5),"scale":1.0,"predator":true},
		{"file":"lion.glb","name":"شیر","species":"","position":Vector3(-58,0.1,35),"scale":1.35,"predator":true},
		{"file":"tiger.glb","name":"ببر","species":"","position":Vector3(57,0.1,43),"scale":1.35,"predator":true}
	]
	for data in wildlife:
		var wildlife_position: Vector3 = data.position
		if world_generator != null and world_generator.has_method("get_height_at"):
			wildlife_position.y = float(world_generator.call("get_height_at", wildlife_position.x, wildlife_position.z)) + 0.08
		var animal := _add_asset("res://assets/wildlife/" + str(data.file), wildlife_position, float(data.scale) * 0.46)
		if animal == null:
			push_warning("Wildlife asset could not be loaded: " + str(data.file))
			continue
		var pixel_animal: AnimatedSprite3D = PixelSpriteLibrary.create_animated_sprite(str(data.file).get_basename(), "walk")
		if pixel_animal != null:
			animal.add_child(pixel_animal)
			pixel_animal.position = Vector3(0.0, 0.65, 0.0)
			animal.set_meta("pixel_sprite", pixel_animal)
			_set_model_meshes_visible(animal, false)
		animal.name = str(data.name)
		animal.set_meta("hunt_species", str(data.species))
		animal.set_meta("huntable", not bool(data.predator))
		animal.set_meta("is_predator", bool(data.predator))
		animal.set_meta("hunted", false)
		animal.set_meta("ai_state", "idle")
		animal.set_meta("ai_target", animal.position)
		animal.set_meta("ai_speed", 2.8 if bool(data.predator) else 1.65)
		animal.set_meta("ai_attack_clock", 0.0)
		animal.set_meta("animation_player", _find_animation_player(animal))
		animals_nodes.append(animal)
		_add_wildlife_pick_area(animal)
		_play_wildlife_animation(animal, "idle")

	_add_asset(VUENA+"Animals/GLB/animal_cat.glb",Vector3(-35,0.1,-15),0.52)
	_add_asset(VUENA+"Animals/GLB/animal_owl.glb",Vector3(30,2.2,-32),0.52)

func _hunt_nearest_wildlife() -> String:
	var nearest: Node3D = null
	var nearest_distance := 18.0
	for animal in animals_nodes:
		if not is_instance_valid(animal) or bool(animal.get_meta("hunted", false)) or not bool(animal.get_meta("huntable", false)):
			continue
		var distance := Vector2(animal.position.x, animal.position.z).distance_to(Vector2(camera_pivot.x, camera_pivot.z))
		if distance < nearest_distance:
			nearest_distance = distance
			nearest = animal
	if nearest == null:
		return "حیوان قابل شکار در شعاع ۱۸ متری پیدا نشد؛ دوربین را به زیستگاه نزدیک کنید."
	return _hunt_wildlife_animal(nearest)

func _hunt_wildlife_animal(animal: Node3D) -> String:
	if not is_instance_valid(animal) or bool(animal.get_meta("hunted", false)) or not bool(animal.get_meta("huntable", false)):
		return "این جانور اکنون قابل شکار نیست."
	var distance := Vector2(animal.position.x, animal.position.z).distance_to(Vector2(camera_pivot.x, camera_pivot.z))
	if distance > 18.0:
		return "برای شکار باید به محدودهٔ ۱۸ متری جانور نزدیک شوید."
	var species := str(animal.get_meta("hunt_species", ""))
	var result: Dictionary = kingdom_systems.hunt(species)
	if not bool(result.get("ok", false)):
		return str(result.get("message", "شکار انجام نشد."))
	animal.set_meta("hunted", true)
	if survival_campaign != null and bool(survival_campaign.expedition_active):
		survival_campaign.receive_hunt_loot(species)
	animal.set_meta("hide_at", world_time + 1.1)
	animal.set_meta("respawn_at", world_time + 36.0)
	animal.set_meta("ai_state", "dead")
	_play_wildlife_animation(animal, "death")
	_spawn_wildlife_carcass(animal.position)
	return str(result.get("message", "شکار موفق بود.")) + " لاشه برای مدت محدودی در محل باقی می‌ماند؛ جانور پس از ۳۶ ثانیه در زیستگاه احیا می‌شود."

func _add_wildlife_pick_area(animal: Node3D) -> void:
	var area := Area3D.new()
	area.name = "HuntInteractionArea"
	area.input_ray_pickable = true
	var collision := CollisionShape3D.new()
	var sphere := SphereShape3D.new()
	sphere.radius = 1.65
	collision.shape = sphere
	collision.position.y = 0.9
	area.add_child(collision)
	animal.add_child(area)
	area.input_event.connect(_on_wildlife_input_event.bind(animal))

func _on_wildlife_input_event(_camera: Node, event: InputEvent, _event_position: Vector3, _normal: Vector3, _shape_idx: int, animal: Node3D) -> void:
	var pressed: bool = false
	if event is InputEventMouseButton:
		var mouse_event := event as InputEventMouseButton
		pressed = mouse_event.button_index == MOUSE_BUTTON_LEFT and mouse_event.pressed
	elif event is InputEventScreenTouch:
		var touch_event := event as InputEventScreenTouch
		pressed = touch_event.pressed
	if not pressed:
		return
	var message := _hunt_wildlife_animal(animal)
	if catalog_status != null:
		catalog_status.text = message
	_refresh_hud()

func _process_wildlife_respawns() -> void:
	for animal in animals_nodes:
		if not is_instance_valid(animal) or not bool(animal.get_meta("hunted", false)):
			continue
		if world_time >= float(animal.get_meta("hide_at", INF)) and animal.visible:
			animal.visible = false
		if world_time >= float(animal.get_meta("respawn_at", INF)):
			animal.visible = true
			animal.set_meta("hunted", false)
			animal.set_meta("hide_at", 0.0)
			animal.set_meta("respawn_at", 0.0)
			animal.set_meta("ai_state", "idle")
			animal.set_meta("ai_target", animal.position)
			_play_wildlife_animation(animal, "idle")


func _spawn_wildlife_carcass(world_position: Vector3) -> void:
	var carcass := Node3D.new()
	carcass.name = "WildlifeCarcass"
	carcass.position = world_position + Vector3(0.0, 0.12, 0.0)
	var body := MeshInstance3D.new()
	var body_mesh := SphereMesh.new()
	body_mesh.radius = 0.62
	body_mesh.height = 0.48
	body.mesh = body_mesh
	body.scale = Vector3(1.0, 0.52, 1.45)
	body.material_override = _mat(Color(0.34, 0.22, 0.13))
	carcass.add_child(body)
	var marker := MeshInstance3D.new()
	var marker_mesh := SphereMesh.new()
	marker_mesh.radius = 0.20
	marker_mesh.height = 0.28
	marker.mesh = marker_mesh
	marker.position = Vector3(0.0, 0.02, 0.48)
	marker.material_override = _mat(Color(0.25, 0.16, 0.10))
	carcass.add_child(marker)
	add_child(carcass)
	wildlife_carcasses.append(carcass)
	wildlife_carcass_expiry.append(world_time + 25.0)

func _process_wildlife_carcasses() -> void:
	for i in range(wildlife_carcasses.size() - 1, -1, -1):
		var carcass := wildlife_carcasses[i]
		if not is_instance_valid(carcass) or world_time >= wildlife_carcass_expiry[i]:
			if is_instance_valid(carcass):
				carcass.queue_free()
			wildlife_carcasses.remove_at(i)
			wildlife_carcass_expiry.remove_at(i)

func _apply_wildlife_herd_motion(animal: Node3D, target: Vector3) -> Vector3:
	if bool(animal.get_meta("is_predator", false)):
		return target
	var center := Vector3.ZERO
	var count := 0
	var separation := Vector3.ZERO
	for other in animals_nodes:
		if other == animal or not is_instance_valid(other) or not other.visible or bool(other.get_meta("hunted", false)) or bool(other.get_meta("is_predator", false)):
			continue
		var offset: Vector3 = animal.position - other.position
		offset.y = 0.0
		var distance := offset.length()
		if distance < 10.0:
			center += other.position
			count += 1
			if distance > 0.01 and distance < 2.4:
				separation += offset.normalized() * (2.4 - distance)
	if count == 0:
		return target
	center /= float(count)
	var cohesion := (center - animal.position) * 0.22
	cohesion.y = 0.0
	return target + cohesion + separation * 0.75

func _play_wildlife_animation(animal: Node3D, action: String) -> void:
	if animal.has_meta("pixel_sprite"):
		_play_pixel_unit_animation(animal, action in ["walk", "run"], action)
	var player := animal.get_meta("animation_player") as AnimationPlayer
	if player == null:
		return
	var aliases: Array[String] = []
	match action:
		"idle":
			aliases = ["idle"]
		"walk":
			aliases = ["walk", "run"]
		"run":
			aliases = ["run", "walk"]
		"attack":
			aliases = ["attack"]
		"death":
			aliases = ["dead", "death"]
	for alias in aliases:
		for clip in player.get_animation_list():
			if String(clip).to_lower().contains(alias):
				if player.current_animation != clip:
					player.play(clip)
				return

func _process_wildlife_ai(delta: float) -> void:
	for animal in animals_nodes:
		if not is_instance_valid(animal) or not animal.visible or bool(animal.get_meta("hunted", false)):
			continue
		var is_predator := bool(animal.get_meta("is_predator", false))
		var nearest_prey: Node3D = null
		var nearest_distance := 14.0
		if is_predator:
			for candidate in animals_nodes:
				if candidate == animal or not is_instance_valid(candidate) or not candidate.visible or bool(candidate.get_meta("is_predator", false)) or bool(candidate.get_meta("hunted", false)):
					continue
				var prey_distance := Vector2(animal.position.x, animal.position.z).distance_to(Vector2(candidate.position.x, candidate.position.z))
				if prey_distance < nearest_distance:
					nearest_distance = prey_distance
					nearest_prey = candidate
		if is_predator and nearest_prey != null:
			if nearest_distance > 1.65:
				animal.set_meta("ai_state", "hunt")
				animal.set_meta("ai_target", nearest_prey.position)
			else:
				var attack_clock := float(animal.get_meta("ai_attack_clock", 0.0)) - delta
				if attack_clock <= 0.0:
					nearest_prey.set_meta("hunted", true)
					nearest_prey.set_meta("hide_at", world_time + 0.9)
					nearest_prey.set_meta("respawn_at", world_time + 48.0)
					nearest_prey.set_meta("ai_state", "dead")
					_play_wildlife_animation(nearest_prey, "death")
					_spawn_wildlife_carcass(nearest_prey.position)
					animal.set_meta("ai_attack_clock", 4.0)
					_play_wildlife_animation(animal, "attack")
				else:
					animal.set_meta("ai_attack_clock", attack_clock)
		else:
			var threat: Node3D = null
			var threat_distance := 9.0
			if not is_predator:
				for candidate in animals_nodes:
					if candidate == animal or not is_instance_valid(candidate) or not candidate.visible or not bool(candidate.get_meta("is_predator", false)):
						continue
					var distance_to_predator := Vector2(animal.position.x, animal.position.z).distance_to(Vector2(candidate.position.x, candidate.position.z))
					if distance_to_predator < threat_distance:
						threat_distance = distance_to_predator
						threat = candidate
			if threat != null:
				var flee := Vector3(animal.position.x - threat.position.x, 0.0, animal.position.z - threat.position.z).normalized()
				animal.set_meta("ai_target", animal.position + flee * 13.0)
				animal.set_meta("ai_state", "flee")
			else:
				var current_target: Vector3 = animal.get_meta("ai_target")
				if str(animal.get_meta("ai_state", "idle")) in ["idle", "flee", "hunt"] or Vector2(animal.position.x, animal.position.z).distance_to(Vector2(current_target.x, current_target.z)) < 1.2:
					var angle := randf() * TAU
					var radius := randf_range(4.0, 10.0)
					animal.set_meta("ai_target", animal.position + Vector3(cos(angle) * radius, 0.0, sin(angle) * radius))
					animal.set_meta("ai_state", "roam")
		var target: Vector3 = animal.get_meta("ai_target")
		target = _apply_wildlife_herd_motion(animal, target)
		var direction := target - animal.position
		direction.y = 0.0
		var moving := direction.length() > 0.55
		if moving:
			direction = direction.normalized()
			animal.position += direction * float(animal.get_meta("ai_speed", 1.5)) * delta
			animal.rotation.y = lerp_angle(animal.rotation.y, atan2(direction.x, direction.z), minf(delta * 4.0, 1.0))
			_play_wildlife_animation(animal, "run" if str(animal.get_meta("ai_state", "")) in ["flee", "hunt"] else "walk")
		else:
			_play_wildlife_animation(animal, "idle")
func _apply_army_order(order: String) -> String:
	var soldiers: Array[Node3D] = []
	for unit in unit_nodes:
		if is_instance_valid(unit) and bool(unit.get_meta("is_soldier", false)) and not bool(unit.get_meta("dead", false)):
			soldiers.append(unit)
	if soldiers.is_empty():
		return "هنوز نیروی نظامی زنده‌ای برای دریافت فرمان وجود ندارد."
	army_order = order
	var center := Vector3.ZERO if order == "آرایش دفاعی" else camera_pivot
	for i in range(soldiers.size()):
		var unit := soldiers[i]
		unit.set_meta("army_order", order)
		unit.set_meta("manual_order", false)
		var offset := Vector3.ZERO
		match order:
			"آرایش خطی":
				offset = Vector3((float(i) - float(soldiers.size() - 1) * 0.5) * 2.2, 0.0, 0.0)
			"آرایش دفاعی":
				var angle := TAU * float(i) / float(maxi(1, soldiers.size()))
				offset = Vector3(cos(angle) * 12.0, 0.0, sin(angle) * 12.0)
			"تجمع نیروها":
				offset = Vector3((float(i % 3) - 1.0) * 1.8, 0.0, float(i / 3) * 1.8)
			_:
				unit.set_meta("army_order", "گشت")
				var patrol_index := unit_nodes.find(unit)
				if patrol_index >= 0 and patrol_index < unit_targets.size():
					unit_targets[patrol_index] = _next_unit_waypoint(patrol_index)
				continue
		var unit_index := unit_nodes.find(unit)
		if unit_index >= 0 and unit_index < unit_targets.size():
			unit_targets[unit_index] = center + offset
	return "فرمان «%s» برای %d نیروی نظامی صادر شد." % [order, soldiers.size()]

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseButton:
		if event.button_index == MOUSE_BUTTON_LEFT and event.pressed and not placement_mode and _handle_world_tap(event.position):
			return
		if event.button_index == MOUSE_BUTTON_LEFT and event.pressed and placement_mode:
			_try_place_building_at(event.position)
			return
		if event.button_index == MOUSE_BUTTON_LEFT and not event.pressed:
			dragging = false
		elif event.button_index == MOUSE_BUTTON_LEFT and event.pressed:
			dragging = true
			last_pointer = event.position
		elif event.pressed and event.button_index == MOUSE_BUTTON_WHEEL_UP:
			_set_zoom(camera_distance - 3.0)
		elif event.pressed and event.button_index == MOUSE_BUTTON_WHEEL_DOWN:
			_set_zoom(camera_distance + 3.0)
	elif event is InputEventMouseMotion:
		if placement_mode:
			_update_placement_preview(event.position)
		elif dragging:
			_pan_camera(event.position)
	elif event is InputEventScreenTouch:
		if event.pressed and not event.canceled:
			if not placement_mode and _handle_world_tap(event.position):
				return
			touch_points[event.index] = event.position
			if placement_mode and touch_points.size() == 1:
				_try_place_building_at(event.position)
				return
			if touch_points.size() == 1:
				dragging = true
				last_pointer = event.position
				last_pinch_distance = 0.0
			elif touch_points.size() == 2:
				var touch_keys: Array = touch_points.keys()
				var first_pos: Vector2 = touch_points[int(touch_keys[0])]
				var second_pos: Vector2 = touch_points[int(touch_keys[1])]
				last_pinch_distance = first_pos.distance_to(second_pos)
				last_pinch_center = (first_pos + second_pos) * 0.5
		else:
			touch_points.erase(event.index)
			last_pinch_distance = 0.0
			if touch_points.size() == 1:
				var remaining_key: int = int(touch_points.keys()[0])
				last_pointer = touch_points[remaining_key]
				dragging = true
			else:
				dragging = false
	elif event is InputEventScreenDrag:
		if not touch_points.has(event.index):
			return
		var previous_position: Vector2 = touch_points[event.index]
		touch_points[event.index] = event.position
		if placement_mode:
			if touch_points.size() == 1:
				_update_placement_preview(event.position)
			return
		if touch_points.size() == 1:
			last_pointer = event.position
			_pan_camera_by_delta(event.position - previous_position)
		elif touch_points.size() == 2:
			var touch_keys: Array = touch_points.keys()
			var first_pos: Vector2 = touch_points[int(touch_keys[0])]
			var second_pos: Vector2 = touch_points[int(touch_keys[1])]
			var current_distance: float = first_pos.distance_to(second_pos)
			var current_center: Vector2 = (first_pos + second_pos) * 0.5
			if last_pinch_distance > 1.0 and current_distance > 1.0:
				# Spreading fingers zooms in; bringing them together zooms out.
				var zoom_factor: float = clampf(last_pinch_distance / current_distance, 0.90, 1.10)
				camera_distance = clampf(camera_distance * zoom_factor, CAMERA_MIN_ZOOM, CAMERA_MAX_ZOOM)
				_pan_camera_by_delta(current_center - last_pinch_center)
				_update_camera()
			last_pinch_distance = current_distance
			last_pinch_center = current_center

func _update_placement_preview(screen_position: Vector2) -> void:
	if placement_preview == null:
		return
	var hit: Variant = _screen_to_ground(screen_position)
	if hit != null:
		var pos: Vector3 = hit
		pos.x = snappedf(pos.x,2.0)
		pos.z = snappedf(pos.z,2.0)
		pos.y = float(world_generator.call("get_height_at", pos.x, pos.z))
		placement_preview.position = Vector3(pos.x,pos.y + 0.08,pos.z)
		var material := placement_preview.material_override as StandardMaterial3D
		material.albedo_color = Color(0.25,0.9,0.35,0.38) if _is_build_site_valid(pos) else Color(0.95,0.2,0.16,0.42)


func _pan_camera(pointer: Vector2) -> void:
	var delta := pointer - last_pointer
	last_pointer = pointer
	_pan_camera_by_delta(delta)

func _pan_camera_by_delta(delta: Vector2) -> void:
	var scale_value := camera_distance * 0.0025
	camera_pivot.x -= delta.x * scale_value
	camera_pivot.z -= delta.y * scale_value
	camera_pivot.x = clampf(camera_pivot.x, -102.0, 102.0)
	camera_pivot.z = clampf(camera_pivot.z, -102.0, 102.0)
	_update_camera()
