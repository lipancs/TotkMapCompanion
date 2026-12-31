# Recomp Control Socket 协议核验笔记

核验对象：

- 仓库：`valentderah/totk-pc-recomp`
- 版本：`v0.6.0-rc4`
- Tag commit：`5fc12477597b9a9d5c62eb5e6e78467db7b6aed9`
- 依据文件：该 tag 下的 `docs/control.md`、`runtime/control.c`

## 1. 启用方式

以下三种方式任一即可，环境变量优先级最高：

1. F1 菜单 → Game → “Connection for map apps” → On，默认端口 7777。
2. `totk.ini`：

   ```ini
   [companion apps]
   control = 7777
   ```

3. 环境变量：

   ```powershell
   $env:TOTK_CONTROL = '7777'; .\totk.exe
   ```

日志出现 `control: listening on 127.0.0.1:7777` 表示已启动。

> **端口转发说明**：Recomp 默认且固定监听 `127.0.0.1`，不支持修改。手机与 PC 在
> 同一 Wi-Fi 下也无法直接访问回环地址，因此需要使用端口转发工具将 Control Socket
> 转发到 `0.0.0.0`。Steam Deck 可使用
> [PortForwarderDecky](https://github.com/lipancs/PortForwarderDecky)；其他环境
> 请自备转发工具。

## 2. 传输格式

| 项目 | 规则 |
|---|---|
| 传输层 | TCP |
| 消息边界 | 一行一条 JSON，以 `\n` 结尾；行首可有一个 `\r` |
| 请求 | 纯文本命令，例如 `pos\n` |
| 响应 | 单行 JSON：`{"ok":true,"data":{...}}` 或 `{"ok":false,"error":"..."}` |
| 顺序 | 同一连接按请求顺序逐条响应 |
| 最大连接数 | 4 个并发连接 |
| 等待请求 | 每连接最多 8 条排队请求 |
| 最长请求行 | 512 字节，超出后服务端关闭连接 |
| 首行 HTTP 防护 | 首行像 HTTP 请求的连接会被直接关闭 |
| 时序 | 命令在游戏帧之间执行；首个响应可能等待首帧 |

协议是**客户端请求 / 服务端响应**，不是主动推送。客户端需要主动发送命令并轮询。

## 3. 命令

| 命令 | 用途 | 响应 `data` |
|---|---|---|
| `help` | 列出命令 | `commands` 数组，每项含 `name`、`args`、`help` |
| `pos` | 林克位置与朝向 | `x`、`y`、`z`、`yaw`、`heading`、`place`；存档未加载时返回错误 |
| `state` | 游戏与 Recomp 状态 | `game`、`recomp`、`frame`、`fps`、`uptime_s`、`world_s`、`in_world` |

### 3.1 `pos` 坐标与朝向

- `x`、`y`、`z`：世界坐标，和存档中的 `PlayerStatus.SavePos` 一致；`y` 向上。
- `yaw`：朝向角度，`0` 指向 `+z`，`90` 指向 `+x`。
- `heading`：地图航向角，从北（`-z`）顺时针旋转。`heading = 180 - yaw`（归一到 0..360）。
- `place`：一行汇总文本：`totk:1 x=... y=... z=... yaw=...`。
- 标题画面或加载存档期间返回 `{"ok":false,"error":"No save loaded"}`。
- **没有 `layer` 字段**。

### 3.2 真实响应样本（来自 v0.6.0-rc4 `docs/control.md`）

请求：`pos\n`

```json
{"ok":true,"data":{"x":843.40,"y":119.10,"z":849.60,"yaw":-136.3,"heading":316.3,"place":"totk:1 x=843.40 y=119.10 z=849.60 yaw=-136.3"}}
```

对应的 `state` 字段示例见 [samples/state-success.json](samples/state-success.json)。

## 4. 图层识别

由于协议不提供图层，Android 端和参考项目
[totk-progress](https://github.com/phatnguyen-v1/totk-progress) 一样，根据世界 Y
坐标推断：

| 条件 | 图层 |
|---|---|
| `y >= 750` | 天空（Sky） |
| `y < -50` | 地底（Depths） |
| 其余 | 地表（Surface） |

保留手动图层切换，自动识别不可靠时可覆盖。

## 5. 地图坐标转换

参考 `totk-progress` 的地图瓦片约定：每层是 12 × 10 个 1000 × 1000 世界单位的
瓦片，覆盖 `x -6000..6000`、`z -5000..5000`（含外围留白）。实际地图内容区域为
`x -5000..5000`、`z -4000..4000`，与 1500×1200 底图一致。参考瓦片平面使用 1/8 比例：

```text
mapX = x / 8
mapY = z / 8
```

- `+X` 向东，`+Z` 向南，北为 `-Z`，与 `heading` 的定义一致。
- 三个图层共用同一套水平坐标，仅 Y 高度不同。
- 画布上以北方朝上绘制，林克箭头按 `heading` 顺时针旋转。
- `zelda-maps` 的标记数据使用 `+Z` 为北；导入本 App 时已对 `z` 取反，转换脚本
  保留基于原始坐标生成的稳定 ID。

## 6. 客户端轮询策略

当前实现：

1. 连接成功后立即发送一次 `state`，之后每 5 秒发送一次。
2. 每次 `state` 之后（以及其余循环）发送 `pos`，间隔 500 ms。
3. 读取到 `No save loaded` 时保持连接，显示“游戏尚未加载存档”，不视为断线。
4. 读超时 15 秒（游戏启动首帧可能较慢）；连接超时 4 秒。
5. 出错后关闭 Socket，按 1s / 2s / 4s / 8s / 16s / 30s 退避重连。

## 7. 实机联调结果（2026-12-30）

- 设备：Xiaomi `24122RKC7C`，Android 17。
- 实际端点：`192.168.99.28:17777`（PC 与手机在同一网络可达；手机 App 与开发机上的
  `control-probe.py` 均连接成功）。
- 运行时版本：`state` 返回 `recomp = 0.6.0-rc4+5fc12477`，与 `v0.6.0-rc4` tag
  commit 一致。
- 真实 `pos` 样本：

  ```json
  {"ok":true,"data":{"x":483.08,"y":282.10,"z":-2925.72,"yaw":-109.2,"heading":289.2,"place":"totk:1 x=483.08 y=282.10 z=-2925.72 yaw=-109.2"}}
  ```

- 真实 `state` 样本：

  ```json
  {"ok":true,"data":{"game":"1.4.3","recomp":"0.6.0-rc4+5fc12477","frame":78865,"fps":30.0,"uptime_s":4064.3,"world_s":1670.7,"in_world":true}}
  ```

- 手机 App 多次截图期间坐标从 `508.5` 变化到 `490.8`、再到 `483.08`，确认位置刷新
  正常；`state` 显示 `in_world=true`。
- 手机上的地图页、连接页、POI 页均正常渲染，未发现崩溃日志。
- 真实样本已保存于
  [samples/live-20261230-pos.json](samples/live-20261230-pos.json)、
  [samples/live-20261230-state.json](samples/live-20261230-state.json) 等文件。

### 仍待核验

- 地表 / 天空 / 地底跨图层移动时的自动识别与边界表现。
- 真机上的拖动、缩放、跟随手势。
- 游戏关闭、Wi-Fi 断开后的自动重连与手动断开行为。
- 若协议后续新增 `scene` / `layer` 字段，优先切换到字段判断。
