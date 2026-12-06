package com.vgb3.vke.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDetailsDao {
    @Query("SELECT * FROM app_details WHERE id = :id")
    fun getAppDetails(id: String): Flow<AppDetailsEntity?>

    @Query("SELECT * FROM app_details WHERE id = :id")
    suspend fun getAppDetailsOnce(id: String): AppDetailsEntity?

    @Upsert
    suspend fun upsert(appDetails: AppDetailsEntity)

    @Query("UPDATE app_details SET isInWishlist = :isInWishlist WHERE id = :id")
    suspend fun updateWishlistStatus(id: String, isInWishlist: Boolean)

    // Ответ сервера не должен перезаписывать локальный выбор пользователя.
    @Transaction
    suspend fun saveAppDetails(appDetails: AppDetailsEntity) {
        val current = getAppDetailsOnce(appDetails.id)
        upsert(appDetails.copy(isInWishlist = current?.isInWishlist ?: appDetails.isInWishlist))
    }

    // Чтение и запись в одной транзакции сохраняют каждый быстрый повторный клик.
    @Transaction
    suspend fun toggleWishlist(id: String) {
        val current = getAppDetailsOnce(id) ?: return
        updateWishlistStatus(id, !current.isInWishlist)
    }
}
