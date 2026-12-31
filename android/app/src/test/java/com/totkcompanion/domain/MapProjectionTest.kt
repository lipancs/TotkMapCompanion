package com.totkcompanion.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapProjectionTest {
    @Test
    fun headingMatchesProtocolSample() {
        // From docs/control.md: yaw -136.3 -> heading 316.3.
        assertEquals(316.3, MapProjection.headingFromYaw(-136.3) ?: -1.0, 0.001)
        assertEquals(0.0, MapProjection.headingFromYaw(180.0) ?: -1.0, 0.001)
        assertEquals(90.0, MapProjection.headingFromYaw(90.0) ?: -1.0, 0.001)
        assertEquals(180.0, MapProjection.headingFromYaw(0.0) ?: -1.0, 0.001)
    }

    @Test
    fun scaleAndBounds() {
        val point = MapProjection.worldToMap(843.4, 849.6)
        assertEquals(105.425, point.x, 0.001)
        assertEquals(106.2, point.y, 0.001)
        assertEquals(10000.0, MapProjection.WORLD_WIDTH, 0.001)
        assertEquals(8000.0, MapProjection.WORLD_HEIGHT, 0.001)
        assertTrue(MapProjection.isInsideWorld(843.4, 849.6))
        assertFalse(MapProjection.isInsideWorld(7000.0, 0.0))
        assertFalse(MapProjection.isInsideWorld(0.0, -6000.0))
        assertTrue(MapProjection.isInsideWorld(5000.0, 4000.0))
        assertFalse(MapProjection.isInsideWorld(5000.1, 4000.0))
    }

    @Test
    fun distanceUsesXZPlane() {
        assertEquals(0.0, MapProjection.distanceMeters(1.0, 2.0, 1.0, 2.0), 0.001)
        assertEquals(5.0, MapProjection.distanceMeters(0.0, 0.0, 3.0, 4.0), 0.001)
    }
}
