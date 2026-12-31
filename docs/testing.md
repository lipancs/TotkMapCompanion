# 测试说明

## 1. 自动化测试

运行：

```bash
cd android
./gradlew :app:testDebugUnitTest
```

当前共 16 个单元测试：

| 测试类 | 覆盖内容 |
|---|---|
| `LayerDetectorTest` | 天空 / 地表 / 地底 y 阈值与空值 |
| `MapProjectionTest` | heading 与 yaw 换算（含协议样本 316.3°）、1/8 比例、边界、距离 |
| `TcpRecompClientTest` | 真实 TCP Socket：发送行命令、按序解析 `pos` / `state`、`No save loaded` |
| `ConnectionManagerTest` | 连接成功发布状态、存档未加载不算断线、失败后退避重连、关闭重连报错 |
| `PoiAssetTest` | 内置 POI JSON 至少 3000 条、分类齐全、三层齐全、ID 唯一、Z 轴方向、中文名称 / 描述 |
| `MapTilePackTest` | 瓦片级别选择、七级金字塔路径/坐标、totk-progress LOD 与 4×4 分块路径 |

## 2. 构建验证

```bash
cd android
./gradlew :app:assembleDebug
```

预期产物：`android/app/build/outputs/apk/debug/app-debug.apk`。

## 2.1 命令行协议探针

在运行游戏的 Windows PC 上，先用 Python 探针确认 Socket 可用：

```bash
python3 protocol/control-probe.py --host 127.0.0.1 --port 7777 pos
python3 protocol/control-probe.py --host 127.0.0.1 --port 7777 state
python3 protocol/control-probe.py --host 127.0.0.1 --port 7777 --watch
```

`--watch` 每 0.5 秒请求一次 `pos`，每 5 秒请求一次 `state`，用于观察真实刷新频率。

## 3. 真机 / 游戏联调记录（2026-12-30）

环境：

- 手机：Xiaomi `24122RKC7C`，Android 17，通过无线调试部署。
- 游戏：TOTK PC Recomp `0.6.0-rc4+5fc12477`（游戏版本 1.4.3）。
- 端点：`192.168.99.28:17777`。

已通过：

1. **连接**：App 冷启动后使用已保存的地址自动连接，状态显示“已连接”。
2. **位置**：多次截图期间坐标从 `(508.5, 290.2, -2964.5)` 变化到
   `(490.8, 282.8, -2937.9)`、`(483.08, 282.10, -2925.72)`，地图箭头同步移动。
3. **状态**：连接页显示 `游戏 1.4.3 · Recomp 0.6.0-rc4+5fc12477`、FPS 30、
   `in_world=true`。
4. **页面**：地图、连接、POI 三页均可打开，无崩溃日志。
5. **POI 数据**：POI 页显示 43 类 / 3768 条标记并计算与林克的实时距离。
6. **协议探针**：开发机运行 `control-probe.py --host 192.168.99.28 --port 17777`
   成功获取 `pos` / `state`，响应与手机显示一致。
7. **地图底图**：将三张 1500×1200 底图推送到应用目录后，地表 / 天空 / 地底
   均显示“地图背景：已加载”，POI 与地图地标对齐；林克箭头在地表图层与位置一致。
   通过临时改写 DataStore 的 `layer_selection` 验证了天空 / 地底底图，验证后已恢复
   `auto` 设置。
8. **POI 数据迁移**：新增 `poi_meta.seed_version = 2`，升级后自动重建 `pois` 表，
   抽查 `Lookout Landing Skyview Tower` 的 `z = -137`，确认 Z 轴已转换为
   Recomp 约定；`poi_progress` 表不受影响。
9. **高清瓦片**：将地表 / 天空 / 地底各 7 级、每层 5461 张 564px 瓦片推送到
   `files/maps/tiles/`，App 显示“地图背景：高清瓦片”；默认缩放与临时 20 倍缩放
   下画面清晰。验证后已恢复默认缩放与 `auto` 图层设置。
10. **树状菜单与内容扩展**：POI 数据扩展为 43 类 / 3768 条；左侧“☰ 地图元素”
    面板已验证图层单选、跟随开关、POI 分组树与数量统计；POI 页分组筛选显示 3768 项。
11. **Purah Pad 功能**：菜单已验证地图模式（完整 / 雷达 / 剧透保护）、隐藏已完成、
    英雄之路、探索迷雾等控件；“📡 附近”面板在 200 m 雷达范围内按距离显示目标；
    `trail_points` 表已写入林克轨迹记录。
12. **中英文双语**：通过 `?lang=zh` / `?lang=en` 深链和连接页语言按钮验证了中文 /
    English 界面切换；中文 POI 页显示中文名称与区域（如“阿内达米克神庙”），英文页显示
    “Anedamimik Shrine”；连接页与地图菜单同步切换。

截图：

- [地图页](screenshots/device-map.png)
- [左侧树状菜单](screenshots/device-map-menu.png)
- [附近目标](screenshots/device-nearby.png)
- [20 倍放大](screenshots/device-map-zoom20.png)
- [天空底图](screenshots/device-map-sky.png)
- [地底底图](screenshots/device-map-depths.png)
- [连接页](screenshots/device-connection.png)
- [POI 页](screenshots/device-poi.png)
- [English 菜单](screenshots/device-map-menu-en.png)
- [English POI](screenshots/device-poi-en.png)
- [English 连接页](screenshots/device-connection-en.png)

仍待真机验证：

- **图层**：在游戏内移动到空岛、地底检查自动识别；通过 UI 点击手动切换三层。
- **存档前状态**：停在标题画面时应保持连接并显示“游戏尚未加载存档”。
- **断线恢复**：关闭 Recomp 或切换 Wi-Fi，状态应变为“正在重连”，恢复后自动连回。
- **手动断开**：点击“断开”后不得自动重连。
- **地图交互**：拖动、双指缩放、位置跟随；拖动后应暂停跟随。
- **POI 交互**：点击弹出卡片；完成 / 收藏重启后保留；备注保存成功。
- **树状菜单交互**：点击“☰ 地图元素”展开/收起，点击分组展开/收起，勾选分类后
  地图标记同步显示/隐藏。
- **地图模式交互**：切换完整 / 雷达 / 剧透保护、拖动雷达半径、开关隐藏已完成、
  英雄之路、探索迷雾，确认地图标记与遮罩同步变化。
- **分类筛选**：关闭某分类后地图与列表同步隐藏。
- **地图导入按钮**：通过系统文件选择器导入当前图层图片（已通过应用目录分支验证
  底图加载，SAF 选择器分支待人工点击验证）。

说明：Android 17 上通过 ADB 注入触摸事件被系统拒绝，上述交互项需要人工在手机上
操作验证。本次通过 `totkcompanion://connection`、`totkcompanion://poi`、
`totkcompanion://map` 深度链接完成页面巡检。

深链参数：`totkcompanion://map?menu=1` 可直接展开左侧菜单，
`totkcompanion://map?nearby=1` 可直接打开附近目标面板。

**左侧菜单优化验证（2026-12-30 晚）**：已通过新无线调试端口重新连接手机并安装
最终 APK；使用 `totkcompanion://map?menu=1` 验证了紧凑标签、分类搜索、分组全选
和自定义小复选框，页面无崩溃。

**点击地图收起菜单**：已实现“菜单展开时点击地图区域优先收起菜单、不选择 POI”。
由于 Android 17 上 ADB 注入点击仍被系统拒绝，该交互需人工在手机上点一下地图确认。

**中英文双语（2026-12-31）**：POI 数据已增加 `name_zh` / `description_zh`，App 增加
中文 / English 语言切换（左侧菜单与连接页）。已通过新端口 38145 安装验证：中文 POI 页
显示中文名称与区域，English 模式显示英文菜单、连接页和 POI 名称；验证后已恢复中文。

## 4. 已知风险

- 地图坐标与图层阈值来自参考项目，尚未在游戏内地标处逐一校准。
- 单张底图回退分辨率为 1500×1200，高倍缩放时会模糊；需要高清时请放入瓦片金字塔。
  地图底图 / 瓦片不随 APK 分发，需要用户自行准备。
- Recomp 默认且固定监听 `127.0.0.1`，不支持修改；手机直连需先使用端口转发工具
  转发到 `0.0.0.0`。Steam Deck 可使用
  [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)，其他环境
  请自备转发工具。本次实际环境通过转发访问 `192.168.99.28:17777`。
- 自动重连和破坏性断线场景尚未实测。
