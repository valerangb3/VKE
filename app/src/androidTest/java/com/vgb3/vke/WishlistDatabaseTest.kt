package com.vgb3.vke

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vgb3.vke.data.dto.AppDetailsDto
import com.vgb3.vke.data.dto.AppDto
import com.vgb3.vke.data.local.AppDatabase
import com.vgb3.vke.data.network.CatalogApi
import com.vgb3.vke.data.repository.AppRepositoryImpl
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WishlistDatabaseTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: AppDatabase
    private lateinit var databaseName: String
    private val api = DetailsApi()

    @Before
    fun setUp() {
        databaseName = "wishlist-test-${UUID.randomUUID()}.db"
        database = openDatabase()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun roomFlowEmitsBothToggleDirectionsAndWishlistSurvivesRefreshAndReopening() = runBlocking {
        withTimeout(15_000) {
            val repository = AppRepositoryImpl(api, database.appDetailsDao())
            repository.getAppDetails("selected")
            val statuses = Channel<Boolean>(Channel.UNLIMITED)
            val observer = launch {
                repository.observeAppDetails("selected").collect { statuses.send(it.isInWishlist) }
            }
            try {
                assertFalse(statuses.receive())
                repository.toggleWishlist("selected")
                assertTrue(statuses.receive())
                repository.toggleWishlist("selected")
                assertFalse(statuses.receive())
                repository.toggleWishlist("selected")
                assertTrue(statuses.receive())
            } finally {
                observer.cancelAndJoin()
                statuses.close()
            }

            api.name = "Updated"
            assertTrue(repository.getAppDetails("selected").isInWishlist)
            database.close()
            database = openDatabase()
            api.offline = true
            val reopened = AppRepositoryImpl(api, database.appDetailsDao())
            val cached = reopened.getAppDetails("selected")
            assertTrue(cached.isInWishlist)
            assertEquals("Updated", cached.name)
            assertEquals(listOf("первый.png", "second.png", "первый.png"), cached.screenshotItems)
            assertEquals(cached, reopened.observeAppDetails("selected").first())
        }
    }

    @Test
    fun concurrentTogglesAreSerializedAndOnlyAffectSelectedApp() = runBlocking {
        withTimeout(15_000) {
            val repository = AppRepositoryImpl(api, database.appDetailsDao())
            repository.getAppDetails("selected")
            repository.getAppDetails("other")
            coroutineScope {
                repeat(25) { launch(Dispatchers.Default) { repository.toggleWishlist("selected") } }
                repeat(10) { launch(Dispatchers.Default) { repository.getAppDetails("selected") } }
            }
            assertTrue(repository.observeAppDetails("selected").first().isInWishlist)
            assertFalse(repository.observeAppDetails("other").first().isInWishlist)
        }
    }

    private fun openDatabase() = Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()

    private class DetailsApi : CatalogApi {
        var name = "QuickNote"
        var offline = false

        override suspend fun getCatalogAppDetails(id: String): AppDetailsDto {
            if (offline) throw IOException("Offline")
            return AppDetailsDto(
                id = id, name = name, developer = "QuickSoft", category = "Заметки",
                ageRating = 3, size = 8.2, iconUrl = "",
                screenshotUrlList = listOf("первый.png", "second.png", "первый.png"),
                description = "Заметки",
            )
        }

        override suspend fun getApps(): List<AppDto> = error("Not used")
        override suspend fun getAppDetails(id: String): AppDetailsDto = error("Not used")
    }
}
