# TOTK Android 动态地图伴侣项目文档

- **项目名称**：TOTK Companion（Android 动态地图伴侣）
- **文档版本**：1.12
- **编写日期**：2026-12-30
- **客户端平台**：Android 原生 APK（Kotlin）
- **游戏运行平台**：Windows PC
- **游戏版本**：TOTK PC Recomp 0.6.0-rc4
- **通信方式**：TCP Socket / JSON Lines
- **网络环境**：手机与 PC 连接同一 Wi-Fi
- **网络约定**：Recomp 默认且固定监听 `127.0.0.1`，不支持修改；需通过端口转发工具
  转发到 `0.0.0.0`，Android 直接连接转发后的地址。Steam Deck 可使用
  [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)，其他环境
  请自备转发工具。
- **核心目标**：实时获取游戏角色位置，在 Android 地图上显示林克的位置、朝向及周边 POI。
- **文档修订**：
  - v1.1 移除 Windows LAN Bridge 方案，改为 Android 直接连接 Recomp Control Socket。
  - v1.2 完成 v0.6.0-rc4 Control Socket 协议核验，并补充首期实现状态。
  - v1.3 完成首期真机联调（Xiaomi 24122RKC7C / Android 17，Recomp 0.6.0-rc4+5fc12477）。
  - v1.4 增加地图底图加载（用户导入 / 应用目录自动加载），修正 POI 数据的 Z 轴方向。
  - v1.5 增加多级高清瓦片渲染（兼容 totk-progress 瓦片布局），放大时按缩放级别选择清晰度。
  - v1.6 扩展 43 类 / 3768 个 POI 标记，并将图层、跟随、POI 分类树与地图背景移入左侧可收缩菜单。
  - v1.7 参考 Purah Pad 补充地图模式、雷达半径、隐藏已完成、附近目标、英雄之路与探索迷雾。
  - v1.8 优化左侧树状菜单：紧凑标签、分类搜索、分组全选与更小复选框。
  - v1.9 菜单展开时点击地图区域自动收起菜单。
  - v1.10 POI 名称 / 描述 / 区域中英文双语，App 支持中文 / English 界面切换。
  - v1.11 补充端口转发说明：Recomp 默认固定监听 `127.0.0.1`，需使用 PortForwarderDecky 转发到 `0.0.0.0`。
  - v1.12 明确 PortForwarderDecky 仅用于 Steam Deck，其他环境需自备端口转发工具。

---

# 1. 项目概述

## 1.1 项目背景

TOTK PC Recomp 提供只读 Control Socket 接口，可以让外部 companion app 获取游戏状态。

本项目计划基于该接口开发一个 Android 原生动态地图应用。Windows PC 负责运行游戏并提供 Control Socket 接口，Android 手机负责地图显示、位置跟踪和收集进度管理。

## 1.2 首期建设目标

1. 开发 Android 原生 APK，不使用 WebView 作为主应用。
2. 手机通过 Wi-Fi 直接连接 Windows PC 上的 Control Socket。
3. 获取游戏中的林克实时坐标。
4. 在手机地图上实时显示林克当前位置。
5. 支持地表、天空、地底三个地图图层。
6. 自动识别当前所在地图图层（以协议实际提供的数据为准）。
7. 显示神庙、呀哈哈等重要 POI。
8. 支持地图缩放、拖动和位置跟随。
9. 支持连接断开检测及自动重连。
10. 支持本地保存 POI 收藏和完成状态。

## 1.3 后续扩展目标

- 林克朝向显示。
- 实时移动轨迹。
- 附近目标雷达。
- 神庙、呀哈哈等收集进度。
- 探索迷雾。
- 区域完成度统计。
- 离线地图。
- 用户自定义标记。
- 数据导入和导出。

## 1.4 项目边界

首期只读取游戏数据，不向游戏发送修改指令，不修改游戏存档，不注入游戏进程。

未经授权的任天堂游戏地图、图标、瓦片或其他衍生资源不得直接打包或公开再分发。

---

# 2. 总体技术架构

## 2.1 系统架构

```text
┌──────────────────────── Windows PC ────────────────────────┐
│                                                            │
│  TOTK PC Recomp                                            │
│                                                            │
│  Control Socket                                            │
│  PC_IP:7777                                                │
│                                                            │
└─────────────┬──────────────────────────────────────────────┘
              │
              │ Wi-Fi / TCP / JSON Lines（直连）
              │
┌─────────────▼────────────── Android 手机 ──────────────────┐
│                                                            │
│  TOTK Companion Android App                                │
│                                                            │
│  ├── TCP Socket 连接管理                                   │
│  ├── JSON Lines 协议解析                                   │
│  ├── 游戏坐标转换                                          │
│  ├── 地表/天空/地底图层识别                                │
│  ├── 地图渲染                                              │
│  ├── 林克实时位置                                          │
│  ├── POI 数据管理                                          │
│  └── 本地进度数据库                                        │
│                                                            │
└────────────────────────────────────────────────────────────┘
```

## 2.2 Windows 端

Windows PC 负责：

- 运行 TOTK PC Recomp。
- 启用 Control Socket。
- 直接向手机提供 Control Socket 数据。

Recomp 默认且固定监听 `127.0.0.1`，不支持修改监听地址。手机无法直接访问 PC 的
回环地址，需要使用端口转发工具将 Control Socket 转发到 `0.0.0.0`。Steam Deck
可使用 [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)；
其他环境请自备转发工具。本项目 Android 端连接转发后的设备地址与端口。

## 2.3 Android 端

Android 手机负责：

- 直接与 Windows PC 上的 Recomp Control Socket 建立 TCP 连接。
- 接收 JSON Lines 数据。
- 解析游戏坐标。
- 转换游戏坐标到地图坐标。
- 显示林克位置。
- 展示地图 POI。
- 管理本地收藏和收集进度。

---

# 3. Recomp Control Socket 接入

## 3.1 已知接口信息

针对 Recomp 0.6.0-rc4，相关功能资料描述了只读 Control Socket：

| 项目 | 当前已知信息 |
|---|---|
| 接口类型 | TCP Socket |
| 数据格式 | JSON Lines |
| 配置项 | `control = <port>` |
| 默认状态 | 关闭 |
| 示例端口 | 7777 |
| 启用入口 | Game → Companion apps |
| 主要用途 | 外部 companion app、地图及 tracker |

参考资料：

- https://github.com/valentderah/totk-pc-recomp
- https://github.com/valentderah/totk-pc-recomp/pull/1148
- https://github.com/valentderah/totk-pc-recomp/issues/1147

**注意：** 以上信息必须在实际使用的 rc4 构建中复核。请求命令、响应字段、坐标单位、坐标轴和朝向定义，需要以该版本源码、官方文档及实际测试为准。

## 3.2 协议核验任务

正式开发 Android 客户端前，需要完成以下验证：

- [x] 确认 Recomp 版本及具体 Git Commit：`v0.6.0-rc4`，tag commit `5fc12477597b9a9d5c62eb5e6e78467db7b6aed9`。
- [x] 查阅对应版本 Control Socket 文档：`docs/control.md`、`runtime/control.c`。
- [x] 确认 Control Socket 的启用方式：F1 菜单、`totk.ini` 的 `[companion apps] control`、或 `TOTK_CONTROL` 环境变量。
- [x] 确认实际端口：默认 7777。
- [x] 确认客户端是否需要主动发送命令：需要，客户端发送 `pos` / `state` 行命令。
- [x] 确认服务端主动推送还是客户端轮询：请求 / 响应模式，需客户端轮询。
- [x] 确认请求命令格式：一行一个纯文本命令，以 `\n` 结尾。
- [x] 确认 JSON Lines 消息边界：每行一条 JSON 响应，按请求顺序返回；最长请求行 512 字节。
- [x] 获取真实请求和响应样本：已获取真实 `help` / `pos` / `state` 响应，见 `protocol/samples/live-20261230-*`。
- [x] 确认坐标字段及单位：`x` / `y` / `z` 与存档 `PlayerStatus.SavePos` 一致，`y` 向上。
- [x] 确认坐标轴方向及原点：`+X` 向东、`+Z` 向南、北为 `-Z`；地图平面按 1/8 缩放。
- [x] 确认朝向字段及角度定义：`yaw` 0 指向 `+z`、90 指向 `+x`；`heading = 180 - yaw`，自北顺时针。
- [x] 确认地表、天空和地底的识别方式：协议无 `layer` 字段，按 `y` 推断（`y >= 750` 天空、`y < -50` 地底）。

详细核验结果见 [protocol/protocol-notes.md](protocol/protocol-notes.md)；实机验证项见
[docs/testing.md](docs/testing.md)。

**阶段 A 实机结果（2026-12-30）**：Android 17 手机连接 `192.168.99.28:17777`，
`pos` 返回林克坐标并持续更新，`state` 返回 `game=1.4.3`、
`recomp=0.6.0-rc4+5fc12477`、`in_world=true`。协议核验阶段验收通过；断线重连、
图层切换等场景仍需继续真机验证。

## 3.3 内部数据模型

建议在 Android 中建立独立协议适配层，不直接让地图模块依赖 Recomp 原始 JSON 字段。

```kotlin
interface RecompProtocol {
    suspend fun connect(host: String, port: Int)

    fun readMessages(): kotlinx.coroutines.flow.Flow<GameState>

    suspend fun close()
}

data class GameState(
    val x: Double?,
    val y: Double?,
    val z: Double?,
    val heading: Double?,
    val layer: MapLayer?,
    val raw: String
)

enum class MapLayer {
    SURFACE,
    SKY,
    DEPTHS,
    UNKNOWN
}
```

以上为应用内部数据结构，不代表 Recomp 的真实协议字段。

---

# 4. Android 原生应用设计

## 4.1 技术选型

| 模块 | 技术 |
|---|---|
| 开发语言 | Kotlin |
| UI | Jetpack Compose |
| UI 组件 | Material 3 |
| 异步处理 | Coroutines / Flow |
| TCP 通信 | Java Socket |
| JSON 解析 | kotlinx.serialization |
| 地图引擎 | MapLibre Native |
| 数据库 | Room |
| 配置管理 | DataStore |
| 构建工具 | Android Gradle Plugin |

## 4.2 页面设计

### 地图主页面

主要功能：

- 显示当前地图。
- 显示林克当前位置。
- 显示林克朝向。
- 地表、天空、地底切换。
- 神庙标记。
- 呀哈哈标记。
- POI 分类筛选。
- 地图缩放。
- 地图拖动。
- 位置跟随。

### 连接设置页面

主要功能：

- 设置 PC IP 地址。
- 设置 Control Socket 端口。
- 连接按钮。
- 断开按钮。
- 显示连接状态。
- 显示最近错误。
- 自动重连开关。

### POI 进度页面

主要功能：

- POI 分类。
- 收藏列表。
- 已完成列表。
- 未完成列表。
- 搜索。
- 用户备注。

## 4.3 连接状态

```kotlin
enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    GAME_UNAVAILABLE,
    ERROR
}
```

状态说明：

| 状态 | 说明 |
|---|---|
| DISCONNECTED | 未连接 |
| CONNECTING | 正在连接 |
| CONNECTED | 正常连接 |
| RECONNECTING | 正在重连 |
| GAME_UNAVAILABLE | Recomp 未启动或接口不可用 |
| ERROR | 连接或协议错误 |

## 4.4 位置更新机制

建议：

- 使用 Flow 传递位置数据。
- 地图标记单独更新。
- 不因位置变化重新创建整个地图。
- 设置合理的位置刷新频率。
- 断线后自动重连。
- 使用退避策略避免频繁重连。
- 用户主动断开后停止自动重连。
- 手动拖动地图时暂停自动跟随。

---

# 5. 地图系统设计

## 5.1 地图引擎

建议优先评估 MapLibre Native。

项目地址：

https://github.com/maplibre/maplibre-native

优势：

- 支持 Android 原生地图渲染。
- 支持矢量瓦片。
- 支持地图图层。
- 支持自定义标记。
- 支持离线地图数据方案。

## 5.2 参考项目

### TOTK Progress Map

https://github.com/phatnguyen-v1/totk-progress

参考方向：

- POI 数据组织。
- 神庙和呀哈哈分类。
- 收集进度管理。
- 地图交互设计。

### Purah Pad

https://github.com/raseruda/totk-recomp-purah-pad

参考方向：

- Recomp companion 功能。
- 游戏状态接入。
- 外部地图和辅助工具设计。

需要核实其是否兼容当前 rc4 Control Socket。

### Zelda Maps

https://github.com/diggdirk04/zelda-maps

参考方向：

- 地图数据结构。
- POI 展示。
- 地图交互设计。

以上项目仅作为技术参考。使用前需要核验代码、数据和资源许可证。

## 5.3 地图图层

首期支持三个图层：

| 图层 | 英文名称 | 说明 |
|---|---|---|
| 地表 | Surface | 海拉鲁地表 |
| 天空 | Sky | 天空岛 |
| 地底 | Depths | 地底世界 |

地图切换方式：

1. 优先使用 Recomp 提供的区域或图层字段。
2. 如果没有对应字段，再研究坐标高度和区域信息。
3. 自动识别不可靠时，保留手动切换。
4. 切换图层时同步更新对应 POI。

## 5.4 坐标转换

游戏世界坐标与地图坐标并不一定一致，需要建立坐标转换模块。

```text
游戏坐标 (x, y, z)
       |
       ▼
坐标轴校正
       |
       ▼
比例转换
       |
       ▼
偏移与旋转校准
       |
       ▼
地图坐标 (mapX, mapY)
       |
       ▼
地图屏幕坐标
```

需要确认：

- X/Y/Z 分别代表什么。
- 地图是否需要翻转 X 或 Y。
- 游戏坐标单位。
- 地图原点。
- 地图比例。
- 地图边界。
- 三个图层是否使用不同坐标范围。

建议使用至少三个分布较远的游戏内地标校准坐标。

## 5.5 POI 数据结构

```kotlin
data class Poi(
    val id: String,
    val name: String,
    val category: String,
    val layer: MapLayer,
    val x: Double,
    val y: Double,
    val source: String?,
    val description: String?
)
```

用户进度单独保存：

```kotlin
data class PoiProgress(
    val poiId: String,
    val completed: Boolean,
    val favorite: Boolean,
    val note: String?,
    val updatedAt: Long
)
```

这样更新 POI 数据时，不会覆盖用户已经记录的收藏和完成状态。

## 5.6 资源版权

需要注意：

- 开源代码许可证不等于游戏资源可以自由使用。
- MIT 许可证不代表任天堂地图、截图和图标可以随意再分发。
- 未经授权的游戏资源不要直接打包进 APK。
- 优先采用明确授权的数据。
- 必要时支持用户本地导入资源。
- 发布前检查代码、数据、图片、字体和第三方依赖的许可证。

---

# 6. 本地数据管理

## 6.1 Room 数据库

建议保存：

- POI 基础信息。
- POI 收藏状态。
- POI 完成状态。
- 用户备注。
- 用户标记。
- 可选的位置轨迹。

## 6.2 DataStore 配置

建议保存：

- PC IP 地址。
- Control Socket 端口。
- 自动重连设置。
- 默认地图图层。
- 地图跟随设置。
- POI 显示设置。

## 6.3 隐私要求

- 默认仅局域网通信。
- 不上传游戏坐标。
- 不上传用户进度。
- 不要求用户注册账号。
- 不依赖云端服务。
- 用户可以删除本地数据。

---

# 7. 项目开发阶段

## 阶段 A：协议核验

目标：确认 Recomp 可以稳定提供真实游戏位置。

交付物：

- Recomp 版本信息。
- 官方协议文档或源码依据。
- 真实 JSON 请求和响应样本。
- 坐标字段说明。
- 命令行测试客户端。

验收标准：

- 能稳定建立 TCP 连接。
- 能获取有效游戏状态。
- 能正确识别断开。
- 已确认坐标和刷新机制。

## 阶段 B：Android Socket MVP

目标：完成 Android 原生客户端的数据接收。

交付物：

- Android Studio 工程。
- Kotlin TCP 客户端。
- JSON Lines 解析器。
- 连接设置页面。
- 自动重连机制。

验收标准：

- 手机无需 USB 即可连接 PC。
- 可以持续接收位置。
- 断网后能够自动恢复。
- 能正确显示连接状态。

## 阶段 C：地图 MVP

目标：实现动态地图。

交付物：

- 地图页面。
- 坐标转换模块。
- 林克位置标记。
- 三层地图切换。
- 基础 POI 图层。

验收标准：

- 位置与游戏内实际位置基本一致。
- 坐标经过多个地标校准。
- 支持手动图层切换。
- 位置跟随和地图手动浏览正常。

## 阶段 D：收集进度和离线地图

目标：形成完整地图伴侣应用。

交付物：

- POI 分类筛选。
- 收藏和完成状态。
- Room 数据库。
- 数据导入导出。
- 离线地图缓存。

验收标准：

- App 重启后进度保留。
- POI 更新不覆盖用户进度。
- 无互联网时可以查看已缓存地图和本地数据。

---

# 8. 首期验收标准

| 编号 | 验收项目 | 验收标准 |
|---|---|---|
| T01 | 局域网连接 | 手机无需 USB 连接 PC |
| T02 | 只读接入 | 不修改游戏状态 |
| T03 | 实时位置 | 游戏移动时地图同步更新 |
| T04 | 断线恢复 | 网络恢复后自动重连 |
| T05 | 接口关闭提示 | Recomp 接口关闭时有明确提示 |
| T06 | 图层切换 | 可手动切换三层地图 |
| T07 | 自动识别 | 协议提供足够信息时自动识别 |
| T08 | POI 展示 | 显示神庙和呀哈哈 |
| T09 | 本地进度 | 收藏和完成状态持久化 |
| T10 | 网络安全 | 仅局域网直连，不暴露公网 |
| T11 | 离线能力 | 缓存数据可离线使用 |

---

# 9. 风险与待确认事项

| 风险 | 影响 | 解决方案 |
|---|---|---|
| Control Socket 协议未核实 | 无法解析位置 | 先检查源码和真实数据 |
| 坐标系不明确 | 地图位置错误 | 使用多个地标校准 |
| 图层识别不准确 | 地图切换错误 | 保留手动切换 |
| 地图资源版权不明确 | 发布风险 | 核验授权和许可证 |
| 地图资源过大 | APK 体积过大 | 地图数据与 APK 分离 |
| Android 后台限制 | 锁屏断开 | 后续评估前台服务 |

## 9.1 开发前需要确认

1. 当前 Recomp 的实际版本和 Git Commit。
2. Control Socket 官方协议文档。
3. 真实 JSON 请求和响应格式。
4. 位置数据是主动推送还是客户端轮询。
5. 游戏坐标和地图坐标的转换关系。
6. 三层地图资源的合法来源。
7. POI 数据的使用和再分发许可。

---

# 10. 推荐项目目录

```text
totk-companion/
│
├── android/
│   ├── app/
│   │   └── src/main/
│   │       ├── java/
│   │       │   └── .../
│   │       │       ├── data/
│   │       │       │   ├── local/
│   │       │       │   ├── protocol/
│   │       │       │   └── repository/
│   │       │       ├── domain/
│   │       │       ├── map/
│   │       │       ├── ui/
│   │       │       └── MainActivity.kt
│   │       └── AndroidManifest.xml
│   │
│   └── build.gradle.kts
│
├── protocol/
│   ├── protocol-notes.md
│   └── samples/
│
├── data/
│   ├── poi/
│   └── map/
│
├── docs/
│   ├── architecture.md
│   ├── testing.md
│   └── licensing.md
│
└── README.md
```

---

# 11. 参考资料

| 名称 | 地址 |
|---|---|
| TOTK PC Recomp | https://github.com/valentderah/totk-pc-recomp |
| Control Socket PR | https://github.com/valentderah/totk-pc-recomp/pull/1148 |
| Control Socket Issue | https://github.com/valentderah/totk-pc-recomp/issues/1147 |
| TOTK Progress Map | https://github.com/phatnguyen-v1/totk-progress |
| Purah Pad | https://github.com/raseruda/totk-recomp-purah-pad |
| Zelda Maps | https://github.com/diggdirk04/zelda-maps |
| MapLibre Native | https://github.com/maplibre/maplibre-native |

---

# 12. 实施建议

建议按照以下顺序实施：

1. **协议核验**：先确认 Recomp 能够稳定输出真实位置。
2. **Android Socket MVP**：在手机上先显示实时接收到的坐标。
3. **地图坐标校准**：使用多个游戏内地标校准地图位置。
4. **地图和 POI**：完成三层地图、神庙及呀哈哈展示。
5. **进度管理**：加入收藏、完成状态和本地数据库。
6. **离线能力**：最后加入地图缓存和资源导入。

**核心原则：先验证数据链路，再开发地图。**

不要在 Control Socket 协议、坐标转换和地图资源来源尚未确认时，直接投入完整地图开发。先确保 Recomp → Android 的数据链路稳定，可以显著降低后续返工成本。
