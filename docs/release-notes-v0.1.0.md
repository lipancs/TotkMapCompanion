# TOTK Companion v0.1.0

首个公开版本：Android 原生动态地图伴侣，通过 Recomp Control Socket 实时显示林克位置、朝向与地图 POI。

## 主要功能

- **直连 Control Socket**：TCP + JSON Lines，轮询 `pos` / `state`，支持断线检测与指数退避自动重连。
- **实时位置**：显示 x / y / z、朝向，并在地图上绘制带朝向的林克箭头。
- **三层地图**：地表 / 天空 / 地底，自动识别（按 y 坐标）与手动切换。
- **高清多级瓦片**：支持 7 级瓦片金字塔与 `totk-progress` 输出格式，按缩放级别选择清晰度；也支持单张底图回退。
- **POI 内容**：43 类、3768 个标记，包含神庙、呀哈哈、破魔之根、宝箱、服装、洞穴、深穴、井、驿站、商店、Boss、怪物等。
- **中英文双语**：POI 名称 / 描述 / 区域和全部界面文案支持中文 / English 切换。
- **左侧树状菜单**：图层、跟随、地图模式、POI 分组树、分类搜索、分组全选、语言切换与地图背景设置；点击地图自动收起。
- **Purah Pad 风格功能**：完整 / 雷达 / 剧透保护模式、雷达半径、隐藏已完成、附近目标雷达、英雄之路轨迹、探索迷雾。
- **本地持久化**：Room 保存 POI 进度、收藏、备注与轨迹；DataStore 保存连接和地图设置。

## 安装与使用

1. 安装 APK：`totk-companion-0.1.0-debug.apk`。
2. 在 PC / Steam Deck 上启动 TOTK PC Recomp，并启用 Control Socket（F1 菜单或 `totk.ini` 的 `[companion apps] control = 7777`）。
3. **端口转发**：Recomp 默认且固定监听 `127.0.0.1`，不支持修改监听地址。手机无法直接访问回环地址，需要使用端口转发工具转发到 `0.0.0.0`。Steam Deck 可使用 [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)，其他环境请自备转发工具。
4. 在 App 的“连接”页填写运行 Recomp 设备的局域网 IP 与转发端口，点击连接。
5. 地图瓦片不随 APK 分发：可导入单张底图，或将高清瓦片放入应用专属目录 `files/maps/tiles/`。

## 说明与限制

- APK 为 debug 签名构建，适合测试与个人使用。
- 地图瓦片、图标等任天堂资源不随 APK 分发。
- 中文 POI 名称 / 描述由机器翻译并做术语归一化，可能与官方本地化存在差异。
- 依赖 PC 游戏内存 / 存档读取的功能（实时背包、任务日志、图鉴/相册、双向游戏图钉、商店库存、实时 NPC/动植物等）当前未实现。

## SHA-256

```text
273093c078955086c65dee790fe98fc6ba041786ee61152c06fdfa783be2474b  totk-companion-0.1.0-debug.apk
```
