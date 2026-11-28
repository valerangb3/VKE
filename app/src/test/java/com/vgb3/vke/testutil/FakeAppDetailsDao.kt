package com.vgb3.vke.testutil

import com.vgb3.vke.data.local.AppDetailsDao
import com.vgb3.vke.data.local.AppDetailsEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeAppDetailsDao : AppDetailsDao {
    private val entities = MutableStateFlow<Map<String, AppDetailsEntity>>(emptyMap())

    override fun getAppDetails(id: String) = entities.map { it[id] }.distinctUntilChanged()

    override suspend fun getAppDetailsOnce(id: String) = entities.value[id]

    override suspend fun upsert(appDetails: AppDetailsEntity) {
        entities.update { it + (appDetails.id to appDetails) }
    }

    override suspend fun updateWishlistStatus(id: String, isInWishlist: Boolean) {
        entities.update { current ->
            val entity = current[id] ?: return@update current
            current + (id to entity.copy(isInWishlist = isInWishlist))
        }
    }
}
