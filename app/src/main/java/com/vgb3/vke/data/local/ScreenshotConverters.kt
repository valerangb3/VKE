package com.vgb3.vke.data.local

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ScreenshotConverters {
    @TypeConverter
    fun encode(items: List<String>): String = Json.encodeToString(items)

    @TypeConverter
    fun decode(value: String): List<String> = Json.decodeFromString(value)
}
