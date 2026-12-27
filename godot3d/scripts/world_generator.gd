extends Node3D
## Deterministic, gameplay-aware island continent for SHAANSAH.

const PixelSpriteLibrary = preload("res://scripts/pixel_sprite_library.gd")

const NAV_GRID_STEP := 4.0
const NAV_GRID_COUNT := 57
## Heightfield, biome masks, collision, river, waterfall, volcano, caves and POIs
## are generated from one seed so visuals and world queries stay consistent.

const WORLD_SEED := 14052026
const GRID_CELLS := 128
const WORLD_SIZE := 224.0
const HALF_SIZE := WORLD_SIZE * 0.5
const SEA_LEVEL := -1.25

var _noise := FastNoiseLite.new()
var _heights := PackedFloat32Array()
var _river_points: Array[Vector2] = [
	Vector2(-96.0, -42.0), Vector2(-72.0, -34.0), Vector2(-48.0, -21.0),
	Vector2(-22.0, -7.0), Vector2(4.0, 9.0), Vector2(29.0, 24.0),
	Vector2(54.0, 40.0), Vector2(82.0, 55.0)
]
var points_of_interest: Array[Dictionary] = []
var resource_nodes: Array[Dictionary] = []
var encounter_sites: Array[Dictionary] = []
var biome_counts: Dictionary = {}
var external_asset_paths: Array[String] = []
var navigation_grid: AStar3D

func _ready() -> void:
	_scan_external_assets()
	_noise.seed = WORLD_SEED
	_noise.frequency = 0.026
	_noise.fractal_octaves = 5
	_noise.fractal_lacunarity = 2.0
	_noise.fractal_gain = 0.48
	_build_heightfield()
	_build_navigation_graph()
	_build_ocean()
	_build_coastal_islets()
	_build_river()
	_build_roads_and_bridges()
	_build_mountain_landmarks()
	_build_forest_belts()
	_build_external_nature_variants()
	_build_biome_flora()
	_build_desert_dunes()
	_build_rock_fields()
	_build_points_of_interest()
	_build_resource_deposits()
	_build_enemy_camps()

func _scan_external_assets() -> void:
	external_asset_paths.clear()
	_scan_external_directory("res://assets/external/quaternius_nature")
	_scan_external_directory("res://assets/external/converted")

func _scan_external_directory(directory_path: String) -> void:
	var directory := DirAccess.open(directory_path)
	if directory == null:
		return
	for filename in directory.get_files():
		var lower := filename.to_lower()
		if lower.ends_with(".glb") or lower.ends_with(".gltf") or lower.ends_with(".fbx"):
			external_asset_paths.append(directory_path.path_join(filename))
	for child_directory in directory.get_directories():
		_scan_external_directory(directory_path.path_join(child_directory))

func _find_external_asset_path(keyword: String) -> String:
	for asset_path in external_asset_paths:
		if asset_path.get_file().to_lower().contains(keyword.to_lower()):
			return asset_path
	return ""

func _add_external_pixel_asset(asset_path: String, position: Vector3, scale_value: float, parent: Node = null) -> Sprite3D:
	if asset_path.is_empty():
		return null
	var sprite := PixelSpriteLibrary.create_static_sprite(asset_path.get_file().get_basename())
	if sprite == null:
		return null
	var sprite_height_offset := sprite.position.y
	var target_parent: Node = self if parent == null else parent
	sprite.position = Vector3(position.x,position.y + sprite_height_offset * scale_value,position.z)
	sprite.scale = Vector3.ONE * scale_value
	target_parent.add_child(sprite)
	return sprite

func _add_external_pixel_prop(keyword: String, position: Vector3, scale_value: float, parent: Node = null) -> Sprite3D:
	return _add_external_pixel_asset(_find_external_asset_path(keyword),position,scale_value,parent)

func get_external_scene(keyword: String) -> PackedScene:
	var asset_path := _find_external_asset_path(keyword)
	if asset_path.is_empty():
		return null
	return load(asset_path) as PackedScene

func _find_mesh_recursive(node: Node) -> Mesh:
	if node is MeshInstance3D and (node as MeshInstance3D).mesh != null:
		return (node as MeshInstance3D).mesh
	for child in node.get_children():
		var found := _find_mesh_recursive(child)
		if found != null:
			return found
	return null

func _find_external_mesh(keyword: String) -> Mesh:
	var packed := get_external_scene(keyword)
	if packed == null:
		return null
	var instance := packed.instantiate()
	var found := _find_mesh_recursive(instance)
	instance.free()
	return found

func spawn_external_prop(keyword: String, position: Vector3, scale_value: float = 1.0) -> Node3D:
	var pixel_prop := _add_external_pixel_prop(keyword,position,scale_value)
	if pixel_prop != null:
		return pixel_prop
	var packed := get_external_scene(keyword)
	if packed == null:
		return null
	var instance := packed.instantiate() as Node3D
	if instance == null:
		return null
	instance.position = position
	instance.scale = Vector3.ONE * scale_value
	add_child(instance)
	return instance

func get_walk_height_at(x: float, z: float) -> float:
	var height := get_height_at(x,z)
	if Vector2(x-4.0,z-9.0).length() <= 5.8:
		height += 1.3
	return height

func get_height_at(x: float, z: float) -> float:
	if _heights.is_empty():
		return _height_formula(x, z)
	var gx := clampi(roundi((x + HALF_SIZE) / WORLD_SIZE * GRID_CELLS), 0, GRID_CELLS)
	var gz := clampi(roundi((z + HALF_SIZE) / WORLD_SIZE * GRID_CELLS), 0, GRID_CELLS)
	return _heights[gz * (GRID_CELLS + 1) + gx]

func get_biome_at(x: float, z: float) -> String:
	var h := get_height_at(x, z)
	var radius := Vector2(x, z).length()
	if radius > 98.0:
		return "ساحل"
	if Vector2(x - 68.0, z + 62.0).length() < 25.0:
		return "آتشفشانی"
	if h > 15.0:
		return "قله‌های برفی"
	if h > 8.0:
		return "کوهستان"
	if x < -28.0 and z < 22.0:
		return "جنگل کهن"
	if x > 44.0 and z > 18.0:
		return "باتلاق"
	if x < -25.0 and z > 62.0:
		return "بیابان سنگی"
	if z > 60.0:
		return "دشت مرتفع"
	return "چمنزار"

func get_region_at(x: float, z: float) -> String:
	var biome := get_biome_at(x, z)
	match biome:
		"آتشفشانی": return "قلب آتش"
		"قله‌های برفی", "کوهستان": return "تاج یخ"
		"جنگل کهن": return "جنگل‌های شاهی"
		"باتلاق": return "مرداب خاموش"
		"دشت مرتفع": return "دشت‌های دوردست"
		"بیابان سنگی": return "بیابان سرخ"
		"ساحل": return "سواحل جنوبی"
		_: return "دره پادشاهی"

func _height_formula(x: float, z: float) -> float:
	var broad := _noise.get_noise_2d(x, z) * 2.1
	var detail := _noise.get_noise_2d(x * 2.7 + 31.0, z * 2.7 - 17.0) * 0.55
	var h := 0.35 + broad + detail
	h += _peak(x, z, -70.0, -66.0, 23.0, 18.0)
	h += _peak(x, z, -78.0, 35.0, 18.0, 22.0)
	h += _peak(x, z, 35.0, 79.0, 13.0, 24.0)
	var volcano_distance := Vector2(x - 68.0, z + 62.0).length()
	h += 17.0 * exp(-volcano_distance / 17.0) - 5.0 * exp(-volcano_distance / 4.5)
	var river_distance := _distance_to_river(Vector2(x, z))
	h -= 2.2 * (1.0 - smoothstep(2.0, 9.0, river_distance))
	var coast := 1.0 - smoothstep(82.0, 110.0, Vector2(x * 0.98, z * 1.02).length())
	return lerpf(SEA_LEVEL - 0.8, h, coast)

func _peak(x: float, z: float, px: float, pz: float, height: float, spread: float) -> float:
	var d := Vector2(x - px, z - pz).length()
	return height * exp(-(d * d) / (2.0 * spread * spread))

func _distance_to_river(point: Vector2) -> float:
	var best := 10000.0
	for i in range(_river_points.size() - 1):
		var a := _river_points[i]
		var b := _river_points[i + 1]
		var ab := b - a
		var t := clampf((point - a).dot(ab) / maxf(ab.length_squared(), 0.001), 0.0, 1.0)
		best = minf(best, point.distance_to(a + ab * t))
	return best

func _build_heightfield() -> void:
	var vertices := PackedVector3Array()
	var normals := PackedVector3Array()
	var colors := PackedColorArray()
	var uvs := PackedVector2Array()
	var indices := PackedInt32Array()
	vertices.resize((GRID_CELLS + 1) * (GRID_CELLS + 1))
	normals.resize(vertices.size())
	colors.resize(vertices.size())
	uvs.resize(vertices.size())
	_heights.resize(vertices.size())
	var step := WORLD_SIZE / float(GRID_CELLS)
	for z in range(GRID_CELLS + 1):
		for x in range(GRID_CELLS + 1):
			var wx := -HALF_SIZE + float(x) * step
			var wz := -HALF_SIZE + float(z) * step
			var index := z * (GRID_CELLS + 1) + x
			var h := _height_formula(wx, wz)
			_heights[index] = h
			vertices[index] = Vector3(wx, h, wz)
			var left_h := _height_formula(wx - step, wz)
			var right_h := _height_formula(wx + step, wz)
			var back_h := _height_formula(wx, wz - step)
			var front_h := _height_formula(wx, wz + step)
			normals[index] = Vector3(left_h - right_h, step * 2.0, back_h - front_h).normalized()
			colors[index] = Color(float(_terrain_tile_id(wx, wz, h)) / 7.0, 0.0, 0.0, 1.0)
			uvs[index] = Vector2(wx / 6.0, wz / 6.0)
	for z in range(GRID_CELLS):
		for x in range(GRID_CELLS):
			var a := z * (GRID_CELLS + 1) + x
			var b := a + 1
			var c := a + GRID_CELLS + 1
			var d := c + 1
			indices.append_array(PackedInt32Array([a, c, b, b, c, d]))
	var arrays: Array = []
	arrays.resize(Mesh.ARRAY_MAX)
	arrays[Mesh.ARRAY_VERTEX] = vertices
	arrays[Mesh.ARRAY_NORMAL] = normals
	arrays[Mesh.ARRAY_COLOR] = colors
	arrays[Mesh.ARRAY_TEX_UV] = uvs
	arrays[Mesh.ARRAY_INDEX] = indices
	var terrain_mesh := ArrayMesh.new()
	terrain_mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
	var terrain_shader := Shader.new()
	terrain_shader.code = """
shader_type spatial;
render_mode diffuse_burley, specular_schlick_ggx;
uniform sampler2D biome_atlas : source_color, filter_nearest, repeat_disable;
varying float biome_id;
void vertex() {
	biome_id = COLOR.r;
}
void fragment() {
	float tile_id = floor(biome_id * 7.0 + 0.5);
	vec2 tile_uv = fract(UV);
	vec2 atlas_uv = vec2((tile_id + tile_uv.x) / 8.0, tile_uv.y);
	ALBEDO = texture(biome_atlas, atlas_uv).rgb;
	ROUGHNESS = 0.98;
}
"""
	var terrain_material := ShaderMaterial.new()
	terrain_material.shader = terrain_shader
	terrain_material.set_shader_parameter("biome_atlas", load("res://assets/world/biome_atlas.svg"))
	var terrain := MeshInstance3D.new()
	terrain.mesh = terrain_mesh
	terrain.material_override = terrain_material
	terrain.name = "ContinentHeightfield"
	add_child(terrain)
	var body := StaticBody3D.new()
	body.name = "TerrainCollision"
	body.scale = Vector3(step, 1.0, step)
	var collision := CollisionShape3D.new()
	var shape := HeightMapShape3D.new()
	shape.map_width = GRID_CELLS + 1
	shape.map_depth = GRID_CELLS + 1
	shape.map_data = _heights
	collision.shape = shape
	body.add_child(collision)
	add_child(body)

func _terrain_tile_id(x: float, z: float, height: float) -> int:
	if Vector2(x - 68.0, z + 62.0).length() < 25.0: return 5
	if height > 17.0: return 4
	if height > 8.0: return 3
	if Vector2(x, z).length() > 88.0: return 2
	if x > 44.0 and z > 18.0: return 6
	if x < -28.0 and z < 22.0: return 7
	if _distance_to_river(Vector2(x, z)) < 8.0: return 1
	return 0

func _build_navigation_graph() -> void:
	navigation_grid = AStar3D.new()
	for gx in range(NAV_GRID_COUNT):
		for gz in range(NAV_GRID_COUNT):
			var x := -HALF_SIZE + float(gx) * NAV_GRID_STEP
			var z := -HALF_SIZE + float(gz) * NAV_GRID_STEP
			var height := get_height_at(x,z)
			var bridge_zone := Vector2(x-4.0,z-9.0).length() <= 7.0
			if height <= SEA_LEVEL + 0.55 and not bridge_zone:
				continue
			if bridge_zone:
				height += 1.3
			var slope_x := absf(get_height_at(x+2.0,z)-get_height_at(x-2.0,z))
			var slope_z := absf(get_height_at(x,z+2.0)-get_height_at(x,z-2.0))
			if maxf(slope_x,slope_z) > 5.2:
				continue
			var point_id := gx * NAV_GRID_COUNT + gz
			navigation_grid.add_point(point_id,Vector3(x,height,z))
	var offsets := [Vector2i(1,0),Vector2i(0,1),Vector2i(1,1),Vector2i(1,-1)]
	for gx in range(NAV_GRID_COUNT):
		for gz in range(NAV_GRID_COUNT):
			var point_id := gx * NAV_GRID_COUNT + gz
			if not navigation_grid.has_point(point_id):
				continue
			var point_position := navigation_grid.get_point_position(point_id)
			for offset in offsets:
				var nx: int = gx + int(offset.x)
				var nz: int = gz + int(offset.y)
				if nx < 0 or nx >= NAV_GRID_COUNT or nz < 0 or nz >= NAV_GRID_COUNT:
					continue
				var neighbour_id: int = nx * NAV_GRID_COUNT + nz
				if not navigation_grid.has_point(neighbour_id):
					continue
				var neighbour_position := navigation_grid.get_point_position(neighbour_id)
				if absf(point_position.y-neighbour_position.y) <= 4.2:
					navigation_grid.connect_points(point_id,neighbour_id,true)

func _nearest_navigation_point(position: Vector3) -> int:
	if navigation_grid == null:
		return -1
	var gx := clampi(roundi((position.x + HALF_SIZE) / NAV_GRID_STEP),0,NAV_GRID_COUNT-1)
	var gz := clampi(roundi((position.z + HALF_SIZE) / NAV_GRID_STEP),0,NAV_GRID_COUNT-1)
	var best_id := -1
	var best_distance := 1.0e20
	for radius in range(0,7):
		for dx in range(-radius,radius+1):
			for dz in range(-radius,radius+1):
				if radius > 0 and abs(dx) != radius and abs(dz) != radius:
					continue
				var nx := gx + dx
				var nz := gz + dz
				if nx < 0 or nx >= NAV_GRID_COUNT or nz < 0 or nz >= NAV_GRID_COUNT:
					continue
				var point_id := nx * NAV_GRID_COUNT + nz
				if not navigation_grid.has_point(point_id):
					continue
				var candidate := navigation_grid.get_point_position(point_id)
				var distance := Vector2(candidate.x-position.x,candidate.z-position.z).length() + absf(candidate.y-position.y)*0.35
				if distance < best_distance:
					best_distance = distance
					best_id = point_id
		if best_id >= 0:
			break
	return best_id

func find_path(start: Vector3, destination: Vector3) -> PackedVector3Array:
	var result := PackedVector3Array()
	if navigation_grid == null:
		result.append(destination)
		return result
	var start_id := _nearest_navigation_point(start)
	var end_id := _nearest_navigation_point(destination)
	if start_id < 0 or end_id < 0:
		return result
	var ids := navigation_grid.get_id_path(start_id,end_id)
	if ids.is_empty():
		return result
	for point_id in ids:
		result.append(navigation_grid.get_point_position(point_id))
	var grounded_destination := Vector3(destination.x,get_walk_height_at(destination.x,destination.z),destination.z)
	if result.is_empty() or result[result.size()-1].distance_to(grounded_destination) > 1.4:
		result.append(grounded_destination)
	return result

func _build_ocean() -> void:
	var water := MeshInstance3D.new()
	var plane := PlaneMesh.new()
	plane.size = Vector2(330.0, 330.0)
	water.mesh = plane
	water.position.y = SEA_LEVEL
	var material := StandardMaterial3D.new()
	material.albedo_color = Color(0.035, 0.22, 0.36, 0.92)
	material.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	material.roughness = 0.22
	material.metallic = 0.08
	water.material_override = material
	water.name = "SurroundingOcean"
	add_child(water)

func _build_coastal_islets() -> void:
	var locations := [Vector3(119.0,SEA_LEVEL,-42.0),Vector3(-124.0,SEA_LEVEL,-18.0),Vector3(28.0,SEA_LEVEL,126.0),Vector3(-58.0,SEA_LEVEL,119.0)]
	for i in range(locations.size()):
		var island := Node3D.new()
		island.name = "CoastalIslet_%d" % i
		island.position = locations[i]
		add_child(island)
		var rock := MeshInstance3D.new()
		var rock_mesh := CylinderMesh.new()
		rock_mesh.top_radius = 7.0 + float(i % 2)
		rock_mesh.bottom_radius = 10.0 + float(i % 3)
		rock_mesh.height = 5.0
		rock.mesh = rock_mesh
		rock.position.y = 2.5
		rock.material_override = _material(Color(0.38,0.36,0.31))
		island.add_child(rock)
		var turf := MeshInstance3D.new()
		var turf_mesh := CylinderMesh.new()
		turf_mesh.top_radius = 7.0
		turf_mesh.bottom_radius = 7.0
		turf_mesh.height = 0.65
		turf.mesh = turf_mesh
		turf.position.y = 5.1
		turf.material_override = _material(Color(0.25,0.39,0.18))
		island.add_child(turf)
		for tree_index in range(3):
			var tree := MeshInstance3D.new()
			var crown := CylinderMesh.new()
			crown.top_radius = 0.02
			crown.bottom_radius = 1.8
			crown.height = 4.2
			tree.mesh = crown
			tree.position = Vector3(float(tree_index - 1) * 3.2,7.4,0.0)
			tree.material_override = _material(Color(0.15,0.32,0.13))
			island.add_child(tree)

func _build_river() -> void:
	for i in range(_river_points.size() - 1):
		var a := _river_points[i]
		var b := _river_points[i + 1]
		var mid := (a + b) * 0.5
		var length := a.distance_to(b) + 1.0
		var angle := atan2(b.y - a.y, b.x - a.x)
		var segment := MeshInstance3D.new()
		var mesh := BoxMesh.new()
		mesh.size = Vector3(length, 0.18, 5.8)
		segment.mesh = mesh
		segment.position = Vector3(mid.x, get_height_at(mid.x, mid.y) + 0.22, mid.y)
		segment.rotation.y = -angle
		segment.material_override = _water_material()
		add_child(segment)
	_build_waterfall(Vector3(38.0, 0.0, 25.0))

func _water_material() -> StandardMaterial3D:
	var material := StandardMaterial3D.new()
	material.albedo_color = Color(0.12, 0.48, 0.72, 0.88)
	material.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	material.roughness = 0.18
	material.metallic = 0.05
	return material

func _build_waterfall(base: Vector3) -> void:
	var top := get_height_at(base.x, base.z) + 8.0
	var sheet := MeshInstance3D.new()
	var plane := PlaneMesh.new()
	plane.size = Vector2(9.0, 15.0)
	sheet.mesh = plane
	sheet.position = Vector3(base.x, top - 7.5, base.z)
	sheet.rotation_degrees.x = 90.0
	sheet.material_override = _water_material()
	sheet.name = "GreatWaterfall"
	add_child(sheet)
	var cliff := MeshInstance3D.new()
	var cliff_mesh := BoxMesh.new()
	cliff_mesh.size = Vector3(14.0,16.0,2.4)
	cliff.mesh = cliff_mesh
	cliff.position = Vector3(base.x,top-7.5,base.z-1.7)
	cliff.material_override = _material(Color(0.31,0.33,0.32))
	add_child(cliff)
	var pool := MeshInstance3D.new()
	var pool_mesh := CylinderMesh.new()
	pool_mesh.top_radius = 8.0
	pool_mesh.bottom_radius = 8.0
	pool_mesh.height = 0.22
	pool.mesh = pool_mesh
	pool.position = Vector3(base.x, get_height_at(base.x, base.z) + 0.2, base.z + 7.0)
	pool.material_override = _water_material()
	add_child(pool)

func _build_roads_and_bridges() -> void:
	var routes := [
		[Vector2(0.0,0.0),Vector2(8.0,18.0),Vector2(22.0,62.0)],
		[Vector2(-4.0,-2.0),Vector2(-28.0,-8.0),Vector2(-48.0,-8.0)],
		[Vector2(5.0,-4.0),Vector2(34.0,-28.0),Vector2(58.0,-48.0)],
		[Vector2(4.0,6.0),Vector2(38.0,24.0),Vector2(72.0,48.0)]
	]
	for route in routes:
		for i in range(route.size()-1):
			var a: Vector2 = route[i]
			var b: Vector2 = route[i+1]
			var mid := (a+b)*0.5
			var segment := MeshInstance3D.new()
			var mesh := BoxMesh.new()
			mesh.size = Vector3(a.distance_to(b)+1.0,0.16,2.1)
			segment.mesh = mesh
			segment.position = Vector3(mid.x,(get_height_at(a.x,a.y)+get_height_at(b.x,b.y))*0.5+0.12,mid.y)
			segment.rotation.y = -atan2(b.y-a.y,b.x-a.x)
			segment.material_override = _material(Color(0.47,0.37,0.25))
			add_child(segment)
	var bridge := MeshInstance3D.new()
	var deck := BoxMesh.new()
	deck.size = Vector3(12.0,0.55,6.2)
	bridge.mesh = deck
	bridge.position = Vector3(4.0,get_height_at(4.0,9.0)+1.0,9.0)
	bridge.rotation.y = -atan2(15.0,25.0) + PI * 0.5
	bridge.material_override = _material(Color(0.36,0.24,0.14))
	add_child(bridge)
	for x in [-4.5,4.5]:
		for z in [-2.0,2.0]:
			var pier := MeshInstance3D.new()
			var pier_mesh := CylinderMesh.new()
			pier_mesh.top_radius = 0.48
			pier_mesh.bottom_radius = 0.62
			pier_mesh.height = 2.2
			pier.mesh = pier_mesh
			pier.position = bridge.position + Vector3(x,-1.25,z)
			pier.material_override = _material(Color(0.38,0.38,0.35))
			add_child(pier)

func _build_mountain_landmarks() -> void:
	_add_volcano(Vector3(68.0, get_height_at(68.0, -62.0), -62.0))
	_add_peak(Vector3(-70.0, get_height_at(-70.0, -66.0), -66.0), 23.0, 13.0, Color(0.66, 0.69, 0.72))
	_add_peak(Vector3(-78.0, get_height_at(-78.0, 35.0), 35.0), 19.0, 11.0, Color(0.47, 0.49, 0.47))
	_add_peak(Vector3(35.0, get_height_at(35.0, 79.0), 79.0), 14.0, 9.0, Color(0.49, 0.46, 0.39))

func _add_peak(pos: Vector3, height: float, radius: float, color: Color) -> void:
	var peak := MeshInstance3D.new()
	var mesh := CylinderMesh.new()
	mesh.top_radius = 0.8
	mesh.bottom_radius = radius
	mesh.height = height
	mesh.radial_segments = 8
	peak.mesh = mesh
	peak.position = pos + Vector3(0.0, height * 0.5, 0.0)
	peak.material_override = _material(color)
	add_child(peak)
	var snow := MeshInstance3D.new()
	var cap := CylinderMesh.new()
	cap.top_radius = 0.02
	cap.bottom_radius = radius * 0.46
	cap.height = height * 0.38
	snow.mesh = cap
	snow.position = pos + Vector3(0.0, height * 0.82, 0.0)
	snow.material_override = _material(Color(0.82, 0.86, 0.86))
	add_child(snow)

func _add_volcano(pos: Vector3) -> void:
	var cone := MeshInstance3D.new()
	var mesh := CylinderMesh.new()
	mesh.top_radius = 2.8
	mesh.bottom_radius = 17.0
	mesh.height = 22.0
	mesh.radial_segments = 12
	cone.mesh = mesh
	cone.position = pos + Vector3(0.0, 10.0, 0.0)
	cone.material_override = _material(Color(0.19, 0.18, 0.17))
	add_child(cone)
	var crater := MeshInstance3D.new()
	var crater_mesh := CylinderMesh.new()
	crater_mesh.top_radius = 4.2
	crater_mesh.bottom_radius = 4.2
	crater_mesh.height = 0.28
	crater.mesh = crater_mesh
	crater.position = pos + Vector3(0.0, 20.7, 0.0)
	crater.material_override = _material(Color(0.94, 0.22, 0.035))
	add_child(crater)
	var lava := MeshInstance3D.new()
	var lava_mesh := BoxMesh.new()
	lava_mesh.size = Vector3(1.3, 0.32, 12.0)
	lava.mesh = lava_mesh
	lava.position = pos + Vector3(-8.0, 8.0, 4.0)
	lava.rotation_degrees.y = 35.0
	lava.material_override = _material(Color(0.94, 0.20, 0.025))
	add_child(lava)

func _build_forest_belts() -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = WORLD_SEED + 99
	var trunk_mesh := CylinderMesh.new()
	trunk_mesh.top_radius = 0.22
	trunk_mesh.bottom_radius = 0.38
	trunk_mesh.height = 3.2
	var crown_mesh := CylinderMesh.new()
	crown_mesh.top_radius = 0.02
	crown_mesh.bottom_radius = 2.0
	crown_mesh.height = 4.8
	var trunk_mm := MultiMesh.new()
	trunk_mm.transform_format = MultiMesh.TRANSFORM_3D
	trunk_mm.mesh = trunk_mesh
	var crown_mm := MultiMesh.new()
	crown_mm.transform_format = MultiMesh.TRANSFORM_3D
	crown_mm.mesh = crown_mesh
	var count := 0
	for i in range(520):
		var x := rng.randf_range(-100.0, 100.0)
		var z := rng.randf_range(-100.0, 100.0)
		var pos := Vector2(x, z)
		var in_forest := (x < -22.0 and z < 28.0) or (x > 42.0 and z < -8.0)
		if not in_forest or pos.length() > 99.0 or pos.length() < 34.0:
			continue
		if _distance_to_river(pos) < 8.0 or Vector2(x - 68.0, z + 62.0).length() < 26.0:
			continue
		var h := get_height_at(x, z)
		if h < SEA_LEVEL + 1.0 or h > 11.0:
			continue
		var scale_value := rng.randf_range(0.72, 1.42)
		var base := Vector3(x, h, z)
		trunk_mm.instance_count = count + 1
		trunk_mm.set_instance_transform(count, Transform3D(Basis.IDENTITY.scaled(Vector3(scale_value, scale_value, scale_value)), base + Vector3(0.0, 1.6 * scale_value, 0.0)))
		crown_mm.instance_count = count + 1
		crown_mm.set_instance_transform(count, Transform3D(Basis.IDENTITY.scaled(Vector3(scale_value, scale_value, scale_value)), base + Vector3(0.0, 4.3 * scale_value, 0.0)))
		count += 1
	if count > 0:
		var trunks := MultiMeshInstance3D.new()
		trunks.multimesh = trunk_mm
		trunks.material_override = _material(Color(0.25, 0.16, 0.09))
		add_child(trunks)
		var crowns := MultiMeshInstance3D.new()
		crowns.multimesh = crown_mm
		crowns.material_override = _material(Color(0.13, 0.31, 0.12))
		add_child(crowns)
		biome_counts["forest_trees"] = count

func _build_biome_flora() -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = WORLD_SEED + 313
	var flower_colors := [Color(0.96,0.78,0.25),Color(0.73,0.52,0.84),Color(0.88,0.86,0.72)]
	for flower_type in range(3):
		var flower_mesh := SphereMesh.new()
		flower_mesh.radius = 0.11
		flower_mesh.height = 0.22
		var flower_multi := MultiMesh.new()
		flower_multi.transform_format = MultiMesh.TRANSFORM_3D
		flower_multi.use_colors = true
		flower_multi.mesh = flower_mesh
		var count := 0
		for i in range(260):
			var x := rng.randf_range(-86.0,86.0)
			var z := rng.randf_range(-86.0,86.0)
			var biome := get_biome_at(x,z)
			if biome not in ["چمنزار","دشت مرتفع"] or Vector2(x,z).length() < 30.0:
				continue
			if _distance_to_river(Vector2(x,z)) < 7.0:
				continue
			if rng.randi_range(0,2) != flower_type:
				continue
			var h := get_height_at(x,z)
			var size_value := rng.randf_range(0.55,1.35)
			flower_multi.instance_count = count + 1
			flower_multi.set_instance_transform(count,Transform3D(Basis.IDENTITY.scaled(Vector3(size_value,size_value,size_value)),Vector3(x,h+0.12,z)))
			flower_multi.set_instance_color(count,flower_colors[flower_type])
			count += 1
		if count > 0:
			var flowers := MultiMeshInstance3D.new()
			flowers.multimesh = flower_multi
			var flower_material := _material(Color.WHITE)
			flower_material.vertex_color_use_as_albedo = true
			flowers.material_override = flower_material
			flowers.name = "Wildflowers_%d" % flower_type
			add_child(flowers)
	biome_counts["wildflowers"] = 3

	var reed_mesh := CylinderMesh.new()
	reed_mesh.top_radius = 0.025
	reed_mesh.bottom_radius = 0.065
	reed_mesh.height = 1.35
	var reed_multi := MultiMesh.new()
	reed_multi.transform_format = MultiMesh.TRANSFORM_3D
	reed_multi.mesh = reed_mesh
	var reed_count := 0
	for i in range(220):
		var x := rng.randf_range(45.0,96.0)
		var z := rng.randf_range(18.0,90.0)
		if Vector2(x,z).length() > 99.0:
			continue
		var h := get_height_at(x,z)
		if h < SEA_LEVEL or h > 5.0:
			continue
		var scale_value := rng.randf_range(0.65,1.45)
		reed_multi.instance_count = reed_count + 1
		reed_multi.set_instance_transform(reed_count,Transform3D(Basis.IDENTITY.scaled(Vector3(scale_value,scale_value,scale_value)),Vector3(x,h+0.65,z)))
		reed_count += 1
	if reed_count > 0:
		var reeds := MultiMeshInstance3D.new()
		reeds.multimesh = reed_multi
		reeds.material_override = _material(Color(0.37,0.43,0.20))
		reeds.name = "MarshReeds"
		add_child(reeds)
	biome_counts["marsh_reeds"] = reed_count

func _build_external_nature_variants() -> void:
	var tree_paths: Array[String] = []
	for asset_path in external_asset_paths:
		var file_name := asset_path.get_file().to_lower()
		if file_name.contains("tree") or file_name.contains("pine") or file_name.contains("birch") or file_name.contains("maple") or file_name.contains("palm"):
			tree_paths.append(asset_path)
	if tree_paths.is_empty():
		return
	var rng := RandomNumberGenerator.new()
	rng.seed = WORLD_SEED + 515
	var sample := PixelSpriteLibrary.create_static_sprite(tree_paths[0].get_file().get_basename())
	if sample != null:
		sample.free()
		var pixel_tree_count := 0
		for i in range(120):
			var x := rng.randf_range(-100.0,100.0)
			var z := rng.randf_range(-100.0,100.0)
			var forest_zone := (x < -22.0 and z < 28.0) or (x > 42.0 and z < -8.0)
			if not forest_zone or Vector2(x,z).length() > 99.0 or Vector2(x,z).length() < 36.0:
				continue
			if _distance_to_river(Vector2(x,z)) < 9.0:
				continue
			var h := get_height_at(x,z)
			if h < SEA_LEVEL + 1.0 or h > 10.0:
				continue
			var chosen_path := tree_paths[rng.randi_range(0,tree_paths.size()-1)]
			var scale_value := rng.randf_range(0.72,1.08)
			if _add_external_pixel_asset(chosen_path,Vector3(x,h,z),scale_value) != null:
				pixel_tree_count += 1
		biome_counts["external_pixel_trees"] = pixel_tree_count
		return
	var tree_mesh := _find_external_mesh("pine")
	if tree_mesh == null:
		tree_mesh = _find_external_mesh("tree")
	if tree_mesh == null:
		return
	var multi := MultiMesh.new()
	multi.transform_format = MultiMesh.TRANSFORM_3D
	multi.mesh = tree_mesh
	var mesh_tree_count := 0
	for i in range(150):
		var x := rng.randf_range(-100.0,100.0)
		var z := rng.randf_range(-100.0,100.0)
		var forest_zone := (x < -22.0 and z < 28.0) or (x > 42.0 and z < -8.0)
		if not forest_zone or Vector2(x,z).length() > 99.0 or Vector2(x,z).length() < 36.0:
			continue
		if _distance_to_river(Vector2(x,z)) < 9.0:
			continue
		var h := get_height_at(x,z)
		if h < SEA_LEVEL + 1.0 or h > 10.0:
			continue
		var scale_value := rng.randf_range(0.65,1.05)
		multi.instance_count = mesh_tree_count + 1
		multi.set_instance_transform(mesh_tree_count,Transform3D(Basis.IDENTITY.scaled(Vector3.ONE * scale_value),Vector3(x,h,z)))
		mesh_tree_count += 1
	if mesh_tree_count > 0:
		var forest := MultiMeshInstance3D.new()
		forest.multimesh = multi
		forest.name = "QuaterniusForestInstances"
		add_child(forest)
	biome_counts["external_tree_instances"] = mesh_tree_count

func _build_desert_dunes() -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = WORLD_SEED + 717
	for i in range(14):
		var x := rng.randf_range(-62.0,-28.0)
		var z := rng.randf_range(66.0,91.0)
		if Vector2(x,z).length() > 99.0:
			continue
		var dune := MeshInstance3D.new()
		var mesh := SphereMesh.new()
		mesh.radius = 1.0
		mesh.height = 1.0
		dune.mesh = mesh
		var width := rng.randf_range(3.0,7.0)
		dune.scale = Vector3(width, rng.randf_range(0.7,1.3), width * 0.55)
		dune.position = Vector3(x,get_height_at(x,z)-0.25,z)
		dune.material_override = _material(Color(0.72,0.59,0.36))
		add_child(dune)
	for i in range(8):
		var x := rng.randf_range(-55.0,-28.0)
		var z := rng.randf_range(66.0,88.0)
		if Vector2(x,z).length() > 99.0:
			continue
		var cactus := MeshInstance3D.new()
		var cactus_mesh := CylinderMesh.new()
		cactus_mesh.top_radius = 0.22
		cactus_mesh.bottom_radius = 0.32
		cactus_mesh.height = rng.randf_range(2.0,3.8)
		cactus.mesh = cactus_mesh
		cactus.position = Vector3(x,get_height_at(x,z)+cactus_mesh.height*0.5,z)
		cactus.material_override = _material(Color(0.18,0.38,0.20))
		add_child(cactus)
	biome_counts["desert_dunes"] = 14

func _build_rock_fields() -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = WORLD_SEED + 202
	var mesh := SphereMesh.new()
	var multi := MultiMesh.new()
	multi.transform_format = MultiMesh.TRANSFORM_3D
	multi.mesh = mesh
	var count := 0
	for i in range(180):
		var x := rng.randf_range(-102.0, 102.0)
		var z := rng.randf_range(-102.0, 102.0)
		var h := get_height_at(x, z)
		if h < 0.0 or _distance_to_river(Vector2(x, z)) < 5.5:
			continue
		var size := rng.randf_range(0.45, 1.65)
		multi.instance_count = count + 1
		multi.set_instance_transform(count, Transform3D(Basis.IDENTITY.scaled(Vector3(size * 1.3, size * 0.8, size)), Vector3(x, h + size * 0.35, z)))
		count += 1
	if count > 0:
		var rocks := MultiMeshInstance3D.new()
		rocks.multimesh = multi
		rocks.material_override = _material(Color(0.40, 0.41, 0.39))
		add_child(rocks)
	biome_counts["rocks"] = count

func _build_enemy_camps() -> void:
	_add_enemy_camp("راهزنان جنگل", "گروه گرگ خاکستری", Vector3(-62.0,get_height_at(-62.0,12.0),12.0), 4, false)
	_add_enemy_camp("دژ سنگی", "سپاه آهن سیاه", Vector3(-72.0,get_height_at(-72.0,63.0),63.0), 5, false)
	_add_enemy_camp("نگهبانان قلب آتش", "فرقه خاکستر", Vector3(58.0,get_height_at(58.0,-48.0),-48.0), 6, true)
	_add_enemy_camp("پاسگاه مرداب", "شکارچیان تباه", Vector3(76.0,get_height_at(76.0,56.0),56.0), 4, false)
	_add_enemy_camp("حرم فراموش‌شده", "نگهبانان پیمان", Vector3(25.0,get_height_at(25.0,58.0),58.0), 7, true)

func _add_enemy_camp(camp_name: String, faction: String, pos: Vector3, enemy_count: int, boss: bool) -> void:
	var camp := Node3D.new()
	camp.name = "EnemyCamp_" + camp_name
	camp.position = pos
	add_child(camp)
	var external_tent := get_external_scene("tent")
	for i in range(3):
		if _add_external_pixel_prop("tent",Vector3(float(i - 1) * 3.6,0.0,0.0),1.25,camp) != null:
			continue
		if external_tent != null:
			var tent_actor := external_tent.instantiate() as Node3D
			if tent_actor != null:
				tent_actor.position = Vector3(float(i - 1) * 3.6,0.0,0.0)
				tent_actor.scale = Vector3.ONE * 1.25
				camp.add_child(tent_actor)
				continue
		var tent := MeshInstance3D.new()
		var tent_mesh := CylinderMesh.new()
		tent_mesh.top_radius = 0.02
		tent_mesh.bottom_radius = 2.0
		tent_mesh.height = 3.1
		tent.mesh = tent_mesh
		tent.position = Vector3(float(i - 1) * 3.6,1.55,0.0)
		tent.material_override = _material(Color(0.36,0.16,0.12) if i % 2 == 0 else Color(0.28,0.29,0.27))
		camp.add_child(tent)
	var external_bonfire := get_external_scene("bonfire")
	if _add_external_pixel_prop("bonfire",Vector3(0.0,0.0,3.8),0.9,camp) == null and external_bonfire != null:
		var fire_actor := external_bonfire.instantiate() as Node3D
		if fire_actor != null:
			fire_actor.position = Vector3(0.0,0.0,3.8)
			fire_actor.scale = Vector3.ONE * 0.9
			camp.add_child(fire_actor)
	var fire := MeshInstance3D.new()
	var fire_mesh := SphereMesh.new()
	fire_mesh.radius = 0.65
	fire_mesh.height = 1.3
	fire.mesh = fire_mesh
	fire.position = Vector3(0.0,0.7,3.8)
	fire.material_override = _material(Color(0.96,0.28,0.04))
	camp.add_child(fire)
	var tower := MeshInstance3D.new()
	var tower_mesh := CylinderMesh.new()
	tower_mesh.top_radius = 0.5
	tower_mesh.bottom_radius = 0.8
	tower_mesh.height = 5.0
	tower.mesh = tower_mesh
	tower.position = Vector3(5.2,2.5,-2.0)
	tower.material_override = _material(Color(0.28,0.25,0.21))
	camp.add_child(tower)
	encounter_sites.append({"name":camp_name,"faction":faction,"position":pos,"enemy_count":enemy_count,"boss":boss,"triggered":false,"cleared":false,"visual":camp})

func _build_resource_deposits() -> void:
	_add_resource_node("wood",Vector3(-56.0,get_height_at(-56.0,-28.0),-28.0),Color(0.39,0.22,0.11),"log")
	_add_resource_node("wood",Vector3(-42.0,get_height_at(-42.0,12.0),12.0),Color(0.39,0.22,0.11),"log")
	_add_resource_node("stone",Vector3(-76.0,get_height_at(-76.0,-53.0),-53.0),Color(0.46,0.48,0.48),"ore")
	_add_resource_node("stone",Vector3(-82.0,get_height_at(-82.0,42.0),42.0),Color(0.46,0.48,0.48),"ore")
	_add_resource_node("fiber",Vector3(10.0,get_height_at(10.0,48.0),48.0),Color(0.47,0.62,0.25),"plant")
	_add_resource_node("fiber",Vector3(-8.0,get_height_at(-8.0,54.0),54.0),Color(0.47,0.62,0.25),"plant")
	_add_resource_node("herbs",Vector3(72.0,get_height_at(72.0,48.0),48.0),Color(0.38,0.68,0.34),"herb")
	_add_resource_node("herbs",Vector3(62.0,get_height_at(62.0,62.0),62.0),Color(0.38,0.68,0.34),"herb")
	_add_resource_node("mushrooms",Vector3(-50.0,get_height_at(-50.0,-42.0),-42.0),Color(0.75,0.62,0.44),"mushroom")
	_add_resource_node("mushrooms",Vector3(-36.0,get_height_at(-36.0,-55.0),-55.0),Color(0.75,0.62,0.44),"mushroom")
	_add_resource_node("water",Vector3(4.0,get_height_at(4.0,9.0),9.0),Color(0.15,0.56,0.82),"water")
	_add_resource_node("fish",Vector3(48.0,get_height_at(48.0,36.0)+0.25,36.0),Color(0.28,0.55,0.72),"fish")
	_add_resource_node("fish",Vector3(88.0,get_height_at(88.0,20.0)+0.25,20.0),Color(0.28,0.55,0.72),"fish")
	_add_resource_node("iron_ore",Vector3(-74.0,get_height_at(-74.0,-58.0),-58.0),Color(0.47,0.25,0.18),"ore")
	_add_resource_node("crystal",Vector3(-48.0,get_height_at(-48.0,-8.0),-8.0),Color(0.36,0.72,0.92),"ore")

func _add_resource_node(resource: String, pos: Vector3, color: Color, shape_kind: String) -> void:
	var external_keyword := "wood log" if resource == "wood" else ("rock" if resource in ["stone","iron_ore","crystal"] else ("mushroom" if resource == "mushrooms" else ("plant" if resource in ["fiber","herbs"] else "water bottle")))
	var pixel_resource := _add_external_pixel_prop(external_keyword,pos+Vector3(0.0,0.1,0.0),0.85)
	if pixel_resource != null:
		pixel_resource.name = "Gather_" + resource
		pixel_resource.set_meta("resource_kind",resource)
		resource_nodes.append({"resource":resource,"position":pos,"amount":8,"visual":pixel_resource})
		return
	var external_scene := get_external_scene(external_keyword)
	if external_scene != null:
		var external_visual := external_scene.instantiate() as Node3D
		if external_visual != null:
			external_visual.position = pos + Vector3(0.0,0.1,0.0)
			external_visual.scale = Vector3.ONE * 0.85
			external_visual.name = "Gather_" + resource
			external_visual.set_meta("resource_kind",resource)
			add_child(external_visual)
			resource_nodes.append({"resource":resource,"position":pos,"amount":8,"visual":external_visual})
			return
	var visual := MeshInstance3D.new()
	match shape_kind:
		"log":
			var log_mesh := CylinderMesh.new()
			log_mesh.top_radius = 0.28
			log_mesh.bottom_radius = 0.32
			log_mesh.height = 3.2
			visual.mesh = log_mesh
			visual.rotation.z = PI * 0.5
			visual.position = pos + Vector3(0.0,0.35,0.0)
		"ore":
			var ore_mesh := SphereMesh.new()
			ore_mesh.radius = 1.15
			ore_mesh.height = 1.8
			visual.mesh = ore_mesh
			visual.scale = Vector3(1.3,0.9,1.1)
			visual.position = pos + Vector3(0.0,0.75,0.0)
		"plant","herb":
			var plant_mesh := CylinderMesh.new()
			plant_mesh.top_radius = 0.02
			plant_mesh.bottom_radius = 0.42
			plant_mesh.height = 1.2
			visual.mesh = plant_mesh
			visual.position = pos + Vector3(0.0,0.6,0.0)
		"fish":
			var fish_mesh := SphereMesh.new()
			fish_mesh.radius = 0.42
			fish_mesh.height = 0.42
			visual.mesh = fish_mesh
			visual.scale = Vector3(1.7,0.55,0.65)
			visual.position = pos + Vector3(0.0,0.35,0.0)
		"mushroom":
			var mushroom_mesh := SphereMesh.new()
			mushroom_mesh.radius = 0.48
			mushroom_mesh.height = 0.48
			visual.mesh = mushroom_mesh
			visual.scale = Vector3(1.0,0.55,1.0)
			visual.position = pos + Vector3(0.0,0.28,0.0)
		_:
			var water_mesh := SphereMesh.new()
			water_mesh.radius = 0.38
			water_mesh.height = 0.76
			visual.mesh = water_mesh
			visual.position = pos + Vector3(0.0,0.38,0.0)
	visual.name = "Gather_" + resource
	visual.material_override = _material(color)
	visual.set_meta("resource_kind",resource)
	add_child(visual)
	resource_nodes.append({"resource":resource,"position":pos,"amount":8,"visual":visual})

func _build_points_of_interest() -> void:
	_add_cave(Vector3(-48.0, get_height_at(-48.0, -8.0), -8.0), "غار بلور")
	_add_cave(Vector3(-82.0, get_height_at(-82.0, 47.0), 47.0), "غار آهن")
	_add_ruins(Vector3(22.0, get_height_at(22.0, 62.0), 62.0))
	_add_marker("قلب آتش", Vector3(68.0, get_height_at(68.0, -62.0) + 22.0, -62.0), "آتشفشان", Color(1.0, 0.25, 0.04))
	_add_marker("تاج یخ", Vector3(-70.0, get_height_at(-70.0, -66.0) + 20.0, -66.0), "قله برفی", Color(0.78, 0.9, 1.0))
	_add_marker("مرداب خاموش", Vector3(70.0, get_height_at(70.0, 50.0) + 1.0, 50.0), "مرداب", Color(0.32, 0.62, 0.42))

func _add_cave(pos: Vector3, cave_name: String) -> void:
	var rock := MeshInstance3D.new()
	var rock_mesh := SphereMesh.new()
	rock.mesh = rock_mesh
	rock.scale = Vector3(5.5, 4.5, 2.5)
	rock.position = pos + Vector3(0.0, 2.5, 0.0)
	rock.material_override = _material(Color(0.28, 0.29, 0.28))
	add_child(rock)
	var mouth := MeshInstance3D.new()
	var mouth_mesh := SphereMesh.new()
	mouth.mesh = mouth_mesh
	mouth.scale = Vector3(2.4, 2.4, 0.28)
	mouth.position = pos + Vector3(0.0, 1.8, 2.0)
	mouth.material_override = _material(Color(0.025, 0.025, 0.03))
	add_child(mouth)
	_add_marker(cave_name, pos + Vector3(0.0, 1.0, 0.0), "غار", Color(0.55, 0.62, 0.72))

func _add_ruins(pos: Vector3) -> void:
	for i in range(7):
		var pillar := MeshInstance3D.new()
		var mesh := CylinderMesh.new()
		mesh.top_radius = 0.45
		mesh.bottom_radius = 0.62
		mesh.height = 3.8 if i % 2 == 0 else 2.0
		pillar.mesh = mesh
		pillar.position = pos + Vector3(cos(float(i) * TAU / 7.0) * 5.0, mesh.height * 0.5, sin(float(i) * TAU / 7.0) * 5.0)
		pillar.material_override = _material(Color(0.48, 0.47, 0.41))
		add_child(pillar)
	_add_marker("ویرانه‌های نخستین شاه", pos + Vector3(0.0, 1.0, 0.0), "ویرانه داستانی", Color(0.9, 0.72, 0.36))

func _add_marker(region: String, pos: Vector3, kind: String, color: Color) -> void:
	var beacon := MeshInstance3D.new()
	var mesh := SphereMesh.new()
	mesh.radius = 0.6
	mesh.height = 1.2
	beacon.mesh = mesh
	beacon.position = pos
	beacon.material_override = _material(color)
	beacon.name = "POI_" + kind
	var label := Label3D.new()
	label.text = region
	label.position = pos + Vector3(0.0,1.8,0.0)
	label.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	label.font_size = 28
	label.pixel_size = 0.012
	label.modulate = Color(0.96,0.88,0.67)
	add_child(label)
	beacon.set_meta("world_region", region)
	beacon.set_meta("poi_type", kind)
	add_child(beacon)
	points_of_interest.append({"region": region, "type": kind, "position": pos})

func _material(color: Color) -> StandardMaterial3D:
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.roughness = 0.88
	return material
