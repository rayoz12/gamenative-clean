package app.gamenative.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLoadPolicyTest {

    @Test
    fun loadingOnlyWhileNothingIsShown() {
        assertTrue(LibraryLoadPolicy.showLoading(shownItemCount = 0))
        assertFalse(LibraryLoadPolicy.showLoading(shownItemCount = 1))
        assertFalse(LibraryLoadPolicy.showLoading(shownItemCount = 240))
    }

    private fun slot(
        resolved: Boolean,
        freshRec: String? = null,
        cachedRec: String? = null,
    ) = LibraryLoadPolicy.heroSlot(resolved, freshRec, cachedRec)

    @Test
    fun cachedSlotStandsInUntilTheFetchResolves() {
        assertEquals("rec-yesterday", slot(resolved = false, cachedRec = "rec-yesterday"))
        assertNull(slot(resolved = false))
    }

    @Test
    fun freshPickReplacesTheCachedSlot() {
        assertEquals("rec-today", slot(resolved = true, freshRec = "rec-today", cachedRec = "rec-yesterday"))
        // A resolved fetch with nothing to show clears the slot rather than keeping a stale card.
        assertNull(slot(resolved = true, cachedRec = "rec"))
    }

    @Test
    fun teaserDayRule() {
        fun teaser(show: Boolean = true, consent: Boolean = false, dismissed: Long = 0L, day: Long = 100L) =
            LibraryLoadPolicy.isTeaserDay(show, consent, dismissed, day)
        assertTrue(teaser())
        assertFalse(teaser(show = false))
        assertFalse(teaser(consent = true))
        assertTrue(teaser(dismissed = 100L, day = 100L))
        assertFalse(teaser(dismissed = 99L, day = 100L))
        assertTrue(teaser(dismissed = 99L, day = 102L))
    }
}
