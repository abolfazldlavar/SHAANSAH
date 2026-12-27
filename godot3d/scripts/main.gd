extends Node3D
## First playable greybox for SHAHANSHAH 3D.
## Real CC0 glTF/GLB assets are loaded from the pinned asset submodules.
## Procedural meshes remain as safe fallbacks if an asset cannot import.

const CAMERA_MIN_ZOOM := 12.0
const CAMERA_MAX_ZOOM := 34.0
const KAYKIT := "res://assets/kaykit/addons/kaykit_medieval_hexagon_pack/Assets/gltf/"
const VUENA := "res://assets/vuena/"
const SettlementSimulation = preload("res://scripts/settlement_simulation.gd")
const FarmAndHarbor = preload("res://scripts/farm_and_harbor.gd")

var camera: Camera3D
var camera_pivot := Vector3.ZERO
var camera_distance := 23.0
var dragging := false
var last_pointer := Vector2.ZERO
var hud_label: Label
var simulation
var unit_nodes: Array[Node3D] = []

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

func _build_environment() -> void:
	var world_env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_SKY
	environment.sky = Sky.new()
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	environment.ambient_light_color = Color(0.72, 0.79, 0.88)
	environment.ambient_light_energy = 0.7
	environment.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	world_env.environment = environment
	add_child(world_env)
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-52, -35, 0)
	sun.light_energy = 1.15
	sun.shadow_enabled = true
	add_child(sun)

func _mat(color: Color) -> StandardMaterial3D:
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.roughness = 1.0
	return material

func _box(parent: Node3D, size: Vector3, pos: Vector3, color: Color) -> MeshInstance3D:
	var mesh_instance := MeshInstance3D.new()
	var mesh := BoxMesh.new()
	mesh.size = size
	mesh_instance.mesh = mesh
	mesh_instance.position = pos
	mesh_instance.material_override = _mat(color)
	parent.add_child(mesh_instance)
	return mesh_instance

func _add_asset(path: String, position: Vector3, scale_value: float = 1.0) -> Node3D:
	var packed := load(path) as PackedScene
	if packed == null:
		push_warning("Could not import asset: " + path)
		return null
	var instance := packed.instantiate() as Node3D
	if instance == null:
		push_warning("Asset root is not Node3D: " + path)
		return null
	instance.position = position
	instance.scale = Vector3.ONE * scale_value
	add_child(instance)
	return instance

func _build_world() -> void:
	_box(self, Vector3(76, 1.0, 76), Vector3(0, -0.55, 0), Color(0.34, 0.56, 0.30))
	var water := _box(self, Vector3(130, 0.25, 130), Vector3(0, -1.2, 0), Color(0.16, 0.43, 0.62))
	water.material_override.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	water.material_override.albedo_color.a = 0.92

	# Imported KayKit CC0 medieval buildings, with procedural fallback.
	var castle := _add_asset(KAYKIT + "buildings/green/building_castle_green.gltf", Vector3(0, 0, 0), 2.2)
	if castle == null:
		_box(self, Vector3(7, 5, 7), Vector3(0, 2.5, 0), Color(0.66, 0.63, 0.56))
		_box(self, Vector3(8.5, 0.8, 8.5), Vector3(0, 0.35, 0), Color(0.48, 0.45, 0.40))

	var building_paths := [
		"buildings/green/building_home_A_green.gltf",
		"buildings/green/building_home_B_green.gltf",
		"buildings/green/building_lumbermill_green.gltf",
		"buildings/green/building_market_green.gltf",
		"buildings/green/building_windmill_green.gltf",
		"buildings/green/building_barracks_green.gltf",
		"buildings/green/building_blacksmith_green.gltf",
		"buildings/green/building_archeryrange_green.gltf"
	]
	var positions := [
		Vector3(-13, 0, -10), Vector3(-7, 0, -10),
		Vector3(8, 0, -12), Vector3(14, 0, -8),
		Vector3(13, 0, 1), Vector3(-13, 0, 9),
		Vector3(-7, 0, 12), Vector3(8, 0, 12)
	]
	for i in range(building_paths.size()):
		if _add_asset(KAYKIT + building_paths[i], positions[i], 1.8) == null:
			_box(self, Vector3(3.2, 2.4, 3.2), positions[i] + Vector3(0, 1.2, 0), Color(0.76, 0.62, 0.43))

	# Use actual KayKit low-poly nature models around the settlement.
	for i in range(34):
		var angle := TAU * float(i) / 34.0
		var radius := 23.0 + float(i % 4) * 1.7
		var tree_name := "tree_single_A.gltf" if i % 2 == 0 else "tree_single_B.gltf"
		var tree_path := KAYKIT + "decoration/nature/" + tree_name
		if _add_asset(tree_path, Vector3(cos(angle) * radius, 0, sin(angle) * radius), 2.0) == null:
			_spawn_tree_fallback(Vector3(cos(angle) * radius, 0, sin(angle) * radius))
	# Low-poly rocks and hills make the island edge feel less like a flat test plane.
	for i in range(12):
		var angle := TAU * float(i) / 12.0
		var rock_name: String = ["rock_single_A.gltf", "rock_single_B.gltf", "rock_single_C.gltf"][i % 3]
		_add_asset(KAYKIT + "decoration/nature/" + rock_name, Vector3(cos(angle) * 31.0, -0.15, sin(angle) * 31.0), 1.7)
	_add_asset(KAYKIT + "decoration/nature/hill_single_A.gltf", Vector3(-29, -0.1, -24), 2.2)
	_add_asset(KAYKIT + "decoration/nature/hill_single_B.gltf", Vector3(28, -0.1, 23), 2.0)

func _spawn_tree_fallback(pos: Vector3) -> void:
	var tree := Node3D.new()
	tree.position = pos
	add_child(tree)
	_box(tree, Vector3(0.65, 2.2, 0.65), Vector3(0, 1.1, 0), Color(0.34, 0.22, 0.13))
	var crown := MeshInstance3D.new()
	var cone := PrismMesh.new()
	cone.size = Vector3(3.1, 3.5, 3.1)
	crown.mesh = cone
	crown.position = Vector3(0, 3.0, 0)
	crown.material_override = _mat(Color(0.19, 0.42, 0.23))
	tree.add_child(crown)

func _build_camera() -> void:
	camera = Camera3D.new()
	camera.projection = Camera3D.PROJECTION_ORTHOGONAL
	camera.size = camera_distance
	add_child(camera)

func _update_camera() -> void:
	if camera == null:
		return
	camera.size = camera_distance
	camera.position = camera_pivot + Vector3(camera_distance * 0.72, camera_distance * 0.82, camera_distance * 0.72)
	camera.look_at(camera_pivot, Vector3.UP)

func _build_hud() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	var panel := PanelContainer.new()
	panel.position = Vector2(18, 18)
	panel.custom_minimum_size = Vector2(350, 560)
	layer.add_child(panel)
	var scroll := ScrollContainer.new()
	scroll.custom_minimum_size = Vector2(320, 520)
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	panel.add_child(scroll)
	var content := VBoxContainer.new()
	content.add_theme_constant_override("separation", 6)
	scroll.add_child(content)
	hud_label = Label.new()
	hud_label.add_theme_font_size_override("font_size", 15)
	content.add_child(hud_label)
	_add_action_button(content, "جمع‌آوری چوب +۱۰", _on_gather_pressed)
	_add_action_button(content, "فروش ۲۰ چوب ← ۵ طلا", _on_trade_wood_pressed)
	_add_action_button(content, "فروش ۲۰ غذا ← ۵ طلا", _on_trade_food_pressed)
	_add_action_button(content, "احداث مزرعه", _on_farm_pressed)
	_add_action_button(content, "خرید گوسفند", _on_sheep_pressed)
	_add_action_button(content, "ساخت کشتی", _on_ship_pressed)
	_add_action_button(content, "سوار کردن مسافر", _on_board_pressed)
	_add_action_button(content, "پیاده کردن مسافر", _on_disembark_pressed)
	_add_action_button(content, "ذخیره بازی", _on_save_pressed)
	_add_action_button(content, "بارگذاری ذخیره", _on_load_pressed)
	_refresh_hud()
	var hint := Label.new()
	hint.text = "دارایی‌های سه‌بعدی CC0 بارگذاری شده از GitHub"
	hint.position = Vector2(18, 670)
	hint.add_theme_font_size_override("font_size", 15)
	layer.add_child(hint)

func _add_action_button(parent: VBoxContainer, title: String, callback: Callable) -> void:
	var button := Button.new()
	button.text = title
	button.custom_minimum_size = Vector2(280, 38)
	button.pressed.connect(callback)
	parent.add_child(button)

func _refresh_hud() -> void:
	if hud_label == null or simulation == null:
		return
	var r: Dictionary = simulation.resources
	hud_label.text = "شاهنشاه | قلمرو سه‌بعدی\nچوب %d  غذا %d  سنگ %d  طلا %d\nمزرعه %d  گوسفند %d  گاو %d\nکشتی %d  مسافر %d/%d" % [
		int(r.get("wood", 0)), int(r.get("food", 0)), int(r.get("stone", 0)), int(r.get("gold", 0)),
		simulation.farms, simulation.sheep, simulation.cows,
		simulation.ships, simulation.passengers, simulation.ships * simulation.ship_capacity
	]

func _on_gather_pressed() -> void:
	simulation.gather_wood(10)

func _on_trade_wood_pressed() -> void:
	if not simulation.trade_wood_for_gold():
		hud_label.text += "\nبرای معامله ۲۰ چوب لازم است."

func _on_trade_food_pressed() -> void:
	if not simulation.trade_food_for_gold():
		hud_label.text += "\nبرای معامله ۲۰ غذا لازم است."

func _on_farm_pressed() -> void:
	if not simulation.build_farm():
		hud_label.text += "\nمنابع کافی برای ساخت مزرعه نیست."

func _on_sheep_pressed() -> void:
	if not simulation.buy_sheep():
		hud_label.text += "\nبرای خرید گوسفند طلا یا غذا کافی نیست."

func _on_ship_pressed() -> void:
	if not simulation.build_ship():
		hud_label.text += "\nبرای ساخت کشتی چوب یا سنگ کافی نیست."


func _on_board_pressed() -> void:
	if not simulation.board_passenger():
		hud_label.text += "\nکشتی موجود نیست یا ظرفیت آن تکمیل شده."

func _on_disembark_pressed() -> void:
	if not simulation.disembark_passenger():
		hud_label.text += "\nمسافری برای پیاده شدن وجود ندارد."

func _on_save_pressed() -> void:
	if simulation.save_game():
		hud_label.text += "\nبازی ذخیره شد."
	else:
		hud_label.text += "\nذخیره‌سازی ناموفق بود."


func _on_load_pressed() -> void:
	if simulation.load_game():
		hud_label.text += "\nذخیره قبلی بارگذاری شد."
	else:
		hud_label.text += "\nفایل ذخیره‌ای پیدا نشد."

func _spawn_demo_units() -> void:
	# Rigged knight model from the CC0 Vuena starter pack.
	var knight_path := VUENA + "Characters/GLB/blocky_03_knight.glb"
	for i in range(4):
		var unit := _add_asset(knight_path, Vector3(-7.0 + i * 2.2, 0.2, 5.5), 1.0)
		if unit == null:
			unit = Node3D.new()
			unit.position = Vector3(-7.0 + i * 2.2, 0.2, 5.5)
			add_child(unit)
			_box(unit, Vector3(0.65, 1.2, 0.55), Vector3(0, 0.7, 0), Color(0.23, 0.35, 0.68))
			_box(unit, Vector3(0.55, 0.55, 0.55), Vector3(0, 1.55, 0), Color(0.83, 0.66, 0.48))
		unit_nodes.append(unit)


func _spawn_wildlife() -> void:
	# Real CC0 Vuena GLB wildlife models; farm livestock is a separate asset task.
	_add_asset(VUENA + "Animals/GLB/animal_fox.glb", Vector3(22, 0.1, 8), 1.2)
	_add_asset(VUENA + "Animals/GLB/animal_cat.glb", Vector3(-18, 0.1, -3), 1.0)
	_add_asset(VUENA + "Animals/GLB/animal_owl.glb", Vector3(18, 2.2, -18), 1.0)

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseButton:
		if event.button_index == MOUSE_BUTTON_LEFT:
			dragging = event.pressed
			last_pointer = event.position
		elif event.pressed and event.button_index == MOUSE_BUTTON_WHEEL_UP:
			camera_distance = max(CAMERA_MIN_ZOOM, camera_distance - 2.0)
			_update_camera()
		elif event.pressed and event.button_index == MOUSE_BUTTON_WHEEL_DOWN:
			camera_distance = min(CAMERA_MAX_ZOOM, camera_distance + 2.0)
			_update_camera()
	elif event is InputEventMouseMotion and dragging:
		_pan_camera(event.position)
	elif event is InputEventScreenTouch:
		dragging = event.pressed
		last_pointer = event.position
	elif event is InputEventScreenDrag:
		_pan_camera(event.position)

func _pan_camera(pointer: Vector2) -> void:
	var delta := pointer - last_pointer
	last_pointer = pointer
	var scale_value := camera_distance * 0.0025
	camera_pivot.x -= delta.x * scale_value
	camera_pivot.z -= delta.y * scale_value
	_update_camera()
