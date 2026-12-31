# 许可与数据来源

## 1. 项目自身代码

本项目代码目前未声明开源许可证（待项目所有者决定）。在明确许可证前，默认保留
所有权利。

## 2. Recomp Control Socket 协议

协议信息来自 [valentderah/totk-pc-recomp](https://github.com/valentderah/totk-pc-recomp)
的 `v0.6.0-rc4`：

- `docs/control.md`
- `runtime/control.c`

本项目只参考协议行为与字段定义，没有复制其 C 源码。

## 3. POI 标记数据

内置 `android/app/src/main/assets/poi/pois.json` 由
[diggdirk04/zelda-maps](https://github.com/diggdirk04/zelda-maps) 的
`totkdata.js` 转换而来：

- `zelda-maps` 原代码为 MIT 许可。
- 其 `THIRD_PARTY_NOTICES.md` 将 TotK 的神庙 / 破魔之根 / 鸟望台 / 呀哈哈 /
  装置制造机 / 商店数据来源列为“Alshival's Data Service TOTK map”，许可为 CC0。
- 同时该文件注明 TotK 位置与图标也使用 `zeldadungeon/maps`，后者**未声明许可证**
  （标注为个人使用）。
- 新增的洞穴 / 深穴 / 井 / 宝箱 / 服装 / 服务设施 / Boss / 怪物等标记来自
  `zeldadungeon/maps` 的 `public/totk/markers`，该仓库同样**未声明许可证**。
- 因而这些标记数据的再分发许可存在不确定性。若用于公开发布，请先核验并替换为
  明确授权的数据，或移除内置数据、改为用户本地导入。

`data/poi/build_poi_assets.py` 可重新生成该文件，转换过程不包含任何图片或地图瓦片。
中文 POI 名称 / 描述由机器翻译生成并做术语归一化，仅作为显示辅助，可能与官方
本地化不同；不涉及额外游戏资源。

## 4. 地图底图

APK **不包含**任何游戏地图图片或瓦片。地图背景由用户自行提供：

- 在 App 内点击“导入当前图层地图”选择本地图片；
- 或放入应用专属目录 `files/maps/{surface|sky|depths}.webp|png|jpg`。

本次联调使用的三张 1500×1200 底图来自 `zelda-maps` 的 `site/maps/totk_*.webp`，
仅通过 ADB 推送到测试手机的本地目录，未写入 APK 或代码仓库。`zelda-maps` 说明
其底图来自官方美术、攻略扫描与社区地图项目，版权归 Nintendo；如需公开再分发，
请先取得授权或替换为自有 / 用户本地生成的底图。

高清瓦片测试使用 `zeldadungeon/maps` 仓库的 `public/totk/tiles/`（地表 / 天空 /
地底各 7 级，5461 张/层）。该仓库未声明许可证，仅通过 ADB 推送到测试手机本地目录，
未写入 APK 或代码仓库。请勿公开再分发这些瓦片；也可以用用户自己的游戏文件通过
`totk-progress` 生成瓦片后放到同一目录。

## 5. 不包含的任天堂资源

本项目**没有**打包或再分发以下内容：

- 游戏地图瓦片；
- 游戏图标、截图、模型、音频；
- 存档文件或游戏数据文件；
- 来自游戏 `romfs` 的本地化文本。

后续若要加入更多地图资源，应优先：

1. 使用明确授权的数据；
2. 支持由用户从自有游戏文件在本地生成图块（类似 `totk-progress`）；
3. 支持用户导入本地图片 / 瓦片（当前已支持单张底图导入）。

## 6. 参考项目

- [totk-progress](https://github.com/phatnguyen-v1/totk-progress)（MIT）：
  地图瓦片坐标系、图层 y 阈值与 POI 设计参考。
- [Purah Pad](https://github.com/raseruda/totk-recomp-purah-pad)（MIT）：
  参考其 companion 功能规划；本项目未复制其代码。
- [zelda-maps](https://github.com/diggdirk04/zelda-maps)（MIT）：
  标记数据来源，详见第 3 节。

## 7. 依赖许可

主要依赖：AndroidX、Jetpack Compose、Material Components、Kotlin Coroutines、
kotlinx.serialization、Room、DataStore。发布前应运行依赖许可证检查并随 APK 提供
相应声明。
