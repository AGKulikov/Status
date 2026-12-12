package com.shilapi.xcertplay.hud

import org.junit.Assert.*
import org.junit.Test

/** Independent compatibility probes. Assertions describe observed behavior, including failure cases. */
class Kx11PriorityTest {
    private val id = "02:00:00:00:00:05"

    private class State : CarMusicLinkJournal {
        private var entry: HeldPriority? = null
        override fun held() = entry
        override fun writeHeld(held: HeldPriority?): Boolean { entry = held; return true }
        override fun dropped(): String? = null
        override fun write(address: String?): Boolean = error("No active A2DP link in this scenario")
    }

    private class Sink(var current: Int) : CarMusicLink {
        var loseWrite = false
        val attempted = mutableListOf<Int>()
        override fun setPriority(address: String, priority: Int): Boolean {
            attempted.add(priority)
            if (priority != 0 && priority != 100) return false
            if (!loseWrite) current = priority
            return true
        }
        override fun priority(address: String) = current
        override fun connected() = emptyList<String>()
        override fun bonded(address: String) = true
        override fun connect(address: String): Boolean = error("Unexpected connect")
        override fun disconnect(address: String): Boolean = error("Unexpected disconnect")
    }

    @Test fun ordinaryRoundTrip() {
        val sink = Sink(100)
        val guard = CarMusicLinkGuard(State())
        guard.hold(sink, id)
        assertEquals(0, sink.current)
        guard.restore(sink)
        assertEquals(100, sink.current)
        assertEquals(listOf(0, 100), sink.attempted)
        assertFalse(guard.pending())
    }

    @Test fun aMissingInitialPriorityCannotBeRestoredByThisSetter() {
        val sink = Sink(-1)
        val guard = CarMusicLinkGuard(State())
        guard.hold(sink, id)
        guard.restore(sink)
        assertEquals(listOf(0, -1), sink.attempted)
        assertEquals(0, sink.current)
        assertTrue(guard.pending())
    }

    @Test fun acknowledgedRestoreCanLoseTheNoteWhileMusicIsStillBlocked() {
        val sink = Sink(100)
        val guard = CarMusicLinkGuard(State())
        guard.hold(sink, id)
        assertTrue(guard.pending())
        sink.loseWrite = true
        guard.restore(sink)
        assertEquals(listOf(0, 100), sink.attempted)
        assertEquals(0, sink.current)
        assertFalse(guard.pending())
    }
}
