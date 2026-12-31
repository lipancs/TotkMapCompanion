# TOTK Companion

Tears of the Kingdom PC Recomp 的 Android 原生动态地图伴侣。手机通过 Wi-Fi 直接连接
PC 上的只读 Control Socket，读取林克位置与朝向，在本地地图画布上显示位置、图层、
POI 与收集进度。

> 当前阶段：可构建的首期 MVP（v0.1.0），并已在真机完成首次联调。控制 Socket 协议
> 已按 Recomp v0.6.0-rc4 源码核查；Android 工程包含直连客户端、自动重连、三层
> 地图画布、POI 数据与 Room 本地进度。2026-12-30 在 Xiaomi 24122RKC7C
>（Android 17）上连接 `192.168.99.28:17777` 验证了真实游戏数据。

## 已实现

- **Control Socket 直连**：TCP + JSON Lines，客户端轮询 `pos` / `state`。
- **协议适配层**：`RecompProtocol` / `TcpRecompClient`，解析 `{"ok":true,"data":...}`
  与 `{"ok":false,"error":"..."}`，区分 `No save loaded` 与真实错误。
- **连接管理**：连接状态、断线检测、指数退避自动重连、手动断开、错误提示。
- **实时位置**：显示 x / y / z、朝向北偏角，地图上绘制带朝向的林克箭头。
- **三层地图**：地表 / 天空 / 地底，支持自动识别（按 y 坐标）与手动切换。
- **地图底图**：支持多级高清瓦片（类似 totk-progress 的 LOD 方案，按缩放级别选择
  清晰度）与单张底图回退；APK 不打包任天堂地图资源。
- **地图交互**：拖动、双指缩放、位置跟随；手动拖动暂停跟随。
- **POI**：内置 43 类、3768 个标记（神庙、呀哈哈、破魔之根、宝箱、服装、洞穴、
  深穴、井、驿站、商店、Boss、怪物等），支持分组筛选、完成 / 收藏标记和备注。
- **中英文双语**：POI 名称、描述、区域以及全部界面文案支持中文 / English 切换；
  左侧菜单和连接页均可切换语言，设置持久化保存。
- **左侧树状菜单**：图层、跟随、POI 分组树（可展开/收起、逐项勾选并显示当前图层
  数量）以及地图背景设置统一收进左侧“☰ 地图元素”面板；采用紧凑标签、分类搜索、
  分组全选和自定义小复选框，减少纵向占用；菜单展开时点击地图区域会自动收起。
- **地图模式（参考 Purah Pad）**：完整 / 雷达（50–1000 m 可调半径）/ 剧透保护
  （仅显示已完成或收藏）；支持隐藏已完成。
- **附近目标雷达**：地图左上“📡 附近”按距离列出雷达范围内目标，显示分类与距离。
- **英雄之路与探索迷雾**：记录林克实时轨迹并持久化，地图绘制轨迹；可按本地轨迹
  单元格显示探索迷雾。
- **本地持久化**：Room（POI 进度）+ DataStore（连接与地图设置）。

## 构建

环境要求：

- JDK 17
- Android SDK Platform 34、Build-Tools 34.0.0

Android SDK 路径通过 `ANDROID_HOME` 或 `android/local.properties` 的 `sdk.dir`
指定。然后：

```bash
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

输出 APK：

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

## 使用

1. 在 PC 上启动 TOTK PC Recomp，并在 F1 菜单的 Game 页启用
   “Connection for map apps”，或在 `totk.ini` 的 `[companion apps]` 下设置
   `control = 7777`，或设置环境变量 `TOTK_CONTROL=7777`。
   **注意：** Recomp 默认固定监听 `127.0.0.1`，不支持修改监听地址；请同时启动端口
   转发工具把 Control Socket 转发到 `0.0.0.0`。Steam Deck 环境可使用配套的
   [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)；其他环境
   请自备端口转发工具。
2. 安装 APK 到 Android 手机；手机与 PC 连接同一 Wi-Fi。
3. 在“连接”页填写 PC 地址与端口，点击“连接”。
4. 在“地图”页查看林克位置与三层地图；点击左上角“☰ 地图元素”打开左侧树状菜单，
   切换图层、跟随、POI 分类和地图背景。
5. 在“POI”页按“收集品 / 地点 / 服务与商店 / 怪物与 Boss”分组浏览、搜索和
   管理完成状态。
6. 地图背景默认不打包。可在左侧菜单点击“导入当前图层地图”选择本地图片，或将
   `surface` / `sky` / `depths` 图片放到应用专属目录
   `/sdcard/Android/data/com.totkcompanion/files/maps/`（支持 webp / png / jpg）。

   示例：

   ```bash
   adb push surface.webp /sdcard/Android/data/com.totkcompanion/files/maps/surface.webp
   adb push sky.webp     /sdcard/Android/data/com.totkcompanion/files/maps/sky.webp
   adb push depths.webp  /sdcard/Android/data/com.totkcompanion/files/maps/depths.webp
   ```

   底图约定：横向覆盖游戏坐标 `x -5000..5000`，纵向覆盖 `z -4000..4000`，北朝上。
   详见 [data/map/README.md](data/map/README.md)。
7. 高清瓦片放入 `/sdcard/Android/data/com.totkcompanion/files/maps/tiles/`：
   支持 `tiles/<layer>/<0..6>/<col>_<row>.jpg` 七级金字塔，以及 totk-progress 的
   `tiles/<layer>/<02|01|00>/...` 输出格式。存在瓦片时 App 自动优先使用高清瓦片，
   地图放大时按屏幕比例选择足够清晰的级别，不再拉伸模糊。

## 端口转发

TOTK PC Recomp 默认提供的林克位置端口监听地址为 `127.0.0.1`，且**不支持更改**。
手机与 PC 即使连接同一 Wi-Fi，也无法直接访问 PC 的回环地址，因此需要使用端口转发
工具把 Control Socket 转发到 `0.0.0.0`（或 PC 的局域网地址）。

Steam Deck 环境下可使用配套的端口转发插件：

- [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)

该插件针对 Steam Deck 使用；Windows / Linux 等其他环境请自备端口转发工具。

使用方式：在运行 Recomp 的 Control Socket 后，启动转发工具将
`127.0.0.1:<control端口>` 转发到 `0.0.0.0:<监听端口>`，然后在 Android App 的
“连接”页填写运行 Recomp 设备的局域网 IP 和转发后的端口。

## 真机联调结果（2026-12-30）

- 设备：Xiaomi `24122RKC7C`，Android 17，通过无线调试部署。
- 连接：`192.168.99.28:17777`，App 冷启动后自动重连成功。
- 实测 `state`：`game=1.4.3`、`recomp=0.6.0-rc4+5fc12477`、`in_world=true`、
  `fps≈30`。
- 实测 `pos`：`x=483.08, y=282.10, z=-2925.72, yaw=-109.2, heading=289.2`；
  多次截图期间坐标持续变化（`508.5 → 490.8 → 483.1`）。
- 页面：地图、连接、POI 均可正常打开，无崩溃日志。
- 地图底图：已在本机验证地表 / 天空 / 地底三张底图加载与 POI / 林克箭头对齐。
- 高清瓦片：已推送地表 / 天空 / 地底三层 7 级瓦片金字塔（每层 5461 张，564px，
  共约 307MB），验证了默认缩放与临时 20 倍缩放下的清晰度。
- 左侧树状菜单：已验证图层、跟随、POI 分组树与数量显示；POI 页共 3768 项。
- 菜单优化：紧凑图层 / 模式 / 显示标签、分类搜索、分组全选与小复选框已真机验证。
- Purah Pad 功能：地图模式、隐藏已完成、附近目标雷达、英雄之路轨迹和探索迷雾已接入；
  真机验证了附近面板与菜单项，轨迹表已写入记录。
- 中英文双语：已验证中文 / English 界面切换、中文 POI 名称与区域、英文菜单和连接页。
- 真机截图：[地图](docs/screenshots/device-map.png)、
  [左侧树状菜单](docs/screenshots/device-map-menu.png)、
  [附近目标](docs/screenshots/device-nearby.png)、
  [20 倍放大](docs/screenshots/device-map-zoom20.png)、
  [天空](docs/screenshots/device-map-sky.png)、
  [地底](docs/screenshots/device-map-depths.png)、
  [连接](docs/screenshots/device-connection.png)、[POI](docs/screenshots/device-poi.png)、
  [English 菜单](docs/screenshots/device-map-menu-en.png)、
  [English POI](docs/screenshots/device-poi-en.png)、
  [English 连接页](docs/screenshots/device-connection-en.png)。
- 真实响应样本：[protocol/samples](protocol/samples)。

## 项目结构

```text
android/                 Android 原生工程（Kotlin + Compose）
  app/src/main/java/com/totkcompanion/
    data/connection/     连接管理与自动重连
    data/protocol/       Control Socket 协议适配
    data/local/          Room 数据库
    data/repository/     POI 仓库
    data/settings/       DataStore 设置
    domain/              图层识别、坐标转换、模型
    ui/                  Compose 页面与地图画布
  app/src/main/assets/poi/pois.json
data/poi/                 POI 数据生成脚本与说明
data/map/                 地图底图格式与导入说明
protocol/                 协议核验笔记与 JSON 样本
docs/                     架构、测试、许可说明
project.md                项目文档
```

## 已知限制

- 地图底图 / 高清瓦片默认不打包；需用户导入或放入应用专属目录。高清瓦片优先，
  单张底图仅作为回退（1500×1200，放大后清晰度有限）。
- Recomp 的 `pos` 不提供图层字段，图层由 y 坐标推断（`y >= 750` 天空，
  `y < -50` 地底），可能存在边界误差。
- 协议是请求 / 响应模式，不是服务端推送；当前 `pos` 每 500 ms 轮询一次，`state`
  每 5 秒轮询一次。
- 自动重连、三层切换的手势交互尚未在真机上做破坏性测试。
- 尚未实现用户自定义 POI、进度导入导出；详见 [project.md](project.md) 的后续阶段。
- Purah Pad 中依赖 PC 游戏内存 / 存档读取的功能（实时背包、任务日志、图鉴/相册、
  双向游戏图钉、商店库存、实时 NPC/动植物等）不在当前 Control Socket 能力范围内，
  未在本项目中实现。

## 文档

- [项目文档](project.md)
- [协议核验笔记](protocol/protocol-notes.md)
- [架构说明](docs/architecture.md)
- [测试说明](docs/testing.md)
- [许可与数据来源](docs/licensing.md)

## 命令行协议探针

在 PC 上可先用 `protocol/control-probe.py` 验证真实游戏响应（仅依赖 Python 标准库）：

```bash
python3 protocol/control-probe.py --host 127.0.0.1 --port 7777 pos
python3 protocol/control-probe.py --host 192.168.1.50 --port 7777 --watch
```

## 数据来源

内置 POI 标记来自 [zelda-maps](https://github.com/diggdirk04/zelda-maps) 的 TOTK
标记数据以及 [zeldadungeon/maps](https://github.com/zeldadungeon/maps) 的
`public/totk/markers`，经 `data/poi/build_poi_assets.py` 转换。再分发前请阅读
[docs/licensing.md](docs/licensing.md)。本项目不包含任天堂地图瓦片、图标或游戏资源文件。
中文 POI 名称 / 描述由 `data/poi/translate_poi_names.py` 与
`translate_descriptions.py` 基于英文数据生成，并做游戏术语归一化；机器译名可能与
官方本地化存在差异。
