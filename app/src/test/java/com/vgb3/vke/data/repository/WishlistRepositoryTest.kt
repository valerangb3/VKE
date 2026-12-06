package com.vgb3.vke.data.repository

import com.vgb3.vke.data.mapper.toEntity
import com.vgb3.vke.testutil.FakeAppDetailsDao
import com.vgb3.vke.testutil.FakeCatalogApi
import com.vgb3.vke.testutil.TestData.details
import com.vgb3.vke.testutil.TestData.detailsDto
import com.vgb3.vke.testutil.assertSuspendThrows
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WishlistRepositoryTest {
    private val dao = FakeAppDetailsDao()
    private val api = FakeCatalogApi().apply { details = { detailsDto } }
    private val repository = AppRepositoryImpl(api, dao)

    @Test
    fun observerWaitsForStoredDetailsAndEmitsBothToggleDirections() = runTest {
        val received = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.observeAppDetails(details.id).take(3).collect { received += it.isInWishlist }
        }
        assertTrue(received.isEmpty())

        repository.getAppDetails(details.id)
        repository.toggleWishlist(details.id)
        repository.toggleWishlist(details.id)
        job.join()

        assertEquals(listOf(false, true, false), received)
        assertFalse(requireNotNull(dao.getAppDetailsOnce(details.id)).isInWishlist)
    }

    @Test
    fun refreshUpdatesServerFieldsAndPreservesWishlistAndOtherApps() = runTest {
        repository.getAppDetails(details.id)
        dao.upsert(details.copy(id = "other").toEntity())
        repository.toggleWishlist(details.id)
        api.details = { detailsDto.copy(name = "Updated") }

        assertEquals(details.copy(name = "Updated", isInWishlist = true), repository.getAppDetails(details.id))
        assertFalse(repository.observeAppDetails("other").first().isInWishlist)
    }

    @Test
    fun newRepositorySeesStoredWishlistEvenWhenNetworkFails() = runTest {
        repository.getAppDetails(details.id)
        repository.toggleWishlist(details.id)
        api.details = { throw IOException("Offline") }
        val reopened = AppRepositoryImpl(api, dao)

        assertTrue(reopened.getAppDetails(details.id).isInWishlist)
        assertTrue(reopened.observeAppDetails(details.id).first().isInWishlist)
    }

    @Test
    fun togglingMissingAppDoesNotCreateAnIncompleteCard() = runTest {
        repository.toggleWishlist("missing")
        assertNull(dao.getAppDetailsOnce("missing"))
    }

    @Test
    fun cancellationPropagatesEvenWhenThereIsCachedContent() = runTest {
        repository.getAppDetails(details.id)
        api.details = { throw CancellationException() }
        assertSuspendThrows<CancellationException> { repository.getAppDetails(details.id) }
    }
}
