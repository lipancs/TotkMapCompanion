package com.totkcompanion.ui.map

import com.totkcompanion.domain.MapLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MapTilePackTest {
    @Test
    fun pyramidSelectsFirstLevelSharpEnoughForScreen() {
        val pack = PyramidTilePack(File("/tmp"), MapLayer.SURFACE, (0..6).toList())
        // 564px tiles over 12032/2^z world units: 0.046875 * 2^z px/unit.
        assertEquals(2, pack.selectLevel(0.098f))
        assertEquals(5, pack.selectLevel(0.78f))
        assertEquals(6, pack.selectLevel(2.94f))
    }

    @Test
    fun pyramidTileRefsUseNorthUpRowAndUnderscoreName() {
        val pack = PyramidTilePack(File("/tmp"), MapLayer.SURFACE, listOf(6))
        val refs = pack.tileRefs(
            levelIndex = 0,
            left = -100.0,
            top = -100.0,
            right = 100.0,
            bottom = 100.0,
        )
        assertTrue(refs.isNotEmpty())
        val first = refs.first()
        assertEquals("surface/6/31_31.jpg", first.path)
        assertEquals(-6016.0 + 31 * 188.0, first.worldLeft, 0.001)
        assertEquals(-6016.0 + 31 * 188.0, first.worldTop, 0.001)
    }

    @Test
    fun progressFormatSelectsLodAndSplitsHighDetailPieces() {
        val pack = ProgressTilePack(File("/tmp"), MapLayer.SURFACE, listOf("02", "01", "00"))
        assertEquals(0, pack.selectLevel(0.098f))
        assertEquals(1, pack.selectLevel(0.50f))
        assertEquals(2, pack.selectLevel(2.00f))

        val refs = pack.tileRefs(
            levelIndex = 2,
            left = -125.0,
            top = -125.0,
            right = 125.0,
            bottom = 125.0,
        )
        assertTrue(refs.any { it.path == "surface/00/5-4-3-3.webp" })
        assertTrue(refs.any { it.path == "surface/00/6-4-0-3.webp" })
        val first = refs.first()
        assertEquals(250.0, first.worldRight - first.worldLeft, 0.001)
    }
}
