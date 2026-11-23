package com.vgb3.vke.data.mapper

import com.vgb3.vke.data.local.ScreenshotConverters
import com.vgb3.vke.testutil.TestData.details
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AppDetailsEntityMapperTest {
    @Test
    fun entityRoundTripPreservesEveryFieldAndBothWishlistValues() {
        for (isInWishlist in listOf(false, true)) {
            val expected = details.copy(isInWishlist = isInWishlist)
            assertEquals(expected, expected.toEntity().toDomain())
            assertEquals(isInWishlist, expected.toEntity().isInWishlist)
        }
    }

    @Test
    fun newDetailsAreNotInWishlist() {
        assertFalse(details.isInWishlist)
        assertFalse(details.toEntity().isInWishlist)
    }

    @Test
    fun screenshotStoragePreservesEmptyListsUnicodeOrderAndDuplicates() {
        val converter = ScreenshotConverters()
        for (items in listOf(emptyList(), listOf("скриншот 📝", "\"\n", "скриншот 📝"))) {
            assertEquals(items, converter.decode(converter.encode(items)))
        }
    }
}
