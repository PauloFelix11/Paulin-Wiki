package com.paulinwiki.data.db

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** O mapa `extras` do artigo vira JSON numa coluna de texto. */
class Converters {
    private val json = Json { ignoreUnknownKeys = true }
    private val mapSerializer = MapSerializer(String.serializer(), String.serializer())

    @TypeConverter
    fun extrasToJson(map: Map<String, String>): String = json.encodeToString(mapSerializer, map)

    @TypeConverter
    fun jsonToExtras(text: String?): Map<String, String> =
        if (text.isNullOrBlank()) emptyMap() else runCatching { json.decodeFromString(mapSerializer, text) }.getOrDefault(emptyMap())
}
