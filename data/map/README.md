# 地图底图

App 默认不打包任天堂地图图片。地图背景由用户自行提供，支持两种方式：

1. 在 App 的“地图”页点击 **导入当前图层地图**，用系统文件选择器选择图片。
2. 把图片放到应用专属目录：

   ```text
   /sdcard/Android/data/com.totkcompanion/files/maps/
   ├── surface.webp   # 地表
   ├── sky.webp       # 天空
   └── depths.webp    # 地底
   ```

   支持 `.webp`、`.png`、`.jpg`、`.jpeg`。也可以放在应用内部目录
   `files/maps/`。

## 底图约定

- 图片以北方朝上。
- 横向覆盖游戏坐标 `x -5000..5000`。
- 纵向覆盖游戏坐标 `z -4000..4000`。
- 推荐比例 1500×1200（或同比例更高分辨率）。
- 当前 App 会按内容区域 `x -5000..5000 / z -4000..4000` 拉伸绘制；如果底图裁剪
  范围不同，需要先在图片编辑工具中补齐到该范围。

## 联调用底图

本次测试使用 `zelda-maps` 仓库的 `site/maps/totk_surface.webp`、`totk_sky.webp`、
`totk_depths.webp`，仅通过 ADB 推送到测试设备：

```bash
adb push totk_surface.webp /sdcard/Android/data/com.totkcompanion/files/maps/surface.webp
adb push totk_sky.webp     /sdcard/Android/data/com.totkcompanion/files/maps/sky.webp
adb push totk_depths.webp  /sdcard/Android/data/com.totkcompanion/files/maps/depths.webp
```

这些底图版权归 Nintendo，`zelda-maps` 说明其来自官方美术 / 攻略扫描 / 社区地图
项目。不要把底图直接打包进 APK 或公开再分发；详见 [docs/licensing.md](../../docs/licensing.md)。

## 高清瓦片（放大不失真）

App 支持两种本地瓦片目录，放在：

```text
/sdcard/Android/data/com.totkcompanion/files/maps/tiles/
```

存在瓦片时优先于单张底图。瓦片不会打包进 APK。

### 1. 七级金字塔（本次联调使用）

来自 `zeldadungeon/maps` 仓库的 `public/totk/tiles/`：

```text
tiles/
├── surface/
│   ├── 0/<col>_<row>.jpg
│   ├── ...
│   └── 6/<col>_<row>.jpg
├── sky/      （同样 0..6）
└── depths/   （同样 0..6）
```

- 7 级（0..6），564px 方块，世界范围 12032（原点 -6016）。
- 行 0 在北（Recomp 的 `-Z`）。
- 每层 5461 张，约 129MB（地表）/ 59MB（天空）/ 119MB（地底）。
- App 根据当前缩放选择第一个像素比例不低于屏幕的级别，只加载视口内瓦片。

推送示例：

```bash
git clone --depth 1 https://github.com/zeldadungeon/maps.git tmp/zd-maps
tar -cf /tmp/totk-tiles.tar -C tmp/zd-maps/public/totk tiles
adb push /tmp/totk-tiles.tar /sdcard/Android/data/com.totkcompanion/files/maps/
adb shell "cd /sdcard/Android/data/com.totkcompanion/files/maps && tar -xf totk-tiles.tar"
adb shell rm /sdcard/Android/data/com.totkcompanion/files/maps/totk-tiles.tar
```

### 2. totk-progress 输出格式

在 PC 上运行 `totk-progress` 的 Setup 后，把其 `assets/tiles` 整个目录复制到手机：

```text
tiles/
├── meta.json
├── surface/{02,01,00}/...
├── sky/{02,01,00}/...
└── depths/{02,01,00}/...
```

App 自动识别 `02` / `01` / `00` 目录（12×10 世界格，1000 单位；LOD 00 的 4×4
分块），按缩放选择 LOD。`totk-progress` 的瓦片由用户自己的游戏文件生成，适合希望
完全本地生成资源的用户。
