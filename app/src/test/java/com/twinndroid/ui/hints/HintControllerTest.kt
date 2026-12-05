package com.twinndroid.ui.hints

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HintControllerTest {

    private class FakeStore(override var enabled: Boolean = true) : HintStore {
        override var seen: Set<String> = emptySet()
        override fun markSeen(id: String) { seen = seen + id }
        override fun skipAll() { enabled = false }
    }

    private val screen = Rect(0f, 0f, 1000f, 2000f)
    private fun hint(id: String) = Hint(id, title = 1, body = 2, more = 3)

    private fun controller(store: HintStore = FakeStore()) = HintController(store).apply {
        setQueue("screen", listOf(hint("a"), hint("b")))
    }

    @Test
    fun aVisibleTargetIsTheCandidate() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(10f, 20f, 110f, 70f))
        assertEquals("a", c.candidate(screen)?.id)
        assertEquals(Rect(10f, 20f, 110f, 70f), c.boundsOf("a", screen))
    }

    @Test
    fun aZeroSizeTargetIsNotLaidOut() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(10f, 20f, 10f, 20f))
        c.setTarget(Any(), "b", Rect(10f, 100f, 200f, 150f))
        assertNull(c.boundsOf("a", screen))
        assertEquals("b", c.candidate(screen)?.id)
    }

    @Test
    fun aTargetFullyOffScreenIsNotLaidOut() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(1200f, 20f, 1400f, 70f))
        assertNull(c.boundsOf("a", screen))
        assertNull(c.candidate(screen))
    }

    @Test
    fun aPartlyOffScreenTargetIsClippedToTheHost() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(900f, 20f, 1100f, 70f))
        assertEquals(Rect(900f, 20f, 1000f, 70f), c.boundsOf("a", screen))
    }

    @Test
    fun aSliverAtTheEdgeIsNotLaidOut() {
        val c = controller()
        // A 300 px tall element scrolled so only 10 px of it still shows (ancestor clipped bounds).
        c.setTarget(Any(), "a", Rect(10f, 1990f, 310f, 2000f), Rect(10f, 1990f, 310f, 2290f))
        assertNull(c.boundsOf("a", screen))
        assertNull(c.candidate(screen))
    }

    @Test
    fun aMostlyVisibleTargetIsLaidOut() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(10f, 1900f, 310f, 2000f), Rect(10f, 1900f, 310f, 2200f))
        assertEquals("a", c.candidate(screen)?.id)
    }

    @Test
    fun aSmallTargetNeedsMostOfItself() {
        val c = controller()
        // 40 px tall, only 10 px showing: needs min(24, 48) = 24.
        c.setTarget(Any(), "a", Rect(10f, 1990f, 110f, 2000f), Rect(10f, 1990f, 110f, 2030f))
        assertNull(c.boundsOf("a", screen))
    }

    @Test
    fun boundsAreInTheHostsOwnCoordinates() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(110f, 220f, 210f, 270f))
        assertEquals(Rect(10f, 20f, 110f, 70f), c.boundsOf("a", Rect(100f, 200f, 1100f, 2200f)))
    }

    @Test
    fun theTopmostOfTwoTargetsSharingAnIdWins() {
        val c = controller()
        val lower = Any()
        c.setTarget(lower, "a", Rect(10f, 500f, 60f, 550f))
        c.setTarget(Any(), "a", Rect(10f, 100f, 60f, 150f))
        assertEquals(Rect(10f, 100f, 60f, 150f), c.boundsOf("a", screen))
        c.removeTarget(lower)
        assertEquals(Rect(10f, 100f, 60f, 150f), c.boundsOf("a", screen))
    }

    @Test
    fun nothingShowsWhenHintsAreOff() {
        val c = controller(FakeStore(enabled = false))
        c.setTarget(Any(), "a", Rect(10f, 20f, 110f, 70f))
        assertNull(c.candidate(screen))
    }

    @Test
    fun skipAllTurnsHintsOffAtOnce() {
        val store = FakeStore()
        val c = controller(store)
        c.setTarget(Any(), "a", Rect(10f, 20f, 110f, 70f))
        c.skipAll()
        assertNull(c.candidate(screen))
        assertEquals(false, store.enabled)
    }

    @Test
    fun doneMovesOnAndIsStored() {
        val store = FakeStore()
        val c = controller(store)
        c.setTarget(Any(), "a", Rect(10f, 20f, 110f, 70f))
        c.setTarget(Any(), "b", Rect(10f, 100f, 110f, 150f))
        c.done("a")
        assertEquals("b", c.candidate(screen)?.id)
        assertEquals(setOf("a"), store.seen)
    }

    @Test
    fun aRemovedQueueShowsNothing() {
        val c = controller()
        c.setTarget(Any(), "a", Rect(10f, 20f, 110f, 70f))
        c.removeQueue("screen")
        assertNull(c.candidate(screen))
    }
}
