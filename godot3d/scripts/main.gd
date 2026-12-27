extends Node3D
## SHAHANSHAH 3D - expanded mobile prototype: world, animated citizens, build/settings UI.
const CAMERA_MIN_ZOOM := 14.0
const CAMERA_MAX_ZOOM := 68.0
const KAYKIT := "res://assets/kaykit/addons/kaykit_medieval_hexagon_pack/Assets/gltf/"
const VUENA := "res://assets/vuena/"
const SettlementSimulation = preload("res://scripts/settlement_simulation.gd")
const FarmAndHarbor = preload("res://scripts/farm_and_harbor.gd")

var camera: Camera3D
var camera_pivot := Vector3.ZERO
var camera_distance := 34.0
var dragging := false
var last_pointer := Vector2.ZERO
var hud_label: Label
var simulation
var unit_nodes: Array[Node3D] = []
var unit_legs: Array[Array] = []
var unit_targets: Array[Vector3] = []
var unit_speeds: Array[float] = []
var unit_animation_players: Array[AnimationPlayer] = []
var build_panel: PanelContainer
var settings_panel: PanelContainer
var selected_building := "خانه"
var build_count := 0
var world_time := 0.0
var day_night_light: DirectionalLight3D
var main_layer: CanvasLayer

func _ready() -> void:
	_build_environment()
	_build_world()
	_build_camera()
	simulation = SettlementSimulation.new()
	add_child(simulation)
	simulation.state_changed.connect(_refresh_hud)
	_build_hud()
	_spawn_demo_units()
	_spawn_wildlife()
	var farm_and_harbor := FarmAndHarbor.new()
	add_child(farm_and_harbor)
	_update_camera()

func _process(delta: float) -> void:
	world_time += delta
	for i in range(unit_nodes.size()):
		var unit := unit_nodes[i]
		var target := unit_targets[i]
		var to_target := target - unit.position
		to_target.y = 0.0
		if to_target.length() < 0.8:
			unit_targets[i] = _next_unit_waypoint(i)
			to_target = unit_targets[i] - unit.position
			to_target.y = 0.0
		var moving := to_target.length() > 0.12
		if moving:
			var direction := to_target.normalized()
			unit.position += direction * unit_speeds[i] * delta
			unit.rotation.y = lerp_angle(unit.rotation.y, atan2(direction.x, direction.z), minf(delta * 5.0, 1.0))
		var phase := world_time * (7.0 if moving else 2.0) + float(i) * 1.4
		if unit_legs[i].size() >= 4 and moving:
			unit_legs[i][0].rotation.x = sin(phase) * 0.48
			unit_legs[i][1].rotation.x = -sin(phase) * 0.48
			unit_legs[i][2].rotation.x = -sin(phase) * 0.32
			unit_legs[i][3].rotation.x = sin(phase) * 0.32
		unit.position.y = 0.08 + (absf(sin(phase * 2.0)) * 0.045 if moving else 0.0)
		if i < unit_animation_players.size() and unit_animation_players[i] != null:
			_play_unit_animation(unit_animation_players[i], moving)
	if day_night_light != null:
		day_night_light.rotation_degrees.x = -38.0 - sin(world_time * 0.025) * 18.0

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
	return instance

func _build_environment() -> void:
	var world_env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_SKY
	environment.sky = Sky.new()
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	environment.ambient_light_color = Color(0.72, 0.79, 0.88)
	environment.ambient_light_energy = 0.72
	environment.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	world_env.environment = environment
	add_child(world_env)
	day_night_light = DirectionalLight3D.new()
	day_night_light.rotation_degrees = Vector3(-48, -35, 0)
	day_night_light.light_energy = 1.15
	day_night_light.shadow_enabled = true
	add_child(day_night_light)

func _build_world() -> void:
	# Expanded 180x180 island and broad surrounding water.
	_box(self, Vector3(180, 1.0, 180), Vector3(0, -0.55, 0), Color(0.34, 0.56, 0.30))
	var water := _box(self, Vector3(260, 0.35, 260), Vector3(0, -1.2, 0), Color(0.13, 0.39, 0.59))
	var water_material := _mat(Color(0.13, 0.39, 0.59, 0.94))
	water_material.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	water.material_override = water_material
	var castle := _add_asset(KAYKIT + "buildings/green/building_castle_green.gltf", Vector3.ZERO, 2.2)
	if castle == null:
		_box(self, Vector3(8, 6, 8), Vector3(0, 3, 0), Color(0.66, 0.63, 0.56))
	var paths := ["building_home_A_green.gltf","building_home_B_green.gltf","building_lumbermill_green.gltf","building_market_green.gltf","building_windmill_green.gltf","building_barracks_green.gltf","building_blacksmith_green.gltf","building_archeryrange_green.gltf"]
	var positions := [Vector3(-16,0,-13),Vector3(-8,0,-14),Vector3(10,0,-16),Vector3(18,0,-9),Vector3(17,0,5),Vector3(-17,0,12),Vector3(-8,0,17),Vector3(10,0,16)]
	for i in range(paths.size()):
		if _add_asset(KAYKIT + "buildings/green/" + paths[i], positions[i], 1.8) == null:
			_box(self, Vector3(3.5,2.5,3.5), positions[i] + Vector3(0,1.25,0), Color(0.7,0.54,0.35))
	_build_river()
	_build_forest()
	_build_paths_and_props()

func _build_river() -> void:
	# Winding river represented by linked water segments with sandy banks.
	var points := [Vector3(-83,-0.75,-35),Vector3(-62,-0.75,-27),Vector3(-43,-0.75,-14),Vector3(-25,-0.75,0),Vector3(-8,-0.75,17),Vector3(12,-0.75,28),Vector3(34,-0.75,34),Vector3(58,-0.75,30),Vector3(83,-0.75,18)]
	for i in range(points.size()-1):
		var a: Vector3 = points[i]
		var b: Vector3 = points[i+1]
		var mid := (a+b)*0.5
		var length := a.distance_to(b)
		var angle := atan2(b.z-a.z,b.x-a.x)
		var water := _box(self, Vector3(length+2.5,0.22,8.5), mid, Color(0.10,0.42,0.66))
		water.rotation.y = -angle
		var bank1 := _box(self, Vector3(length+3.0,0.28,1.4), mid+Vector3(0,-0.05,5.0), Color(0.67,0.58,0.36))
		bank1.rotation.y = -angle
		var bank2 := _box(self, Vector3(length+3.0,0.28,1.4), mid+Vector3(0,-0.05,-5.0), Color(0.67,0.58,0.36))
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

func _build_hud() -> void:
	main_layer = CanvasLayer.new()
	add_child(main_layer)
	var top := PanelContainer.new()
	top.position = Vector2(12,12)
	top.custom_minimum_size = Vector2(310,92)
	main_layer.add_child(top)
	var v := VBoxContainer.new()
	top.add_child(v)
	var title := Label.new()
	title.text = "شاهنشاه  |  مدیریت قلمرو"
	title.add_theme_font_size_override("font_size",19)
	v.add_child(title)
	hud_label = Label.new()
	hud_label.add_theme_font_size_override("font_size",14)
	v.add_child(hud_label)
	var toolbar := HBoxContainer.new()
	toolbar.position = Vector2(10,112)
	main_layer.add_child(toolbar)
	_add_toolbar_button(toolbar,"ساخت‌وساز",_toggle_build_panel)
	_add_toolbar_button(toolbar,"تنظیمات",_toggle_settings_panel)
	_add_toolbar_button(toolbar,"ذخیره",_on_save_pressed)
	_add_toolbar_button(toolbar,"بارگذاری",_on_load_pressed)
	_add_toolbar_button(toolbar,"مرکز نقشه",_center_camera)
	_build_build_panel()
	_build_settings_panel()
	_build_mobile_controls()
	_refresh_hud()
	var help := Label.new()
	help.text = "کشیدن صفحه: حرکت نقشه  |  چرخ/دو انگشت: زوم"
	help.position = Vector2(12, get_viewport().get_visible_rect().size.y-34)
	main_layer.add_child(help)

func _add_toolbar_button(parent: HBoxContainer, text_value: String, callback: Callable) -> void:
	var b := Button.new()
	b.text = text_value
	b.custom_minimum_size = Vector2(90,44)
	b.pressed.connect(callback)
	parent.add_child(b)

func _build_mobile_controls() -> void:
	var pad := VBoxContainer.new()
	pad.position = Vector2(get_viewport().get_visible_rect().size.x-142, get_viewport().get_visible_rect().size.y-190)
	main_layer.add_child(pad)
	var up := Button.new()
	up.text = "▲"
	up.custom_minimum_size = Vector2(54,48)
	up.pressed.connect(_move_camera.bind(Vector2(0,-1)))
	pad.add_child(up)
	var row := HBoxContainer.new()
	pad.add_child(row)
	for item in [["◀",Vector2(-1,0)],["▼",Vector2(0,1)],["▶",Vector2(1,0)]]:
		var button := Button.new()
		button.text = item[0]
		button.custom_minimum_size = Vector2(54,48)
		button.pressed.connect(_move_camera.bind(item[1]))
		row.add_child(button)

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
	place.pressed.connect(_place_selected_building)
	v.add_child(place)
	build_panel.visible = false

func _build_settings_panel() -> void:
	settings_panel = PanelContainer.new()
	settings_panel.position = Vector2(12,166)
	settings_panel.custom_minimum_size = Vector2(280,220)
	main_layer.add_child(settings_panel)
	var v := VBoxContainer.new()
	settings_panel.add_child(v)
	var heading := Label.new()
	heading.text = "تنظیمات بازی"
	heading.add_theme_font_size_override("font_size",18)
	v.add_child(heading)
	var zoom_label := Label.new()
	zoom_label.text = "میزان زوم دوربین"
	v.add_child(zoom_label)
	var zoom := HSlider.new()
	zoom.min_value = CAMERA_MIN_ZOOM
	zoom.max_value = CAMERA_MAX_ZOOM
	zoom.value = camera_distance
	zoom.value_changed.connect(_set_zoom)
	v.add_child(zoom)
	var close := Button.new()
	close.text = "بستن"
	close.pressed.connect(func(): settings_panel.visible = false)
	v.add_child(close)
	settings_panel.visible = false

func _toggle_build_panel() -> void:
	build_panel.visible = not build_panel.visible
	settings_panel.visible = false

func _toggle_settings_panel() -> void:
	settings_panel.visible = not settings_panel.visible
	build_panel.visible = false

func _select_building(item: String) -> void:
	selected_building = item

func _place_selected_building() -> void:
	build_count += 1
	var pos := camera_pivot + Vector3(5.0+float(build_count%3)*3.5,0,5.0+float(build_count/3)*3.5)
	var colors := {"خانه":Color(0.73,0.53,0.34),"مزرعه":Color(0.35,0.58,0.25),"بازار":Color(0.76,0.65,0.42),"آسیاب":Color(0.68,0.57,0.40),"پادگان":Color(0.42,0.45,0.49),"کارگاه آهنگری":Color(0.38,0.39,0.42),"برج نگهبانی":Color(0.60,0.58,0.53)}
	var root := Node3D.new()
	root.position = pos
	add_child(root)
	_box(root,Vector3(4.0,2.8,4.0),Vector3(0,1.4,0),colors.get(selected_building,Color.SANDY_BROWN))
	_box(root,Vector3(4.6,0.45,4.6),Vector3(0,2.95,0),Color(0.35,0.19,0.12))
	build_panel.visible = false

func _set_zoom(value: float) -> void:
	camera_distance = clampf(value,CAMERA_MIN_ZOOM,CAMERA_MAX_ZOOM)
	_update_camera()

func _center_camera() -> void:
	camera_pivot = Vector3.ZERO
	_update_camera()

func _refresh_hud() -> void:
	if hud_label == null or simulation == null: return
	var r: Dictionary = simulation.resources
	hud_label.text = "چوب %d  غذا %d  سنگ %d  طلا %d\nجمعیت %d  مزرعه %d  کشتی %d" % [int(r.get("wood",0)),int(r.get("food",0)),int(r.get("stone",0)),int(r.get("gold",0)),unit_nodes.size(),simulation.farms,simulation.ships]

func _on_save_pressed() -> void:
	if simulation.save_game(): hud_label.text += "\nذخیره شد."

func _on_load_pressed() -> void:
	if simulation.load_game(): hud_label.text += "\nبارگذاری شد."

func _spawn_demo_units() -> void:
	var knight_path := VUENA+"Characters/GLB/blocky_03_knight.glb"
	for i in range(10):
		var pos := Vector3(-15.0+float(i%5)*3.0,0.08,7.0+float(i/5)*3.0)
		var unit: Node3D
		if i < 4:
			unit = _add_asset(knight_path,pos,0.95)
		if unit == null:
			unit = _make_humanoid(pos,i>=7)
		unit_nodes.append(unit)
		unit_targets.append(_next_unit_waypoint(i))
		unit_speeds.append(0.75 + float(i % 4) * 0.12)
		var legs: Array = []
		if i >= 4:
			legs = _make_limb_animation_rig(unit)
		unit_legs.append(legs)
		unit_animation_players.append(_find_animation_player(unit))
		if unit_animation_players[i] != null:
			_play_unit_animation(unit_animation_players[i], true)

func _play_unit_animation(player: AnimationPlayer, moving: bool) -> void:
	var wanted := "walk" if moving else "idle"
	for animation_name in player.get_animation_list():
		if String(animation_name).to_lower().contains(wanted):
			if player.current_animation != animation_name:
				player.play(animation_name)
			return

func _next_unit_waypoint(index: int) -> Vector3:
	var angle := world_time * 0.11 + float(index) * 2.399963
	var radius := 8.0 + float((index * 7) % 11)
	return Vector3(cos(angle) * radius, 0.08, sin(angle) * radius)

func _find_animation_player(node: Node) -> AnimationPlayer:
	for child in node.get_children():
		if child is AnimationPlayer:
			return child as AnimationPlayer
		var found := _find_animation_player(child)
		if found != null:
			return found
	return null

func _make_humanoid(pos: Vector3, soldier: bool) -> Node3D:
	var root := Node3D.new()
	root.position = pos
	add_child(root)
	var tunic := Color(0.25,0.40,0.68) if soldier else Color(0.55,0.42,0.25)
	_box(root,Vector3(0.58,0.82,0.38),Vector3(0,1.0,0),tunic)
	_box(root,Vector3(0.42,0.42,0.42),Vector3(0,1.68,0),Color(0.79,0.62,0.46))
	if soldier:
		_box(root,Vector3(0.62,0.18,0.44),Vector3(0,1.95,0),Color(0.56,0.58,0.62))
		_box(root,Vector3(0.12,1.5,0.12),Vector3(0.55,1.05,0),Color(0.62,0.64,0.68))
	else:
		_box(root,Vector3(0.72,0.16,0.44),Vector3(0,1.38,0),Color(0.38,0.28,0.18))
	return root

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
	_add_asset(VUENA+"Animals/GLB/animal_fox.glb",Vector3(34,0.1,18),1.2)
	_add_asset(VUENA+"Animals/GLB/animal_cat.glb",Vector3(-35,0.1,-15),1.0)
	_add_asset(VUENA+"Animals/GLB/animal_owl.glb",Vector3(30,2.2,-32),1.0)

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseButton:
		if event.button_index==MOUSE_BUTTON_LEFT and not event.pressed:
			dragging=false
		elif event.button_index==MOUSE_BUTTON_LEFT and event.pressed:
			dragging=true
			last_pointer=event.position
		elif event.pressed and event.button_index==MOUSE_BUTTON_WHEEL_UP:
			_set_zoom(camera_distance-3.0)
		elif event.pressed and event.button_index==MOUSE_BUTTON_WHEEL_DOWN:
			_set_zoom(camera_distance+3.0)
	elif event is InputEventMouseMotion and dragging:
		_pan_camera(event.position)
	elif event is InputEventScreenTouch:
		dragging=event.pressed
		last_pointer=event.position
	elif event is InputEventScreenDrag:
		_pan_camera(event.position)

func _pan_camera(pointer: Vector2) -> void:
	var delta := pointer-last_pointer
	last_pointer=pointer
	var scale_value := camera_distance*0.0025
	camera_pivot.x -= delta.x*scale_value
	camera_pivot.z -= delta.y*scale_value
	camera_pivot.x=clampf(camera_pivot.x,-80,80)
	camera_pivot.z=clampf(camera_pivot.z,-80,80)
	_update_camera()
