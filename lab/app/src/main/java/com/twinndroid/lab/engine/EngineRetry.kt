package com.twinndroid.lab.engine

/**
 * The engine runs in its own process, and Android can kill that process between two calls. The engine
 * then answers null (or throws) once and reconnects on the next call, so one more try is usually enough.
 */
object EngineRetry {
    /**
     * Runs [block] and, if it threw, answered null or the answer failed [accept], runs it once more.
     * Null when both tries failed.
     */
    inline fun <T : Any> once(accept: (T) -> Boolean = { true }, block: () -> T?): T? {
        repeat(2) {
            val answer = try { block() } catch (e: Exception) { null }
            if (answer != null && accept(answer)) return answer
        }
        return null
    }
}
