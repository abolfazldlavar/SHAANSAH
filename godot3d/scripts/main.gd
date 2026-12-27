extends Node3D
## First playable greybox for SHAHANSHAH 3D.
## All meshes are procedural placeholders; replace with authored low-poly assets.

const TILE_SIZE := 2.0
const MAP_RADIUS := 18
const CAMERA_MIN_ZOOM := 12.0
const CAMERA_MAX_ZOOM := 34.0

var camera: Camera3D
var camera_pivot := Vector3.ZERO
var camera_distance := 23.0
var dragging := false
var last_pointer := Vector2.ZERO
var selected_unit: Node3D
var hud_label: Label
var unit_nodes: Array[Node3D] = []

func _ready() -> void:
	_build_environment()
	_build_world()
	_build_camera()
	_build_hud()
	_spawn_demo_units()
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

func _build_world() -> void:
	# Large grassy island / terrain foundation.
	_box(self, Vector3(76, 1.0, 76), Vector3(0, -0.55, 0), Color(0.34, 0.56, 0.30))
	# Shoreline and surrounding water.
	var water := _box(self, Vector3(130, 0.25, 130), Vector3(0, -1.2, 0), Color(0.16, 0.43, 0.62))
	water.material_override.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	water.material_override.albedo_color.a = 0.92
	# Main keep, gatehouse and towers.
	_box(self, Vector3(7, 5, 7), Vector3(0, 2.5, 0), Color(0.66, 0.63, 0.56))
	_box(self, Vector3(8.5, 0.8, 8.5), Vector3(0, 0.35, 0), Color(0.48, 0.45, 0.40))
	for x in [-3.6, 3.6]:
		for z in [-3.6, 3.6]:
			_box(self, Vector3(1.7, 6.5, 1.7), Vector3(x, 3.25, z), Color(0.72, 0.68, 0.59))
			_box(self, Vector3(2.0, 0.65, 2.0), Vector3(x, 6.8, z), Color(0.45, 0.25, 0.19))
	# Village houses and farm plots.
	for i in range(5):
		var x := -13.0 + float(i) * 6.0
		_box(self, Vector3(3.2, 2.4, 3.2), Vector3(x, 1.2, -10), Color(0.76, 0.62, 0.43))
		_box(self, Vector3(3.8, 1.0, 3.8), Vector3(x, 2.9, -10), Color(0.48, 0.22, 0.17))
	for row in range(3):
		for col in range(4):
			_box(self, Vector3(2.2, 0.12, 2.2), Vector3(10 + col * 2.8, 0.05, -10 + row * 2.8), Color(0.43, 0.29, 0.16))
	# Stylized low-poly trees around the settlement.
	for i in range(34):
		var angle := TAU * float(i) / 34.0
		var radius := 22.0 + float(i % 3) * 2.0
		_spawn_tree(Vector3(cos(angle) * radius, 0, sin(angle) * radius))

func _spawn_tree(pos: Vector3) -> void:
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
	camera.fov = 45.0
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
	panel.custom_minimum_size = Vector2(340, 92)
	layer.add_child(panel)
	hud_label = Label.new()
	hud_label.text = "شاهنشاه | نسخه سه‌بعدی\nچوب: 120   غذا: 80   سنگ: 60\nبرای حرکت دوربین بکشید؛ برای زوم از چرخ ماوس استفاده کنید."
	hud_label.add_theme_font_size_override("font_size", 17)
	panel.add_child(hud_label)
	var hint := Label.new()
	hint.text = "نمونه اولیه سه‌بعدی — مدل‌ها و سیستم‌ها در حال جایگزینی هستند"
	hint.position = Vector2(18, 670)
	hint.add_theme_font_size_override("font_size", 15)
	layer.add_child(hint)

func _spawn_demo_units() -> void:
	for i in range(4):
		var unit := Node3D.new()
		unit.position = Vector3(-7.0 + i * 2.2, 0.2, 5.5)
		add_child(unit)
		_box(unit, Vector3(0.65, 1.2, 0.55), Vector3(0, 0.7, 0), Color(0.23, 0.35, 0.68))
		_box(unit, Vector3(0.55, 0.55, 0.55), Vector3(0, 1.55, 0), Color(0.83, 0.66, 0.48))
		unit_nodes.append(unit)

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
	var scale := camera_distance * 0.0025
	camera_pivot.x -= delta.x * scale
	camera_pivot.z -= delta.y * scale
	_update_camera()
