import argparse
import hashlib
import json
import os
import sys

import bpy


def parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    parser = argparse.ArgumentParser()
    parser.add_argument("--input-dir", required=True)
    parser.add_argument("--output-dir", required=True)
    return parser.parse_args(argv)


def import_model(path):
    extension = os.path.splitext(path)[1].lower()
    if extension == ".fbx":
        bpy.ops.import_scene.fbx(filepath=path, use_anim=False)
    elif extension == ".obj":
        if hasattr(bpy.ops.wm, "obj_import"):
            bpy.ops.wm.obj_import(filepath=path)
        else:
            bpy.ops.import_scene.obj(filepath=path)
    else:
        return False
    return any(obj.type == "MESH" for obj in bpy.context.scene.objects)


def main():
    args = parse_args()
    try:
        bpy.ops.preferences.addon_enable(module="io_scene_gltf2")
    except Exception:
        pass
    os.makedirs(args.output_dir, exist_ok=True)
    sources = []
    for root, _, files in os.walk(args.input_dir):
        for filename in files:
            if os.path.splitext(filename)[1].lower() in (".fbx", ".obj"):
                sources.append(os.path.join(root, filename))
    sources.sort()
    manifest = []
    failures = []
    seen_models = set()
    for source in sources:
        relative = os.path.relpath(source, args.input_dir).replace(os.sep, "/")
        model_key = os.path.splitext(relative)[0].lower()
        if model_key in seen_models:
            continue
        seen_models.add(model_key)
        stem = os.path.splitext(os.path.basename(source))[0]
        suffix = hashlib.sha1(relative.encode("utf-8")).hexdigest()[:7]
        output_name = "%s_%s.glb" % (stem, suffix)
        output_path = os.path.join(args.output_dir, output_name)
        try:
            bpy.ops.wm.read_factory_settings(use_empty=True)
            try:
                bpy.ops.preferences.addon_enable(module="io_scene_gltf2")
            except Exception:
                pass
            if not import_model(source):
                failures.append({"source": relative, "reason": "No mesh objects imported"})
                continue
            bpy.ops.object.select_all(action="SELECT")
            bpy.ops.export_scene.gltf(
                filepath=output_path,
                export_format="GLB",
                export_apply=True,
                export_materials="EXPORT",
                export_texcoords=True,
                export_normals=True,
                export_tangents=True,
            )
            if not os.path.isfile(output_path) or os.path.getsize(output_path) < 1024:
                failures.append({"source": relative, "reason": "GLB export missing or too small"})
                continue
            manifest.append({
                "source": relative,
                "output": output_name,
                "license": "CC0-1.0",
                "author": "Quaternius",
            })
            print("QUATERNIUS CONVERTED:", relative, "->", output_name)
        except Exception as exc:
            failures.append({"source": relative, "reason": str(exc)})
            print("QUATERNIUS SKIPPED:", relative, str(exc))
    report = {
        "format": "SHAANSAH_EXTERNAL_ASSETS_V1",
        "source_pack": "Quaternius Survival Pack",
        "license": "CC0-1.0",
        "converted": len(manifest),
        "failed": len(failures),
        "assets": manifest,
        "errors": failures,
    }
    with open(os.path.join(args.output_dir, "manifest.json"), "w", encoding="utf-8") as handle:
        json.dump(report, handle, ensure_ascii=False, indent=2)
    print("Quaternius models converted:", len(manifest), "failed:", len(failures))
    if len(manifest) < 10:
        raise SystemExit("Fewer than 10 CC0 survival assets converted")


if __name__ == "__main__":
    main()
