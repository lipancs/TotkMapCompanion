#!/usr/bin/env python3
"""Build a Chinese display-name cache for POI names.

English names come from the community marker data. Chinese names are generated
with a terminology-normalized machine translation pass, then stored in
data/poi/name_zh_map.json so the app build does not need network access.

Usage:
    python3 data/poi/translate_poi_names.py \
        android/app/src/main/assets/poi/pois.json \
        data/poi/name_zh_map.json
"""
from __future__ import annotations

import argparse
import json
import re
import time
import urllib.parse
import urllib.request
from pathlib import Path

CATEGORY_ZH = {
    "shrine": "神庙", "korok": "呀哈哈", "lightroot": "破魔之根", "chest": "宝箱",
    "armor": "服装", "unique_weapon": "独特武器", "sage_will": "贤者遗志",
    "old_map": "旧地图", "yiga_schematic": "依盖队设计图", "dragon_tear": "龙之泪",
    "stone_tablet": "石碑", "large_zonaite": "大左纳乌矿", "tower": "鸟望台",
    "cave": "洞穴", "chasm": "深穴", "well": "井", "village": "村庄",
    "stable": "驿站", "dungeon": "地牢", "tech_lab": "研究所",
    "goddess_statue": "女神像", "cooking_pot": "烹饪锅", "cherry_tree": "樱花树",
    "hudson_sign": "哈德逊告示牌", "koltin_balloon": "科汀气球",
    "ascend_point": "通天术点", "other_gate": "其他传送门",
    "dispenser": "装置制造机", "inn": "旅馆", "general_store": "杂货店",
    "armor_shop": "防具店", "other_shop": "其他商店", "bargainer": "魔人像",
    "great_fairy": "大妖精之泉", "hinox": "西诺克斯", "stone_talus": "岩石巨人",
    "gleeok": "三头龙", "lynel": "莱尼尔", "flux_construct": "方块魔像",
    "frox": "巨霸伽马", "molduga": "莫尔德拉吉", "gloom_spawn": "瘴气之手",
    "dungeon_boss": "地牢 Boss",
}

GENERIC_TERMS = {
    "shrine": "Shrine", "lightroot": "Lightroot", "tower": "Skyview Tower",
    "cave": "Cave", "chasm": "Chasm", "well": "Well", "village": "Village",
    "stable": "Stable", "dungeon": "Dungeon", "tech_lab": "Tech Lab",
    "goddess_statue": "Goddess Statue", "cooking_pot": "Cooking Pot",
    "cherry_tree": "Cherry Tree", "hudson_sign": "Hudson Sign",
    "koltin_balloon": "Koltin Balloon", "ascend_point": "Ascend Point",
    "other_gate": "Other Travel Gate", "dispenser": "Device Dispenser",
    "inn": "Inn", "general_store": "General Store", "armor_shop": "Armor Shop",
    "other_shop": "Other Shops", "bargainer": "Bargainer Statue",
    "great_fairy": "Great Fairy", "hinox": "Hinox", "stone_talus": "Stone Talus",
    "gleeok": "Gleeok", "lynel": "Lynel", "flux_construct": "Flux Construct",
    "frox": "Frox", "molduga": "Molduga", "gloom_spawn": "Gloom Spawn",
    "dungeon_boss": "Dungeon Boss", "dragon_tear": "Dragon's Tear",
    "stone_tablet": "Stone Tablet", "large_zonaite": "Large Zonaite Deposit",
    "chest": "Treasure Chest", "sage_will": "Sage's Will", "old_map": "Old Map",
    "yiga_schematic": "Yiga Schematic", "unique_weapon": "Unique Weapon",
}

SUFFIX_TERMS = {
    "shrine": ("Shrine", "神庙"),
    "lightroot": ("Lightroot", "破魔之根"),
    "tower": ("Skyview Tower", "鸟望台"),
    "cave": ("Cave", "洞窟"),
    "chasm": ("Chasm", "深穴"),
    "well": ("Well", "井"),
    "stable": ("Stable", "驿站"),
    "village": ("Village", "村"),
    "great_fairy": ("Great Fairy", "大妖精之泉"),
    "hinox": ("Hinox", "西诺克斯"),
    "stone_talus": ("Stone Talus", "岩石巨人"),
    "gleeok": ("Gleeok", "三头龙"),
    "lynel": ("Lynel", "莱尼尔"),
    "flux_construct": ("Flux Construct", "方块魔像"),
    "frox": ("Frox", "巨霸伽马"),
    "molduga": ("Molduga", "莫尔德拉吉"),
    "gloom_spawn": ("Gloom Spawn", "瘴气之手"),
    "dungeon_boss": ("Dungeon Boss", "地牢 Boss"),
}

PHRASES = {
    "Lookout Landing": "监视堡垒",
    "Great Sky Island": "初始空岛",
    "Korok Forest": "克洛格森林",
    "Great Hyrule Forest": "海拉鲁大森林",
    "Hyrule Castle": "海拉鲁城堡",
    "Temple of Time": "时之神殿",
    "Death Mountain": "死亡之山",
    "Lake Hylia": "海利亚湖",
    "Hyrule Field": "海拉鲁平原",
    "Gerudo": "格鲁德",
    "Hyrule": "海拉鲁",
    "Zora": "卓拉",
    "Rito": "利特",
    "Goron": "鼓隆",
    "Eldin": "奥尔丁",
    "Hebra": "海布拉",
    "Necluda": "内克鲁达",
    "Lanayru": "拉聂尔",
    "Faron": "费罗尼",
    "Akkala": "阿卡莱",
    "Korok": "克洛格",
    "Yiga": "依盖队",
    "Great Fairy Fountain": "大妖精之泉",
    "Malanya Spring": "马拉尼亚之泉",
    "Hinox": "西诺克斯",
    "Stone Talus": "岩石巨人",
    "Gleeok": "三头龙",
    "Lynel": "莱尼尔",
    "Flux Construct": "方块魔像",
    "Frox": "巨霸伽马",
    "Molduga": "莫尔德拉吉",
    "Gloom Spawn": "瘴气之手",
    "Dungeon Boss": "地牢 Boss",
    "Arrow": "箭",
    "Arrows": "箭",
    "Amber": "琥珀",
    "Rocket": "火箭",
    "Fan": "风扇",
    "Wing": "翼",
}

ASCII_ID = re.compile(r"^[\s_-]*[A-Za-z0-9_-]*$")
CJK_SPACE = re.compile(r"(?<=[\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff])")


def preprocess(name: str, category: str) -> tuple[str, str]:
    text = name.strip()
    term = GENERIC_TERMS.get(category)
    if term and text.startswith(term):
        rest = text[len(term):]
        if ASCII_ID.match(rest) and (not rest.strip() or re.search(r"[0-9_]", rest)):
            suffix = rest.strip()
            label = CATEGORY_ZH.get(category, term)
            return (f"{label} {suffix}".strip() if suffix else label), ""

    suffix_pair = SUFFIX_TERMS.get(category)
    suffix_zh = ""
    if suffix_pair:
        english, chinese = suffix_pair
        pattern = re.compile(rf"^(.*?)\s+{re.escape(english)}$", re.IGNORECASE)
        match = pattern.match(text)
        if match:
            text = match.group(1).strip()
            suffix_zh = chinese

    for english, chinese in sorted(PHRASES.items(), key=lambda item: -len(item[0])):
        text = re.sub(rf"\b{re.escape(english)}\b", chinese, text, flags=re.IGNORECASE)
    return text.strip(), suffix_zh

def postprocess(text: str) -> str:
    text = text.strip()
    text = text.replace("神社", "神庙")
    text = text.replace("格鲁多", "格鲁德")
    text = text.replace("光之根", "破魔之根").replace("光根", "破魔之根")
    text = CJK_SPACE.sub("", text)
    return text


def translate_batch(lines: list[str]) -> list[str]:
    joined = "\n".join(lines)
    url = (
        "https://translate.googleapis.com/translate_a/single"
        "?client=gtx&sl=en&tl=zh-CN&dt=t&q=" + urllib.parse.quote(joined)
    )
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(request, timeout=30) as response:
        data = json.loads(response.read().decode("utf-8"))
    translated = "".join(segment[0] for segment in data[0])
    result = translated.split("\n")
    if len(result) != len(lines):
        # Fallback: translate one by one if line boundaries were lost.
        result = []
        for line in lines:
            one_url = (
                "https://translate.googleapis.com/translate_a/single"
                "?client=gtx&sl=en&tl=zh-CN&dt=t&q=" + urllib.parse.quote(line)
            )
            one_request = urllib.request.Request(one_url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(one_request, timeout=30) as response:
                one_data = json.loads(response.read().decode("utf-8"))
            result.append("".join(segment[0] for segment in one_data[0]))
            time.sleep(0.15)
    return result


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("pois", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--batch", type=int, default=40)
    args = parser.parse_args()

    data = json.loads(args.pois.read_text(encoding="utf-8"))
    pois = data.get("pois", [])
    pairs: dict[str, str] = {}
    suffixes: dict[str, str] = {}
    for poi in pois:
        key = f"{poi['category']}|{poi['name']}"
        if key not in pairs:
            source, suffix = preprocess(poi["name"], poi["category"])
            pairs[key] = source
            suffixes[key] = suffix

    existing: dict[str, str] = {}
    if args.output.is_file():
        existing = json.loads(args.output.read_text(encoding="utf-8"))

    pending = [(key, text) for key, text in pairs.items() if key not in existing and re.search(r"[A-Za-z]", text)]
    direct = [(key, text) for key, text in pairs.items() if key not in existing and not re.search(r"[A-Za-z]", text)]
    for key, text in direct:
        existing[key] = postprocess(text + suffixes.get(key, ""))

    for start in range(0, len(pending), args.batch):
        batch = pending[start:start + args.batch]
        lines = [text for _, text in batch]
        for attempt in range(5):
            try:
                translated = translate_batch(lines)
                break
            except Exception as error:
                print(f"batch {start} attempt {attempt + 1} failed: {error}", flush=True)
                time.sleep(5 * (attempt + 1))
        else:
            raise RuntimeError("translation failed after retries")
        for (key, _), zh in zip(batch, translated):
            existing[key] = postprocess(zh + suffixes.get(key, ""))
        args.output.write_text(
            json.dumps(existing, ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )
        print(f"translated {min(start + len(batch), len(pending))}/{len(pending)}", flush=True)
        time.sleep(0.25)

    args.output.write_text(
        json.dumps(existing, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print(f"wrote {len(existing)} Chinese names to {args.output}")


if __name__ == "__main__":
    main()
