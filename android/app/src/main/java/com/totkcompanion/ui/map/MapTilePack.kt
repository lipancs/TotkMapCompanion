package com.totkcompanion.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.totkcompanion.domain.MapLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.floor

data class TileLevel(
    val id: String,
    val scale: Float,
    val tileWorld: Double,
)

data class TileRef(
    val key: String,
    val path: String,
    val worldLeft: Double,
    val worldTop: Double,
    val worldRight: Double,
    val worldBottom: Double,
)

/**
 * Reads local tile packs from files/maps/tiles.
 *
 * Supported layouts:
 * 1. totk-progress: tiles/<layer>/<02|01|00>/... (12x10 game tiles, 1000 world units;
 *    LOD 00 is split into 4x4 pieces of 250 world units).
 * 2. High-resolution quadtree: tiles/<layer>/<0..6>/<col>_<row>.jpg (564px, 12032 world units).
 *
 * Tiles are not shipped in the APK; the user copies them to the app files directory.
 */
sealed class MapTilePack(
    protected val root: File,
    val layer: MapLayer,
    val levels: List<TileLevel>,
) {
    abstract fun tileRefs(
        levelIndex: Int,
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
    ): List<TileRef>

    fun selectLevel(screenScale: Float): Int {
        if (levels.isEmpty()) return -1
        for (index in levels.indices) {
            if (levels[index].scale >= screenScale - 0.0001f) return index
        }
        return levels.lastIndex
    }

    suspend fun loadTile(ref: TileRef): ImageBitmap? = withContext(Dispatchers.IO) {
        val file = File(root, ref.path)
        if (!file.isFile) return@withContext null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
        }.getOrNull()
    }

    companion object {
        fun detect(context: Context, layer: MapLayer): MapTilePack? {
            val roots = listOfNotNull(
                context.getExternalFilesDir("maps")?.resolve("tiles"),
                File(context.filesDir, "maps/tiles"),
            )
            for (root in roots) {
                val layerDir = File(root, layer.key)
                if (!layerDir.isDirectory) continue

                val progressLods = listOf("02", "01", "00").filter {
                    File(layerDir, it).isDirectory
                }
                if (progressLods.isNotEmpty()) {
                    return ProgressTilePack(root, layer, progressLods)
                }

                val pyramidLevels = (0..6).filter {
                    File(layerDir, it.toString()).isDirectory
                }
                if (pyramidLevels.isNotEmpty()) {
                    return PyramidTilePack(root, layer, pyramidLevels)
                }
            }
            return null
        }
    }
}

/**
 * totk-progress tile output:
 * tiles/<layer>/<02|01|00>/<col>-<row>.webp
 * tiles/<layer>/00/<col>-<row>-<sx>-<sy>.webp
 * Grid: 12 x 10 tiles of 1000 world units, origin (-6000, -5000), row 0 = north (-Z).
 */
internal class ProgressTilePack(
    root: File,
    layer: MapLayer,
    lods: List<String>,
) : MapTilePack(root, layer, levelsFor(lods)) {
    override fun tileRefs(
        levelIndex: Int,
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
    ): List<TileRef> {
        val level = levels.getOrNull(levelIndex) ?: return emptyList()
        val split = level.id == "00"
        val tileWorld = level.tileWorld
        val maxCol = if (split) 48 else 12
        val maxRow = if (split) 40 else 10
        val minCol = floor((left - ORIGIN_X) / tileWorld).toInt().coerceIn(0, maxCol - 1)
        val maxColIndex = floor((right - ORIGIN_X) / tileWorld).toInt().coerceIn(0, maxCol - 1)
        val minRow = floor((top - ORIGIN_Z) / tileWorld).toInt().coerceIn(0, maxRow - 1)
        val maxRowIndex = floor((bottom - ORIGIN_Z) / tileWorld).toInt().coerceIn(0, maxRow - 1)
        if (minCol > maxColIndex || minRow > maxRowIndex) return emptyList()

        val result = ArrayList<TileRef>()
        for (row in minRow..maxRowIndex) {
            for (col in minCol..maxColIndex) {
                val path = if (split) {
                    val tileCol = col / 4
                    val tileRow = row / 4
                    val sx = col % 4
                    val sy = row % 4
                    "${layer.key}/00/$tileCol-$tileRow-$sx-$sy.webp"
                } else {
                    "${layer.key}/${level.id}/$col-$row.webp"
                }
                val worldLeft = ORIGIN_X + col * tileWorld
                val worldTop = ORIGIN_Z + row * tileWorld
                result += TileRef(
                    key = path,
                    path = path,
                    worldLeft = worldLeft,
                    worldTop = worldTop,
                    worldRight = worldLeft + tileWorld,
                    worldBottom = worldTop + tileWorld,
                )
            }
        }
        return result
    }

    private companion object {
        const val ORIGIN_X = -6000.0
        const val ORIGIN_Z = -5000.0

        fun levelsFor(lods: List<String>): List<TileLevel> = lods.map { lod ->
            when (lod) {
                "02" -> TileLevel(id = "02", scale = 0.30f, tileWorld = 1000.0)
                "01" -> TileLevel(id = "01", scale = 0.84f, tileWorld = 1000.0)
                else -> TileLevel(id = "00", scale = 3.0f, tileWorld = 250.0)
            }
        }.sortedBy { it.scale }
    }
}

/**
 * High-resolution quadtree (e.g. zeldadungeon/maps TotK tiles):
 * tiles/<layer>/<0..6>/<col>_<row>.jpg
 * 7 levels, 564px tiles, 12032 world units, origin (-6016, -6016), row 0 = north (-Z).
 */
internal class PyramidTilePack(
    root: File,
    layer: MapLayer,
    availableLevels: List<Int>,
) : MapTilePack(
    root = root,
    layer = layer,
    levels = availableLevels.map { z ->
        val tileWorld = WORLD_SIZE / (1 shl z)
        TileLevel(
            id = z.toString(),
            scale = (TILE_SIZE / tileWorld).toFloat(),
            tileWorld = tileWorld,
        )
    }.sortedBy { it.scale },
) {
    override fun tileRefs(
        levelIndex: Int,
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
    ): List<TileRef> {
        val level = levels.getOrNull(levelIndex) ?: return emptyList()
        val z = level.id.toIntOrNull() ?: return emptyList()
        val tilesPerSide = 1 shl z
        val tileWorld = level.tileWorld
        val minCol = floor((left - ORIGIN) / tileWorld).toInt().coerceIn(0, tilesPerSide - 1)
        val maxCol = floor((right - ORIGIN) / tileWorld).toInt().coerceIn(0, tilesPerSide - 1)
        val minRow = floor((top - ORIGIN) / tileWorld).toInt().coerceIn(0, tilesPerSide - 1)
        val maxRow = floor((bottom - ORIGIN) / tileWorld).toInt().coerceIn(0, tilesPerSide - 1)
        if (minCol > maxCol || minRow > maxRow) return emptyList()

        val result = ArrayList<TileRef>()
        for (row in minRow..maxRow) {
            for (col in minCol..maxCol) {
                val path = "${layer.key}/$z/${col}_$row.jpg"
                val worldLeft = ORIGIN + col * tileWorld
                val worldTop = ORIGIN + row * tileWorld
                result += TileRef(
                    key = path,
                    path = path,
                    worldLeft = worldLeft,
                    worldTop = worldTop,
                    worldRight = worldLeft + tileWorld,
                    worldBottom = worldTop + tileWorld,
                )
            }
        }
        return result
    }

    private companion object {
        const val WORLD_SIZE = 12032.0
        const val ORIGIN = -6016.0
        const val TILE_SIZE = 564.0
    }
}
