package com.vgb3.vke.data.mapper

import com.vgb3.vke.data.local.AppDetailsEntity
import com.vgb3.vke.domain.model.AppDetails

fun AppDetailsEntity.toDomain(): AppDetails = AppDetails(
    id = id,
    name = name,
    developer = developer,
    category = category,
    age = age,
    appSize = appSize,
    screenshotItems = screenshotItems,
    description = description,
    iconApp = iconApp,
    isInWishlist = isInWishlist,
)

fun AppDetails.toEntity(): AppDetailsEntity = AppDetailsEntity(
    id = id,
    name = name,
    developer = developer,
    category = category,
    age = age,
    appSize = appSize,
    screenshotItems = screenshotItems,
    description = description,
    iconApp = iconApp,
    isInWishlist = isInWishlist,
)
