package com.totkcompanion.ui.map

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.MapPoint
import com.totkcompanion.domain.MapProjection
import com.totkcompanion.domain.PoiCategory
import com.totkcompanion.domain.PoiWithProgress
import com.totkcompanion.domain.TrailPoint
import com.totkcompanion.ui.CompletedPoiColor
import com.totkcompanion.ui.layerBackground
import com.totkcompanion.ui.poiCategoryColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun MapCanvas(
    pois: List<PoiWithProgress>,
    link: GameState?,
    layer: MapLayer,
    backgroundImage: ImageBitmap?,
    tilePack: MapTilePack?,
    trail: List<TrailPoint>,
    showTrail: Boolean,
    showFog: Boolean,
    visitedCells: Set<Pair<Int, Int>>,
    followLink: Boolean,
    selectedPoiId: String?,
    menuOpen: Boolean,
    onCloseMenu: () -> Unit,
    onSelectPoi: (String?) -> Unit,
    onUserPan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableStateOf(1f) }
    var center by remember { mutableStateOf(MapPoint(0.0, 0.0)) }

    val fitScale = remember(canvasSize) {
        if (canvasSize.width == 0 || canvasSize.height == 0) {
            0.02f
        } else {
            minOf(
                canvasSize.width / (MapProjection.WORLD_WIDTH * 1.1),
                canvasSize.height / (MapProjection.WORLD_HEIGHT * 1.1),
            ).toFloat()
        }
    }

    val tileBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    val screenScale = fitScale * zoom
    val tileLevelIndex = tilePack?.selectLevel(screenScale) ?: -1

    LaunchedEffect(tilePack, layer, tileLevelIndex, center, zoom, canvasSize) {
        if (tilePack == null || tileLevelIndex < 0 ||
            canvasSize.width == 0 || canvasSize.height == 0
        ) {
            return@LaunchedEffect
        }
        val scale = fitScale * zoom
        val halfWidth = canvasSize.width / 2.0 / scale
        val halfHeight = canvasSize.height / 2.0 / scale
        val refs = tilePack.tileRefs(
            tileLevelIndex,
            center.x - halfWidth,
            center.y - halfHeight,
            center.x + halfWidth,
            center.y + halfHeight,
        )
        val keys = refs.map { it.key }.toSet()
        val obsolete = tileBitmaps.keys.filter { it !in keys }
        obsolete.forEach { tileBitmaps.remove(it) }
        val missing = refs.filter { it.key !in tileBitmaps }
        if (missing.isNotEmpty()) {
            val loaded = mutableListOf<Pair<TileRef, ImageBitmap>>()
            withContext(Dispatchers.IO) {
                for (ref in missing) {
                    val bitmap = tilePack.loadTile(ref)
                    if (bitmap != null) loaded += ref to bitmap
                }
            }
            loaded.forEach { (ref, bitmap) -> tileBitmaps[ref.key] = bitmap }
        }
    }

    LaunchedEffect(followLink, link?.x, link?.z, link?.layer, layer) {
        if (followLink && link != null && link.layer == layer &&
            link.x != null && link.z != null
        ) {
            center = MapPoint(link.x, link.z)
        }
    }

    val touchRadiusPx = with(LocalDensity.current) { 28.dp.toPx() }
    val currentOnUserPan by rememberUpdatedState(onUserPan)

    val tapHandler by rememberUpdatedState<(Offset) -> Unit> { tap ->
        if (menuOpen) {
            onCloseMenu()
        } else {
            val scale = fitScale * zoom
            if (scale > 0f && canvasSize.width > 0) {
                var nearest: PoiWithProgress? = null
                var nearestDistance = touchRadiusPx.toDouble()
                pois.forEach { item ->
                    val position = worldToScreen(item.poi.x, item.poi.z, center, scale, canvasSize)
                    val distance = hypot(
                        (position.x - tap.x).toDouble(),
                        (position.y - tap.y).toDouble(),
                    )
                    if (distance <= nearestDistance) {
                        nearest = item
                        nearestDistance = distance
                    }
                }
                onSelectPoi(nearest?.poi?.id)
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { canvasSize = it }
            .pointerInput(canvasSize) {
                detectTransformGestures { centroid, pan, zoomChange, _ ->
                    if (canvasSize.width == 0 || canvasSize.height == 0) {
                        return@detectTransformGestures
                    }
                    val oldZoom = zoom
                    val newZoom = (oldZoom * zoomChange).coerceIn(0.5f, 30f)
                    val oldScale = fitScale * oldZoom
                    val newScale = fitScale * newZoom
                    val previous = centroid - pan
                    val previousOffset = Offset(
                        previous.x - canvasSize.width / 2f,
                        previous.y - canvasSize.height / 2f,
                    )
                    val worldX = center.x + previousOffset.x / oldScale
                    val worldZ = center.y + previousOffset.y / oldScale
                    val nextOffset = Offset(
                        centroid.x - canvasSize.width / 2f,
                        centroid.y - canvasSize.height / 2f,
                    )
                    center = MapPoint(
                        worldX - nextOffset.x / newScale,
                        worldZ - nextOffset.y / newScale,
                    )
                    zoom = newZoom
                    if (abs(pan.x) + abs(pan.y) > 0.5f) {
                        currentOnUserPan()
                    }
                }
            }
            .pointerInput(canvasSize) {
                detectTapGestures { offset -> tapHandler(offset) }
            },
    ) {
        if (canvasSize.width == 0 || canvasSize.height == 0) return@Canvas

        val scale = fitScale * zoom
        val hasMapBackground = backgroundImage != null || tilePack != null
        drawRect(if (hasMapBackground) Color(0xFF0D1115) else layerBackground(layer))

        if (backgroundImage != null) {
            val imageTopLeft = worldToScreen(
                MapProjection.MAP_IMAGE_MIN_X,
                MapProjection.MAP_IMAGE_MIN_Z,
                center,
                scale,
                canvasSize,
            )
            val imageBottomRight = worldToScreen(
                MapProjection.MAP_IMAGE_MAX_X,
                MapProjection.MAP_IMAGE_MAX_Z,
                center,
                scale,
                canvasSize,
            )
            if (imageTopLeft.x < size.width && imageBottomRight.x > 0f &&
                imageTopLeft.y < size.height && imageBottomRight.y > 0f
            ) {
                drawImage(
                    image = backgroundImage,
                    dstOffset = IntOffset(
                        imageTopLeft.x.roundToInt(),
                        imageTopLeft.y.roundToInt(),
                    ),
                    dstSize = IntSize(
                        (imageBottomRight.x - imageTopLeft.x).roundToInt().coerceAtLeast(1),
                        (imageBottomRight.y - imageTopLeft.y).roundToInt().coerceAtLeast(1),
                    ),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }

        if (tilePack != null && tileLevelIndex >= 0) {
            val halfWidth = canvasSize.width / 2.0 / scale
            val halfHeight = canvasSize.height / 2.0 / scale
            val refs = tilePack.tileRefs(
                tileLevelIndex,
                center.x - halfWidth,
                center.y - halfHeight,
                center.x + halfWidth,
                center.y + halfHeight,
            )
            refs.forEach { ref ->
                val bitmap = tileBitmaps[ref.key] ?: return@forEach
                val topLeft = worldToScreen(
                    ref.worldLeft,
                    ref.worldTop,
                    center,
                    scale,
                    canvasSize,
                )
                val bottomRight = worldToScreen(
                    ref.worldRight,
                    ref.worldBottom,
                    center,
                    scale,
                    canvasSize,
                )
                if (topLeft.x < size.width && bottomRight.x > 0f &&
                    topLeft.y < size.height && bottomRight.y > 0f
                ) {
                    drawImage(
                        image = bitmap,
                        dstOffset = IntOffset(
                            topLeft.x.roundToInt(),
                            topLeft.y.roundToInt(),
                        ),
                        dstSize = IntSize(
                            (bottomRight.x - topLeft.x).roundToInt().coerceAtLeast(1),
                            (bottomRight.y - topLeft.y).roundToInt().coerceAtLeast(1),
                        ),
                        filterQuality = FilterQuality.Medium,
                    )
                }
            }
        }

        if (hasMapBackground) {
            // Keep POI markers readable over a bright map image.
            drawRect(Color.Black.copy(alpha = 0.08f))
        }

        val gridColor = Color.White.copy(alpha = if (hasMapBackground) 0.05f else 0.07f)
        val worldLeft = center.x - size.width / 2.0 / scale
        val worldRight = center.x + size.width / 2.0 / scale
        val worldTop = center.y - size.height / 2.0 / scale
        val worldBottom = center.y + size.height / 2.0 / scale
        val step = 1_000.0

        var gx = floor(worldLeft / step) * step
        while (gx <= worldRight) {
            val x = worldToScreenX(gx, center, scale, canvasSize)
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            gx += step
        }
        var gz = floor(worldTop / step) * step
        while (gz <= worldBottom) {
            val y = worldToScreenY(gz, center, scale, canvasSize)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            gz += step
        }

        if (!hasMapBackground) {
            val northWest = worldToScreen(MapProjection.MIN_X, MapProjection.MIN_Z, center, scale, canvasSize)
            val southEast = worldToScreen(MapProjection.MAX_X, MapProjection.MAX_Z, center, scale, canvasSize)
            drawRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = northWest,
                size = Size(southEast.x - northWest.x, southEast.y - northWest.y),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        if (showTrail) {
            val points = trail.filter { it.layer == layer }
            if (points.size > 1) {
                val trailPath = Path()
                points.forEachIndexed { index, point ->
                    val position = worldToScreen(point.x, point.z, center, scale, canvasSize)
                    if (index == 0) {
                        trailPath.moveTo(position.x, position.y)
                    } else {
                        trailPath.lineTo(position.x, position.y)
                    }
                }
                drawPath(
                    path = trailPath,
                    color = Color(0xFF00E5FF).copy(alpha = 0.75f),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }

        pois.forEach { item ->
            val position = worldToScreen(item.poi.x, item.poi.z, center, scale, canvasSize)
            if (position.x < -30f || position.x > size.width + 30f ||
                position.y < -30f || position.y > size.height + 30f
            ) {
                return@forEach
            }
            val color = if (item.completed) {
                CompletedPoiColor
            } else {
                poiCategoryColor(item.poi.category)
            }
            val baseRadius = when (item.poi.category) {
                PoiCategory.KOROK -> (1.6f + zoom * 0.35f).coerceIn(1.6f, 6.0f)
                else -> (2.8f + zoom * 0.5f).coerceIn(2.8f, 8.0f)
            }.dp.toPx()
            val radius = if (item.favorite) baseRadius * 1.25f else baseRadius
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = radius + 0.8.dp.toPx(),
                center = position,
            )
            drawCircle(color = color, radius = radius, center = position)
            if (item.favorite) {
                drawCircle(
                    color = Color(0xFFFFD54F),
                    radius = radius + 1.5.dp.toPx(),
                    center = position,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            if (item.poi.id == selectedPoiId) {
                drawCircle(
                    color = Color.White,
                    radius = radius + 4.dp.toPx(),
                    center = position,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        if (link != null && link.layer == layer && link.x != null && link.z != null) {
            val position = worldToScreen(link.x, link.z, center, scale, canvasSize)
            val heading = link.heading
                ?: MapProjection.headingFromYaw(link.yaw)
                ?: 0.0
            val arrowSize = 9.dp.toPx()
            drawCircle(
                color = Color(0x33FFFFFF),
                radius = arrowSize * 1.8f,
                center = position,
            )
            val arrow = Path().apply {
                moveTo(0f, -arrowSize * 1.6f)
                lineTo(arrowSize, arrowSize)
                lineTo(0f, arrowSize * 0.45f)
                lineTo(-arrowSize, arrowSize)
                close()
            }
            withTransform({
                translate(position.x, position.y)
                rotate(heading.toFloat(), pivot = Offset.Zero)
            }) {
                drawPath(arrow, color = Color(0xFFFFE066))
                drawPath(
                    arrow,
                    color = Color(0xFF161616),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        if (showFog && visitedCells.isNotEmpty()) {
            val cell = MapProjection.FOG_CELL_SIZE
            val fogPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                visitedCells.forEach { (cx, cz) ->
                    val worldLeft = cx * cell
                    val worldTop = cz * cell
                    val topLeft = worldToScreen(worldLeft, worldTop, center, scale, canvasSize)
                    val bottomRight = worldToScreen(
                        worldLeft + cell,
                        worldTop + cell,
                        center,
                        scale,
                        canvasSize,
                    )
                    if (bottomRight.x > 0f && topLeft.x < size.width &&
                        bottomRight.y > 0f && topLeft.y < size.height
                    ) {
                        addRect(Rect(topLeft.x, topLeft.y, bottomRight.x, bottomRight.y))
                    }
                }
            }
            drawPath(fogPath, color = Color.Black.copy(alpha = 0.72f))
        }

        val compassX = size.width - 26.dp.toPx()
        val compassY = 30.dp.toPx()
        drawLine(
            color = Color.White.copy(alpha = 0.85f),
            start = Offset(compassX, compassY + 8.dp.toPx()),
            end = Offset(compassX, compassY - 10.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
        )
        val north = Path().apply {
            moveTo(compassX, compassY - 15.dp.toPx())
            lineTo(compassX - 5.dp.toPx(), compassY - 5.dp.toPx())
            lineTo(compassX + 5.dp.toPx(), compassY - 5.dp.toPx())
            close()
        }
        drawPath(north, color = Color.White.copy(alpha = 0.9f))
        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                color = android.graphics.Color.WHITE
                alpha = 210
                textSize = 11.sp.toPx()
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.nativeCanvas.drawText("N", compassX, compassY - 19.dp.toPx(), paint)
        }
    }
}

private fun worldToScreen(
    x: Double,
    z: Double,
    center: MapPoint,
    scale: Float,
    size: IntSize,
): Offset = Offset(
    size.width / 2f + ((x - center.x) * scale).toFloat(),
    size.height / 2f + ((z - center.y) * scale).toFloat(),
)

private fun worldToScreenX(x: Double, center: MapPoint, scale: Float, size: IntSize): Float =
    size.width / 2f + ((x - center.x) * scale).toFloat()

private fun worldToScreenY(z: Double, center: MapPoint, scale: Float, size: IntSize): Float =
    size.height / 2f + ((z - center.y) * scale).toFloat()
