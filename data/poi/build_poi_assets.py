#!/usr/bin/env python3
"""Build the bundled POI JSON from community TOTK marker datasets.

The source repository describes its TotK shrine/lightroot/tower/Korok/dispenser/shop
marker data as CC0 (Alshival's Data Service TOTK map) while also crediting Zelda
Dungeon for positions. See docs/licensing.md before redistributing.

Usage:
    python3 data/poi/build_poi_assets.py \
        tmp/zelda-maps/totkdata.js \
        android/app/src/main/assets/poi/pois.json \
        tmp/zd-maps/public/totk/markers
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
from pathlib import Path
from typing import Any

SKY_MIN_Y = 750.0
DEPTHS_MAX_Y = -50.0
CATEGORY_ORDER = [
    "shrine", "korok", "lightroot", "chest", "armor", "unique_weapon", "sage_will",
    "old_map", "yiga_schematic", "dragon_tear", "stone_tablet", "large_zonaite",
    "tower", "cave", "chasm", "well", "village", "stable", "dungeon", "tech_lab",
    "goddess_statue", "cooking_pot", "cherry_tree", "hudson_sign", "koltin_balloon",
    "ascend_point", "other_gate",
    "dispenser", "inn", "general_store", "armor_shop", "other_shop", "bargainer",
    "great_fairy",
    "hinox", "stone_talus", "gleeok", "lynel", "flux_construct", "frox", "molduga",
    "gloom_spawn", "dungeon_boss",
    "other",
]

ZD_CATEGORY_MAP = {
    "Chasm": "chasm",
    "Cave": "cave",
    "Well": "well",
    "Treasure Chest": "chest",
    "Armor": "armor",
    "Unique Weapon": "unique_weapon",
    "Yiga Schematic": "yiga_schematic",
    "Sage's Will": "sage_will",
    "Old Map": "old_map",
    "Stable": "stable",
    "Village": "village",
    "Inn": "inn",
    "General Store": "general_store",
    "Armor Shop": "armor_shop",
    "Bargainer Statue": "bargainer",
    "Other Shops": "other_shop",
    "Great Fairy": "great_fairy",
    "Cherry Tree": "cherry_tree",
    "Cooking Pot": "cooking_pot",
    "Koltin Balloon": "koltin_balloon",
    "Goddess Statue": "goddess_statue",
    "Hudson Sign": "hudson_sign",
    "Hinox": "hinox",
    "Stone Talus": "stone_talus",
    "Gleeok": "gleeok",
    "Flux Construct": "flux_construct",
    "Frox": "frox",
    "Lynel": "lynel",
    "Molduga": "molduga",
    "Gloom Spawn": "gloom_spawn",
    "Dungeon Boss": "dungeon_boss",
    "Ascend Point": "ascend_point",
    "Other Travel Gate": "other_gate",
    "Dragon's Tear": "dragon_tear",
    "Stone Tablet": "stone_tablet",
    "Large Zonaite Deposit": "large_zonaite",
    "Dungeon": "dungeon",
    "Tech Lab": "tech_lab",
}

ZD_SKIP_FILES = {"labels.json", "creatures.json", "materials.json", "monsters.json", "treasure.json"}


def detect_layer(y: float) -> str:
    if y >= SKY_MIN_Y:
        return "sky"
    if y < DEPTHS_MAX_Y:
        return "depths"
    return "surface"


def parse_js(data: str) -> dict[str, Any]:
    match = re.match(r"\s*const\s+TOTK\s*=\s*(\{.*\})\s*;?\s*$", data, re.S)
    if not match:
        raise ValueError("Expected the file to contain `const TOTK={...};`")
    return json.loads(match.group(1))


def stable_id(category: str, name: str, x: float, z: float, y: float | None, used: set[str]) -> str:
    y_text = "none" if y is None else f"{y:.3f}"
    raw = f"{category}|{name}|{x:.3f}|{z:.3f}|{y_text}"
    digest = hashlib.sha1(raw.encode("utf-8")).hexdigest()[:10]
    candidate = f"{category}-{digest}"
    suffix = 1
    while candidate in used:
        suffix += 1
        candidate = f"{category}-{digest}-{suffix}"
    used.add(candidate)
    return candidate


def append_zd_markers(pois: list[dict[str, Any]], used: set[str], zd_dir: Path) -> None:
    for layer in ("surface", "sky", "depths"):
        layer_dir = zd_dir / layer
        if not layer_dir.is_dir():
            continue
        for file in sorted(layer_dir.glob("*.json")):
            if file.name in ZD_SKIP_FILES:
                continue
            data = json.loads(file.read_text(encoding="utf-8"))
            if not isinstance(data, list):
                continue
            for group in data:
                if not isinstance(group, dict):
                    continue
                cat_name = group.get("name")
                category = ZD_CATEGORY_MAP.get(cat_name)
                if not category:
                    continue
                for marker_layer in group.get("layers", []):
                    for marker in marker_layer.get("markers", []):
                        coords = marker.get("coords")
                        if not isinstance(coords, list) or len(coords) < 2:
                            continue
                        x = float(coords[0])
                        z_source = float(coords[1])
                        y_raw = marker.get("elv")
                        y = float(y_raw) if isinstance(y_raw, (int, float)) else None
                        marker_id = str(marker.get("id") or "")
                        name = marker.get("name") or cat_name
                        name = str(name).strip() or cat_name
                        if name == cat_name:
                            suffix = marker_id[-4:] if marker_id else ""
                            name = f"{cat_name} {suffix}".strip()
                        link = marker.get("link")
                        description = (
                            link
                            if isinstance(link, str) and link.strip() and link.strip() != name
                            else None
                        )
                        id_source = f"{layer}:{marker_id or name}"
                        pois.append(
                            {
                                "id": stable_id(category, id_source, x, z_source, y, used),
                                "name": name,
                                "category": category,
                                "layer": layer,
                                "x": x,
                                # zeldadungeon markers also use +Z as north.
                                "z": -z_source,
                                "y": y,
                                "region": None,
                                "description": description,
                                "source": "zeldadungeon/maps",
                            }
                        )


def build(source: dict[str, Any], zd_dir: Path | None = None) -> list[dict[str, Any]]:
    used: set[str] = set()
    pois: list[dict[str, Any]] = []

    def add(
        category: str,
        name: str,
        x: float,
        z: float,
        y: float | None,
        layer: str | None = None,
        region: str | None = None,
        description: str | None = None,
    ) -> None:
        # zelda-maps stores +Z as north; Recomp's pos uses -Z as north (map bearing).
        # Keep the stable id based on the source z so existing progress is not lost.
        game_z = -float(z)
        resolved_layer = (
            layer
            if layer in {"sky", "surface", "depths"}
            else (detect_layer(y) if y is not None else "surface")
        )
        pois.append(
            {
                "id": stable_id(category, name, x, z, y, used),
                "name": name,
                "category": category,
                "layer": resolved_layer,
                "x": float(x),
                "z": game_z,
                "y": None if y is None else float(y),
                "region": region,
                "description": description,
                "source": "zelda-maps/totkdata.js",
            }
        )

    for entry in source.get("shrine", []):
        name, x, z, y, layer, description, *rest = entry
        region = rest[0] if rest else None
        add("shrine", name, x, z, y, layer, region, description)

    for entry in source.get("korok", []):
        name, x, z, y, *rest = entry
        layer = rest[0] if rest else None
        add("korok", name, x, z, y, layer)

    for entry in source.get("light", []):
        name, x, z, y, *rest = entry
        layer = rest[0] if rest else None
        region = rest[1] if len(rest) > 1 else None
        add("lightroot", name, x, z, y, layer, region)

    for entry in source.get("tower", []):
        name, x, z, y = entry[:4]
        add("tower", name, x, z, y)

    for entry in source.get("disp", []):
        name, x, z, y, layer, *rest = entry
        items = rest[0] if rest and isinstance(rest[0], list) else []
        description = "可抽取：" + "、".join(str(item) for item in items) if items else None
        add("dispenser", name, x, z, y, layer, None, description)

    if zd_dir is not None:
        append_zd_markers(pois, used, zd_dir)

    order = {category: index for index, category in enumerate(CATEGORY_ORDER)}
    pois.sort(key=lambda item: (order.get(item["category"], 99), item["name"], item["z"], item["x"]))
    return pois


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path, help="Path to zelda-maps totkdata.js")
    parser.add_argument("output", type=Path, help="Output pois.json path")
    parser.add_argument(
        "zd_markers",
        type=Path,
        nargs="?",
        help="Optional path to zeldadungeon/maps public/totk/markers",
    )
    parser.add_argument(
        "--name-zh-map",
        type=Path,
        default=None,
        help="Optional JSON map of 'category|name' to Chinese display names",
    )
    parser.add_argument(
        "--description-zh-map",
        type=Path,
        default=None,
        help="Optional JSON map of English descriptions to Chinese descriptions",
    )
    args = parser.parse_args()

    source = parse_js(args.source.read_text(encoding="utf-8"))
    pois = build(source, args.zd_markers)
    zh_map_path = args.name_zh_map
    if zh_map_path is None:
        default_map = Path("data/poi/name_zh_map.json")
        if default_map.is_file():
            zh_map_path = default_map
    zh_map: dict[str, str] = {}
    if zh_map_path is not None and zh_map_path.is_file():
        zh_map = json.loads(zh_map_path.read_text(encoding="utf-8"))
    for poi in pois:
        key = f"{poi['category']}|{poi['name']}"
        poi["name_zh"] = zh_map.get(key, poi["name"])
    desc_map_path = args.description_zh_map
    if desc_map_path is None:
        default_desc_map = Path("data/poi/description_zh_map.json")
        if default_desc_map.is_file():
            desc_map_path = default_desc_map
    desc_map: dict[str, str] = {}
    if desc_map_path is not None and desc_map_path.is_file():
        desc_map = json.loads(desc_map_path.read_text(encoding="utf-8"))
    for poi in pois:
        description = poi.get("description")
        if not description:
            poi["description_zh"] = None
        elif description in desc_map:
            poi["description_zh"] = desc_map[description]
        else:
            poi["description_zh"] = description
    payload = {
        "version": 1,
        "description": "Bundled TOTK POI markers for the Android companion.",
        "source": (
            "https://github.com/diggdirk04/zelda-maps (totkdata.js) + "
            "https://github.com/zeldadungeon/maps (public/totk/markers)"
        ),
        "licenseNotice": (
            "Marker data compiled by zelda-maps; its THIRD_PARTY_NOTICES lists TotK "
            "shrine/lightroot/tower/Korok/dispenser/shop data as CC0 (Alshival's Data "
            "Service TOTK map) and also credits Zelda Dungeon for positions. Additional "
            "caves/chests/services/boss markers come from zeldadungeon/maps (no license "
            "stated; personal use). Verify before redistribution. Nintendo map tiles and "
            "icons are not included."
        ),
        "pois": pois,
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(
        json.dumps(payload, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    counts: dict[str, int] = {}
    for poi in pois:
        counts[poi["category"]] = counts.get(poi["category"], 0) + 1
    print(f"Wrote {len(pois)} POIs to {args.output}")
    for category in CATEGORY_ORDER:
        if counts.get(category):
            print(f"  {category}: {counts.get(category, 0)}")


if __name__ == "__main__":
    main()
