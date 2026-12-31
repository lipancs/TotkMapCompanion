# POI 数据

`android/app/src/main/assets/poi/pois.json` 由脚本生成，不要手工编辑。

来源：

- `zelda-maps` 仓库的 `totkdata.js`（`https://github.com/diggdirk04/zelda-maps`）
- `zeldadungeon/maps` 仓库的 `public/totk/markers`（洞穴、宝箱、服务、Boss 等）

重新生成：

```bash
git clone --depth 1 https://github.com/diggdirk04/zelda-maps.git tmp/zelda-maps
git clone --depth 1 https://github.com/zeldadungeon/maps.git tmp/zd-maps
python3 data/poi/build_poi_assets.py \
  tmp/zelda-maps/totkdata.js \
  android/app/src/main/assets/poi/pois.json \
  tmp/zd-maps/public/totk/markers
```

中文名称 / 描述缓存：

```bash
python3 data/poi/translate_poi_names.py \
  android/app/src/main/assets/poi/pois.json \
  data/poi/name_zh_map.json
python3 data/poi/translate_descriptions.py \
  android/app/src/main/assets/poi/pois.json \
  data/poi/description_zh_map.json
```

`build_poi_assets.py` 会自动读取 `data/poi/name_zh_map.json` 与
`data/poi/description_zh_map.json`。中文译名由机器翻译并按 TOTK 术语归一化生成，
可能与官方本地化存在差异。

字段：

- `id`：由分类、名称、坐标生成的稳定哈希 ID。
- `name`（英文名）、`name_zh`（中文名）、`category`（43 类，如 shrine / korok /
  lightroot / chest / cave / stable / hinox 等）、`layer`。
- `x`、`z`：游戏世界坐标；`z` 已从 zelda-maps 的“+Z 为北”转换为 Recomp 的
  “-Z 为北”（取反）；`y`：高度（部分数据可能缺失）。
- `region`、`description`（英文描述）、`description_zh`（中文描述）、`source`。

图层按 `y >= 750` 为天空、`y < -50` 为地底、其余为地表。

许可注意：`zelda-maps` 原始代码是 MIT，但标记数据的再分发许可存在不确定性；
`zeldadungeon/maps` 未声明许可证。详见 [docs/licensing.md](../../docs/licensing.md)。
