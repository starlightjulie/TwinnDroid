package com.twinndroid.lab.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EngineRetryTest {
    @Test fun firstAnswerIsKept() {
        var calls = 0
        assertEquals("ok", EngineRetry.once { calls++; "ok" })
        assertEquals(1, calls)
    }

    @Test fun triesAgainAfterNoAnswer() {
        var calls = 0
        assertEquals("ok", EngineRetry.once { calls++; if (calls == 1) null else "ok" })
        assertEquals(2, calls)
    }

    @Test fun triesAgainAfterAnException() {
        var calls = 0
        assertEquals("ok", EngineRetry.once { calls++; if (calls == 1) throw IllegalStateException("engine died") else "ok" })
        assertEquals(2, calls)
    }

    @Test fun givesUpAfterTheSecondTry() {
        var calls = 0
        assertNull(EngineRetry.once<String> { calls++; throw IllegalStateException("still dead") })
        assertEquals(2, calls)
    }

    @Test fun aRejectedAnswerCountsAsNoAnswer() {
        var calls = 0
        assertEquals(true, EngineRetry.once(accept = { it }) { calls++; calls == 2 })
        assertEquals(2, calls)
    }
}
