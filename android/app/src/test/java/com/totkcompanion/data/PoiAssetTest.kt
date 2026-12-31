package com.totkcompanion.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PoiAssetTest {
    @Test
    fun bundledPoiDataHasExpectedCategoriesAndUniqueIds() {
        val file = File("src/main/assets/poi/pois.json")
        assertTrue("Missing POI asset at ${file.absolutePath}", file.isFile)
        val root = Json.parseToJsonElement(file.readText(Charsets.UTF_8)).jsonObject
        val pois = root["pois"]?.jsonArray ?: error("pois missing")
        assertTrue("Expected at least 3000 POIs, got ${pois.size}", pois.size >= 3000)

        val ids = mutableSetOf<String>()
        val categories = mutableSetOf<String>()
        val layers = mutableSetOf<String>()
        val namesZh = mutableSetOf<String>()
        pois.forEach { element ->
            val poi = element.jsonObject
            ids += poi.string("id")
            categories += poi.string("category")
            layers += poi.string("layer")
            namesZh += poi.string("name_zh")
        }
        assertEquals(pois.size, ids.size)
        assertTrue(namesZh.none { it.isBlank() })
        assertTrue(
            categories.containsAll(
                setOf(
                    "shrine", "korok", "lightroot", "tower", "dispenser",
                    "chest", "cave", "well", "stable", "dragon_tear",
                    "hinox", "stone_talus", "gloom_spawn",
                ),
            ),
        )
        assertTrue(layers.containsAll(setOf("surface", "sky", "depths")))

        // zelda-maps stores +Z as north; the app converts to Recomp's -Z north convention.
        val lookoutTower = pois.firstOrNull { element ->
            element.jsonObject.string("name") == "Lookout Landing Skyview Tower"
        }?.jsonObject
        assertTrue("Lookout Landing tower missing", lookoutTower != null)
        assertEquals(-137.0, lookoutTower!!["z"]?.jsonPrimitive?.content?.toDouble() ?: 0.0, 0.001)
        val shrine = pois.firstOrNull { element ->
            element.jsonObject.string("name") == "Anedamimik Shrine"
        }?.jsonObject
        assertTrue("Anedamimik Shrine missing", shrine != null)
        assertTrue(
            shrine!!["name_zh"]?.jsonPrimitive?.content?.contains("神庙") == true,
        )
        assertTrue(
            shrine["description_zh"]?.jsonPrimitive?.content?.contains("回溯") == true,
        )
    }

    private fun JsonObject.string(name: String): String =
        this[name]?.jsonPrimitive?.content ?: error("Missing field $name")
}
