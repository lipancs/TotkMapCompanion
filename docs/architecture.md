# 架构说明

## 1. 模块划分

```text
Android App
├── ui
│   ├── connection  ConnectionScreen + ConnectionViewModel
│   ├── map         MapScreen + MapViewModel + MapCanvas
│   └── poi         PoiScreen + PoiViewModel
├── data
│   ├── protocol    RecompProtocol, TcpRecompClient, JSON 模型
│   ├── connection  ConnectionManager（连接生命周期与轮询）
│   ├── settings    DataStore 设置
│   ├── local       Room 数据库（POI 与进度）
│   └── repository  PoiRepository（资产导入、进度合并）
└── domain
    ├── GameState / ServerInfo / ConnectionState
    ├── MapLayer / LayerDetector
    ├── MapProjection（坐标转换）
    └── Poi / PoiCategory / PoiProgress
```

依赖方向：`ui → data → domain`。协议原始字段只出现在 `data.protocol`，地图与页面
使用领域模型。

## 2. 连接生命周期

`ConnectionManager` 持有一个协程 Job，流程：

```text
DISCONNECTED
   │ connect(host, port)
   ▼
CONNECTING ──失败──► ERROR（自动重连关闭）
   │                     │
   │ 成功                └─ 自动重连开启 → RECONNECTING（退避）
   ▼                                              │
CONNECTED ── Socket 异常 / 协议错误 ───────────────┘
   │
   ├─ 用户 disconnect() → DISCONNECTED（停止重连）
   └─ pos 返回 No save loaded → 保持 CONNECTED，显示提示
```

- 连接成功：立即 `state`，随后循环 `state`（5s）与 `pos`（500ms）。
- 每次请求与响应都在 `Mutex` 内串行执行，保证请求顺序与响应一一对应。
- 连接断开或协议错误时关闭 Socket；`autoReconnect` 打开则指数退避重连。
- 用户主动断开或关闭自动重连时，不自动重连。

## 3. 图层与地图

- 自动图层：`LayerDetector.detect(y)`（`y >= 750` 天空，`y < -50` 地底）。
- 手动图层：`LayerSelection` 可覆盖为地表 / 天空 / 地底。
- 地图画布：Compose `Canvas` 绘制底图、坐标网格、世界边界、POI 与林克箭头。
- 左侧树状菜单：`MapElementMenu` 覆盖在地图左侧，默认收起；点击“☰ 地图元素”
  展开，包含图层单选、跟随开关、按 `PoiGroup` 分组的 `PoiCategory` 可展开树
  （显示已选分类数 / 分类总数 / 当前图层标记数）、地图模式、雷达半径、
  隐藏已完成、英雄之路、探索迷雾以及地图背景设置。顶栏只保留标题、连接状态和当前位置。
  菜单宽 280dp；图层 / 模式 / 显示开关使用紧凑 `FilterChip`，POI 树支持分类搜索、
  分组全选与自定义小复选框，降低纵向占用。
  菜单展开时，`MapCanvas` 的点击手势优先收起菜单，不触发 POI 选择。
- 国际化：`AppLanguage`（ZH / EN）存入 DataStore；`TotkApp` 通过
  `LocalAppLanguage` 提供当前语言，`AppStrings` 提供全部界面文案。左侧菜单和连接页
  均有中文 / English 切换。POI 名称使用 `name`（英文）与 `nameZh`（中文），描述使用
  `description` / `descriptionZh`，区域名通过 `localizeRegion` 映射；连接错误消息通过
  `localizeMessage` 映射为英文。
- 地图模式：`MapViewModel` 按 `MapMode` 过滤 POI：
  - `FULL`：当前图层全部标记；
  - `RADAR`：只保留林克 `radarRadius` 范围内的标记；
  - `SPOILER_FREE`：只保留本地已完成或收藏的标记。
  同时应用分类勾选、隐藏已完成和探索迷雾过滤。
- 附近目标：`MapViewModel` 计算当前图层可见标记与林克的距离，按距离排序并取
  `radarRadius` 内前 20 个，供“📡 附近”面板显示。
- 英雄之路：`ConnectionManager.gameState` 的每次位置更新按 1 秒 / 5 单位阈值写入
  Room `trail_points` 表（最多保留 2000 点），`MapCanvas` 按当前图层绘制折线。
- 探索迷雾：以 500 世界单位为单元格，从轨迹点和当前林克位置生成已访问单元格；
  `MapViewModel` 过滤未访问单元格的 POI，`MapCanvas` 用 EvenOdd 路径在未访问区域
  绘制遮罩。
- 底图来源：`MapScreen` 通过 `produceState` 在 IO 线程解码图片。优先使用 DataStore
  中保存的 SAF URI（“导入当前图层地图”），否则读取应用目录
  `files/maps/{surface|sky|depths}.{webp|png|jpg|jpeg}`。
- 高清瓦片：`MapTilePack` 自动检测 `files/maps/tiles/` 下的两种格式：
  - 七级金字塔：`tiles/<layer>/<0..6>/<col>_<row>.jpg`（564px，世界范围 12032）；
  - totk-progress 输出：`tiles/<layer>/<02|01|00>/<col>-<row>.webp`（12×10 格，
    1000 世界单位；LOD 00 拆成 4×4 的 250 单位块）。
  渲染时按 `fitScale * zoom` 选择第一个分辨率不低于屏幕像素比例（px/世界单位）
  的级别，仅加载视口内的瓦片到 `mutableStateMapOf` 缓存；放大不会拉伸低分辨率图。
  单张底图与瓦片同时存在时，瓦片绘制在上层，底图作为加载前的占位。
- 底图范围：`x -5000..5000`、`z -4000..4000`，北方朝上；与 1500×1200 底图一致。
  游戏 12×10 瓦片网格的外围留白不计入显示内容范围。
- POI 坐标：`zelda-maps` 原始数据以 `+Z` 为北，转换脚本已取反为 Recomp 的 `-Z`
  为北；POI 的稳定 ID 仍基于原始坐标生成，避免丢失已有进度。
- POI 重新导入：`PoiRepository` 用 `poi_meta` SharedPreferences 记录 `seed_version`；
  版本升级（当前 `seed_version = 4`）时在事务中清空 `pois` 基础表并重新导入，
  `poi_progress` 进度表保持不变。Room 数据库版本 4，迁移 2→3 增加 `nameZh`，
  3→4 增加 `descriptionZh`。
- 缩放 / 拖动：`detectTransformGestures`；触摸命中检测使用屏幕空间半径。
- 跟随：`followLink` 开启且林克位于当前图层时，画布中心跟随林克；
  手动拖动时关闭跟随，用户可重新开启。

## 4. POI 与本地数据

从 `assets/poi/pois.json` 导入 43 类、3768 条标记：

| 分组 | 数量 |
|---|---:|
| 收集品 | 2631 |
| 地点 | 686 |
| 服务与商店 | 107 |
| 怪物与 Boss | 344 |

分类覆盖：神庙、呀哈哈、破魔之根、宝箱、服装、独特武器、贤者遗志、旧地图、
依盖队设计图、龙之泪、石碑、大左纳乌矿、鸟望台、洞穴、深穴、井、村庄、驿站、
地牢、研究所、女神像、烹饪锅、樱花树、哈德逊告示牌、科汀气球、通天术点、
其他传送门、装置制造机、旅馆、杂货店、防具店、其他商店、魔人像、大妖精之泉、
西诺克斯、岩石巨人、三头龙、莱尼尔、方块魔像、巨霸伽马、莫尔德拉吉、瘴气之手、
地牢 Boss。

Room 表：

- `pois`：POI 基础信息；更新内置数据不会覆盖用户进度。
- `poi_progress`：`completed`、`favorite`、`note`、`updatedAt`。
- `trail_points`：英雄之路轨迹（x、z、y、layer、timestamp，最多保留 2000 点）。

DataStore 键：

- `host`、`port`
- `auto_reconnect`
- `layer_selection`（auto / surface / sky / depths）
- `follow_link`
- `visible_categories`
- `map_mode`、`radar_radius`、`hide_completed`、`show_trail`、`show_fog`
- `app_language`（zh / en）

## 5. 线程与协程

- 网络请求在 `Dispatchers.IO` 上阻塞执行，由 `ConnectionManager` 的协程串行调用。
- App 级协程使用 `SupervisorJob() + Dispatchers.IO`。
- UI 状态通过 `StateFlow` / `collectAsStateWithLifecycle` 暴露。
- Room 与 DataStore 均使用挂起 API / Flow。

## 6. 后续扩展点

- **地图瓦片**：在确认授权后把 `MapCanvas` 的网格底层替换为 MapLibre Native 或
  本地瓦片渲染；坐标转换 `MapProjection` 可复用。
- **用户导入**：增加 POI JSON / 地图资源导入导出。
- **轨迹与探索迷雾**：在 `GameState` 流上追加轨迹点并持久化。
- **前台服务**：锁屏后保持 Socket 连接，满足 Android 后台限制。
- **协议字段升级**：若 Recomp 增加 `layer` / `scene`，优先使用协议字段。
