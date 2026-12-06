package com.vgb3.vke.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_details")
data class AppDetailsEntity(
    @PrimaryKey val id: String,
    val name: String,
    val developer: String,
    val category: String,
    val age: Int,
    val appSize: Double,
    val screenshotItems: List<String>,
    val description: String,
    val iconApp: String,
    val isInWishlist: Boolean = false,
)
