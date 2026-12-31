package com.totkcompanion.data.protocol

import kotlinx.serialization.json.Json

object RecompJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
}
