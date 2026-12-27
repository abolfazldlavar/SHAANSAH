#!/usr/bin/env python3
"""Bake existing 3D game assets into clean isometric pixel-art sprite sheets.

Run with:
  blender --background --python godot3d/tools/bake_pixel_assets.py -- \
    --input-root godot3d/assets --output-dir artifacts/pixel_sprites

The source models are never modified. Each output is an 8-view transparent PNG
sheet (4 columns x 2 rows), rendered orthographically and palette-quantized.
"""
import argparse
import glob
import json
import math
import os
import sys
import traceback

import bpy
from mathutils import Vector

try:
    from PIL import Image
except Exception as exc:
    raise RuntimeError("Pillow is required (install python3-pil)") from exc


def arguments():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    parser = argparse.ArgumentParser()
    parser.add_argument("--input-root", default="godot3d/assets")
    parser.add_argument("--output-dir", default="artifacts/pixel_sprites")
    parser.add_argument("--render-size", type=int, default=512)
    parser.add_argument("--cell-size", type=int, default=192)
    parser.add_argument("--palette-colors", type=int, default=40)
    parser.add_argument("--animation-frames", type=int, default=4,
                        help="Samples per rigged animation clip (0 disables animation baking)")
    parser.add_argument("--max-actions", type=int, default=4,
                        help="Maximum animation clips exported per rigged model")
    return parser.parse_args(argv)


def collect_assets(root):
    assets = []
    def add(path, group, views=1):
        if os.path.isfile(path):
            assets.append({"path": path, "group": group, "views": views})

    chars = os.path.join(root, "adventurers/addons/kaykit_character_pack_adventures/Characters/gltf")
    for name in ("Knight.glb", "Barbarian.glb", "Rogue.glb", "Rogue_Hooded.glb", "Mage.glb"):
        add(os.path.join(chars, name), "characters", 8)

    wildlife = os.path.join(root, "wildlife")
    for name in ("fox.glb", "dingo.glb", "lion.glb", "wild_boar.glb",
                 "hare.glb", "deer.glb", "tiger.glb", "marmot.glb"):
        add(os.path.join(wildlife, name), "wildlife", 8)

    farm = os.path.join(root, "farm_animals")
    for name in ("Cow.fbx", "Horse.fbx", "Pig.fbx", "Sheep.fbx"):
        add(os.path.join(farm, name), "farm_animals", 8)

    vuena_knight = os.path.join(root, "vuena/Characters/GLB/blocky_03_knight.glb")
    add(vuena_knight, "characters", 8)

    # Discover KayKit FBX exports instead of assuming one exporter folder.
    # The pack contains both Assets/fbx and Assets/fbx(unity); the latter can
    # differ between pinned revisions and platform extraction layouts.
    kaykit_root = os.path.join(root, "kaykit")
    building_files = sorted(glob.glob(
        os.path.join(kaykit_root, "**", "buildings", "green", "*.fbx"),
        recursive=True,
    ))
    priority_buildings = (
        "building_castle_green.fbx", "building_home_A_green.fbx",
        "building_home_B_green.fbx", "building_lumbermill_green.fbx",
        "building_market_green.fbx", "building_windmill_green.fbx",
        "building_barracks_green.fbx", "building_blacksmith_green.fbx",
        "building_archeryrange_green.fbx",
    )
    for name in priority_buildings:
        match = next((path for path in building_files if os.path.basename(path) == name), None)
        if match:
            add(match, "buildings", 1)
    for path in building_files:
        if any(item["path"] == path for item in assets):
            continue
        if sum(1 for item in assets if item["group"] == "buildings") >= 24:
            break
        add(path, "buildings", 1)

    nature_files = sorted(glob.glob(
        os.path.join(kaykit_root, "**", "decoration", "nature", "*.fbx"),
        recursive=True,
    ))
    priority_nature = ("tree_single_A.fbx", "tree_single_B.fbx", "rock_single_A.fbx")
    for name in priority_nature:
        match = next((path for path in nature_files if os.path.basename(path) == name), None)
        if match:
            add(match, "nature", 1)
    for path in nature_files:
        if any(item["path"] == path for item in assets):
            continue
        if sum(1 for item in assets if item["group"] == "nature") >= 16:
            break
        add(path, "nature", 1)

    # Bring the downloaded CC0 packs into the same isometric pixel pipeline.
    external_nature = os.path.join(root, "external/quaternius_nature")
    external_nature_models = sorted(
        glob.glob(os.path.join(external_nature, "**/*.gltf"), recursive=True)
        + glob.glob(os.path.join(external_nature, "**/*.glb"), recursive=True)
    )
    nature_priority = [
        path for path in external_nature_models
        if any(token in os.path.basename(path).lower()
               for token in ("tree", "pine", "rock", "flower", "plant", "bush", "grass", "palm"))
    ]
    ordered_nature = nature_priority + [path for path in external_nature_models if path not in nature_priority]
    for path in ordered_nature[:48]:
        add(path, "nature", 1)

    external_props = os.path.join(root, "external/converted")
    external_prop_models = sorted(glob.glob(os.path.join(external_props, "*.glb")))
    for path in external_prop_models[:48]:
        add(path, "props", 1)

    # Deduplicate paths while preserving the first category assignment.
    unique = {}
    for item in assets:
        unique[item["path"]] = item
    return list(unique.values())


def make_camera_and_lights(render_size):
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_EEVEE_NEXT" if bpy.app.version >= (4, 2, 0) else "BLENDER_EEVEE"
    scene.render.resolution_x = render_size
    scene.render.resolution_y = render_size
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.film_transparent = True
    scene.render.resolution_percentage = 100
    scene.view_settings.view_transform = "Standard"
    # Blender 3.0 exposes only the "None" look; newer versions expose more.
    look_items = scene.view_settings.bl_rna.properties["look"].enum_items
    available_looks = {item.identifier for item in look_items}
    preferred_look = "AgX - Medium High Contrast" if "AgX - Medium High Contrast" in available_looks else "Medium High Contrast"
    if preferred_look in available_looks:
        scene.view_settings.look = preferred_look
    else:
        # Blender 3.0 accepts the enum display value, not identifier NONE.
        scene.view_settings.look = "None"
    scene.view_settings.exposure = 0
    scene.view_settings.gamma = 1

    world = bpy.data.worlds.new("PixelBakeWorld") if not bpy.data.worlds else bpy.data.worlds[0]
    scene.world = world
    world.use_nodes = True
    background = world.node_tree.nodes.get("Background")
    if background:
        background.inputs["Color"].default_value = (0.34, 0.39, 0.46, 1)
        background.inputs["Strength"].default_value = 0.65

    camera_data = bpy.data.cameras.new("PixelBakeCamera")
    camera = bpy.data.objects.new("PixelBakeCamera", camera_data)
    scene.collection.objects.link(camera)
    camera_data.type = "ORTHO"
    camera_data.lens = 50
    scene.camera = camera

    def area_light(name, location, energy, size):
        data = bpy.data.lights.new(name, "AREA")
        data.energy = energy
        data.shape = "DISK"
        data.size = size
        obj = bpy.data.objects.new(name, data)
        scene.collection.objects.link(obj)
        obj.location = location
        obj.rotation_euler = (Vector((0, 0, 0)) - obj.location).to_track_quat("-Z", "Y").to_euler()
        return obj

    area_light("PixelBakeKey", (4, -5, 8), 950, 6)
    area_light("PixelBakeFill", (-5, -2, 4), 450, 7)
    area_light("PixelBakeRim", (2, 5, 6), 650, 5)
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.film_transparent = True
    scene.render.filepath = os.path.join(os.getcwd(), "pixel_bake_temp.png")
    scene.render.image_settings.compression = 15
    return camera


def import_model(path):
    before = set(bpy.data.objects)
    lower = path.lower()
    if lower.endswith(".fbx"):
        bpy.ops.import_scene.fbx(filepath=os.path.abspath(path), automatic_bone_orientation=True)
    elif lower.endswith((".glb", ".gltf")):
        bpy.ops.import_scene.gltf(filepath=os.path.abspath(path))
    else:
        raise ValueError("Unsupported model type: " + path)
    return [obj for obj in bpy.data.objects if obj not in before]


def model_bounds(objects):
    points = []
    for obj in objects:
        if obj.type != "MESH":
            continue
        for corner in obj.bound_box:
            points.append(obj.matrix_world @ Vector(corner))
    if not points:
        raise ValueError("Imported model contains no mesh objects")
    minimum = Vector((min(p.x for p in points), min(p.y for p in points), min(p.z for p in points)))
    maximum = Vector((max(p.x for p in points), max(p.y for p in points), max(p.z for p in points)))
    return minimum, maximum


def parent_and_center(objects, center):
    root = bpy.data.objects.new("PixelBakeRoot", None)
    bpy.context.scene.collection.objects.link(root)
    root.empty_display_type = "PLAIN_AXES"
    for obj in objects:
        if obj.parent is None or obj.parent not in objects:
            world_matrix = obj.matrix_world.copy()
            obj.parent = root
            obj.matrix_world = world_matrix
    root.location = -center
    return root


def aim_camera(camera, distance):
    camera.location = (distance, -distance, distance * 1.05)
    camera.rotation_euler = (Vector((0, 0, 0)) - camera.location).to_track_quat("-Z", "Y").to_euler()


def quantize_and_scale(source_path, target_path, cell_size, colors):
    # Render large first, then downsample once with a high-quality filter. This
    # preserves silhouette/detail before palette reduction instead of enlarging
    # a tiny render into a blurry-looking "pixel" sprite.
    image = Image.open(source_path).convert("RGBA")
    alpha = image.getchannel("A")
    resampling = Image.Resampling if hasattr(Image, "Resampling") else Image
    rgb = image.convert("RGB").resize((cell_size, cell_size), resampling.BOX)
    alpha = alpha.resize((cell_size, cell_size), resampling.BOX)
    # Ubuntu 22.04 ships Pillow 9.0.x, which predates the Quantize and
    # Dither enum namespaces introduced in Pillow 9.1. Support both the
    # legacy constants and the newer enums so Blender's system Python works.
    quantize_api = getattr(Image, "Quantize", Image)
    dither_api = getattr(Image, "Dither", Image)
    median_cut = getattr(quantize_api, "MEDIANCUT", getattr(Image, "MEDIANCUT", 0))
    no_dither = getattr(dither_api, "NONE", getattr(Image, "NONE", 0))
    palette = rgb.quantize(colors=colors, method=median_cut,
                           dither=no_dither).convert("RGB")
    palette.putalpha(alpha)
    palette.save(target_path, optimize=True)


def collect_rig_actions(objects, limit):
    """Return unique actions actually attached to imported armatures."""
    actions = []
    seen = set()
    for obj in objects:
        if obj.type != "ARMATURE" or obj.animation_data is None:
            continue
        candidates = []
        if obj.animation_data.action is not None:
            candidates.append(obj.animation_data.action)
        for track in obj.animation_data.nla_tracks:
            for strip in track.strips:
                if strip.action is not None:
                    candidates.append(strip.action)
        for action in candidates:
            if action.name not in seen and action.frame_range[1] > action.frame_range[0]:
                seen.add(action.name)
                actions.append(action)
    # Prioritize runtime-critical states so the action cap keeps the
    # locomotion and combat clips whenever the rig provides them.
    def priority(action):
        name = action.name.lower()
        if "walk" in name or "run" in name:
            rank = 0
        elif "idle" in name:
            rank = 1
        elif "attack" in name:
            rank = 2
        elif "death" in name or "die" in name:
            rank = 3
        elif "hit" in name:
            rank = 4
        else:
            rank = 5
        return (rank, name)
    actions.sort(key=priority)
    return actions[:max(0, limit)]


def safe_filename(value):
    cleaned = "".join(ch.lower() if ch.isalnum() else "_" for ch in value)
    while "__" in cleaned:
        cleaned = cleaned.replace("__", "_")
    return cleaned.strip("_") or "animation"


def bake_animation_sheets(item, imported, root, camera, args, output_root, stem, target_dir):
    if args.animation_frames < 2 or item["group"] not in ("characters", "wildlife", "farm_animals"):
        return []
    armatures = [obj for obj in imported if obj.type == "ARMATURE"]
    actions = collect_rig_actions(imported, args.max_actions)
    if not armatures or not actions:
        return []

    scene = bpy.context.scene
    result = []
    temp = os.path.join(output_root, "_animation_frame.png")
    for action in actions:
        for armature in armatures:
            armature.animation_data_create()
            armature.animation_data.action = action
        start_frame, end_frame = action.frame_range
        sample_frames = [
            int(round(start_frame + (end_frame - start_frame) * index / (args.animation_frames - 1)))
            for index in range(args.animation_frames)
        ]
        sheet = Image.new(
            "RGBA",
            (args.cell_size * args.animation_frames, args.cell_size * item["views"]),
            (0, 0, 0, 0),
        )
        for direction in range(item["views"]):
            root.rotation_euler.z = math.radians(direction * 45.0)
            for frame_index, frame_number in enumerate(sample_frames):
                scene.frame_set(frame_number)
                scene.render.filepath = temp
                bpy.ops.render.render(write_still=True)
                quantized = os.path.join(output_root, "_anim_%02d_%02d.png" % (direction, frame_index))
                quantize_and_scale(temp, quantized, args.cell_size, args.palette_colors)
                frame_image = Image.open(quantized).convert("RGBA")
                sheet.alpha_composite(frame_image, (frame_index * args.cell_size, direction * args.cell_size))
                frame_image.close()
                os.remove(quantized)
        scene.frame_set(scene.frame_start)
        action_slug = safe_filename(action.name)
        target = os.path.join(target_dir, "%s_%s_8dir_anim.png" % (stem.lower(), action_slug))
        sheet.save(target, optimize=True)
        result.append({
            "name": action.name,
            "sprite_sheet": os.path.relpath(target, output_root).replace(os.sep, "/"),
            "frames": len(sample_frames),
            "frame_numbers": sample_frames,
            "directions": item["views"],
            "fps": 8,
            "layout": "horizontal frames; one row per direction, clockwise 45-degree direction order",
            "loop": not any(token in action.name.lower() for token in ("attack", "hit", "death", "die")),
        })
    return result


def bake_one(item, camera, args, output_root):
    path = item["path"]
    imported = import_model(path)
    try:
        minimum, maximum = model_bounds(imported)
        center = (minimum + maximum) * 0.5
        dimensions = maximum - minimum
        largest = max(dimensions.x, dimensions.y, dimensions.z, 0.5)
        root = parent_and_center(imported, center)
        camera.data.ortho_scale = largest * 1.9
        aim_camera(camera, largest * 2.8)

        frames = []
        temp = os.path.join(output_root, "_frame.png")
        for index in range(item["views"]):
            root.rotation_euler.z = math.radians(index * 45.0)
            bpy.context.scene.render.filepath = temp
            bpy.ops.render.render(write_still=True)
            frame_path = os.path.join(output_root, "_%s_%02d.png" % (os.path.basename(path), index))
            quantize_and_scale(temp, frame_path, args.cell_size, args.palette_colors)
            frames.append(frame_path)

        sheet = Image.new("RGBA", (args.cell_size * 4, args.cell_size * 2), (0, 0, 0, 0))
        for index, frame_path in enumerate(frames):
            frame = Image.open(frame_path).convert("RGBA")
            sheet.alpha_composite(frame, ((index % 4) * args.cell_size, (index // 4) * args.cell_size))
            os.remove(frame_path)
        rel = os.path.relpath(path, args.input_root)
        stem = os.path.splitext(os.path.basename(path))[0]
        safe_group = item["group"]
        target_dir = os.path.join(output_root, safe_group)
        os.makedirs(target_dir, exist_ok=True)
        target = os.path.join(target_dir, stem.lower() + "_8dir.png")
        sheet.save(target, optimize=True)
        animations = bake_animation_sheets(item, imported, root, camera, args,
                                            output_root, stem, target_dir)
        return {
            "source": rel.replace("\\", "/"),
            "group": safe_group,
            "sprite_sheet": os.path.relpath(target, output_root).replace("\\", "/"),
            "directions": item["views"],
            "cell_size": args.cell_size,
            "palette_colors": args.palette_colors,
            "world_scale": largest * 1.9,
            "world_height": dimensions.y,
            "animations": animations,
        }
    finally:
        for obj in list(bpy.data.objects):
            if obj.name.startswith("PixelBakeRoot") or obj in imported:
                bpy.data.objects.remove(obj, do_unlink=True)


def main():
    args = arguments()
    args.input_root = os.path.abspath(args.input_root)
    args.output_dir = os.path.abspath(args.output_dir)
    os.makedirs(args.output_dir, exist_ok=True)
    camera = make_camera_and_lights(args.render_size)
    assets = collect_assets(args.input_root)
    manifest = []
    failures = []
    print("PIXEL_BAKE: discovered %d source models" % len(assets))

    for index, item in enumerate(assets, 1):
        try:
            print("PIXEL_BAKE: [%d/%d] %s" % (index, len(assets), item["path"]))
            manifest.append(bake_one(item, camera, args, args.output_dir))
        except Exception as exc:
            failures.append({"source": item["path"], "error": str(exc)})
            print("PIXEL_BAKE_WARNING: %s: %s" % (item["path"], exc))
            traceback.print_exc()
            # Remove any partially imported objects before continuing.
            for obj in list(bpy.data.objects):
                if obj.type not in ("CAMERA", "LIGHT"):
                    bpy.data.objects.remove(obj, do_unlink=True)

    result = {
        "format": "SHAANSAH_PIXEL_SPRITES_V2",
        "render_size": args.render_size,
        "cell_size": args.cell_size,
        "layout": "static: 4x2; animation: horizontal frames with one row per direction; directions clockwise in 45-degree increments",
        "animation_frames": args.animation_frames,
        "max_actions_per_rig": args.max_actions,
        "converted": len(manifest),
        "failed": len(failures),
        "assets": manifest,
        "failures": failures,
    }
    with open(os.path.join(args.output_dir, "manifest.json"), "w", encoding="utf-8") as handle:
        json.dump(result, handle, ensure_ascii=False, indent=2)
    print("PIXEL_BAKE_RESULT: converted=%d failed=%d" % (len(manifest), len(failures)))
    if len(manifest) < 10:
        raise RuntimeError("Pixel bake produced fewer than 10 sprite sheets; refusing incomplete artifact")


if __name__ == "__main__":
    main()
