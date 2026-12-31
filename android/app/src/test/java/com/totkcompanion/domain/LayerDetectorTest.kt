package com.totkcompanion.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LayerDetectorTest {
    @Test
    fun skyStartsAt750() {
        assertEquals(MapLayer.SURFACE, LayerDetector.detect(749.99))
        assertEquals(MapLayer.SKY, LayerDetector.detect(750.0))
        assertEquals(MapLayer.SKY, LayerDetector.detect(119.10 + 1000.0))
    }

    @Test
    fun depthsStartsBelowMinus50() {
        assertEquals(MapLayer.SURFACE, LayerDetector.detect(-49.99))
        assertEquals(MapLayer.SURFACE, LayerDetector.detect(-50.0))
        assertEquals(MapLayer.DEPTHS, LayerDetector.detect(-50.01))
        assertEquals(MapLayer.DEPTHS, LayerDetector.detect(-2000.0))
    }

    @Test
    fun missingHeightIsUnknown() {
        assertEquals(MapLayer.UNKNOWN, LayerDetector.detect(null))
    }
}
