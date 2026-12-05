package com.twinndroid.engine

import com.twinndroid.data.IssueFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartAdviceTest {
    @Test fun spaceLimit() {
        assertFalse(StartAdvice.spaceAllowed(null))
        assertFalse(StartAdvice.spaceAllowed(0))
        assertTrue(StartAdvice.spaceAllowed(3))
        assertTrue(StartAdvice.spaceAllowed(-1))
    }

    @Test fun startedFineOffersNothing() =
        assertFalse(StartAdvice.suggestions(CrashCause.STARTED_FINE, true).any)

    @Test fun crashOffersEverythingAllowed() {
        val s = StartAdvice.suggestions(CrashCause.ANTI_TAMPER, canTrySpace = false)
        assertFalse(s.space)
        assertTrue(s.sandbox && s.lab && s.report)
        assertTrue(StartAdvice.suggestions(null, true).space)
    }

    @Test fun reportPrefillUsesExactOptions() {
        val p = StartAdvice.reportPrefill("Clash", "com.supercell.clashroyale", "1.2", CrashCause.ANTI_TAMPER, " libsupercell ", "SHIELD: X")
        assertEquals("As a clone", p[IssueFields.TRIED])
        assertTrue(p[IssueFields.PROBLEM] in IssueFields.PROBLEM_OPTIONS)
        assertEquals("com.supercell.clashroyale", p[IssueFields.PACKAGE])
        assertTrue(p[IssueFields.WHAT_HAPPENED]!!.endsWith("libsupercell"))
    }

    @Test fun reportPrefillWithoutCauseHasNoText() {
        val p = StartAdvice.reportPrefill("A", "a.b", null, null, null, null)
        assertFalse(IssueFields.WHAT_HAPPENED in p || IssueFields.APP_VERSION in p || IssueFields.TAMPER in p)
    }
}
