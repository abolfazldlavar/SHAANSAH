import argparse
import json
import os
import sys

EXTENSIONS = (".ogg", ".wav", ".mp3", ".flac", ".opus")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--input-dir", required=True)
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    categories = {
        "ui": [], "combat": [], "footsteps": [], "victory": [],
        "defeat": [], "ambience": [], "jingles": [],
    }
    for root, _, files in os.walk(args.input_dir):
        for filename in files:
            if not filename.lower().endswith(EXTENSIONS):
                continue
            path = os.path.join(root, filename)
            relative = os.path.relpath(path, args.input_dir).replace(os.sep, "/")
            lower = filename.lower()
            if any(token in lower for token in ("victory", "win", "quest_complete", "levelup", "level_up")):
                categories["victory"].append(relative)
            elif any(token in lower for token in ("defeat", "game_over", "lose", "failure")):
                categories["defeat"].append(relative)
            elif any(token in lower for token in ("footstep", "footsteps", "step_", "step-")):
                categories["footsteps"].append(relative)
            elif any(token in lower for token in ("sword", "slash", "impact", "hit", "punch", "metal", "explosion", "battle", "attack")):
                categories["combat"].append(relative)
            elif any(token in lower for token in ("click", "button", "interface", "ui_", "select", "confirm", "cancel", "hover")):
                categories["ui"].append(relative)
            elif any(token in lower for token in ("wind", "rain", "water", "river", "forest", "bird", "fire", "ambient")):
                categories["ambience"].append(relative)
            elif any(token in lower for token in ("jingle", "music", "theme", "success", "failure")):
                categories["jingles"].append(relative)
    for category in categories:
        categories[category].sort()
    os.makedirs(os.path.dirname(args.output), exist_ok=True)
    with open(args.output, "w", encoding="utf-8") as handle:
        json.dump({"format":"SHAANSAH_AUDIO_V1","license":"CC0-1.0","categories":categories},handle,ensure_ascii=False,indent=2)
    print("Audio manifest:", {key:len(value) for key,value in categories.items()})
    if not categories["ui"] or not categories["combat"]:
        raise SystemExit("Required UI or combat audio categories are empty")


if __name__ == "__main__":
    main()
