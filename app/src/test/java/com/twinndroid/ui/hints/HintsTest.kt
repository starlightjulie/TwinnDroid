package com.twinndroid.ui.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintsTest {

    private fun hint(id: String) = Hint(id, title = 1, body = 2, more = 3)

    private val screen = listOf(hint("a"), hint("b"), hint("c"))

    @Test
    fun freshInstallIsEligible() {
        assertTrue(HintRules.eligible(firstInstall = 1000, lastUpdate = 1000, hasClones = false, restored = false))
    }

    @Test
    fun anUpdateIsNotEligible() {
        assertFalse(HintRules.eligible(firstInstall = 1000, lastUpdate = 2000, hasClones = false, restored = false))
    }

    @Test
    fun havingClonesIsNotEligible() {
        assertFalse(HintRules.eligible(firstInstall = 1000, lastUpdate = 1000, hasClones = true, restored = false))
    }

    @Test
    fun aRestoredBackupIsNotEligible() {
        assertFalse(HintRules.eligible(firstInstall = 1000, lastUpdate = 1000, hasClones = false, restored = true))
    }

    @Test
    fun nextIsTheFirstUnseenLaidOutHint() {
        val next = HintSequence.next(screen, seen = setOf("a"), laidOut = setOf("a", "b", "c"))
        assertEquals("b", next?.id)
    }

    @Test
    fun nextSkipsAnUnseenHintWithNoBounds() {
        val next = HintSequence.next(screen, seen = emptySet(), laidOut = setOf("b", "c"))
        assertEquals("b", next?.id)
    }

    @Test
    fun nextIsNullWhenAllAreSeen() {
        assertNull(HintSequence.next(screen, seen = setOf("a", "b", "c"), laidOut = setOf("a", "b", "c")))
    }

    @Test
    fun nextIsNullWhenNoneAreLaidOut() {
        assertNull(HintSequence.next(screen, seen = emptySet(), laidOut = emptySet()))
    }
}
