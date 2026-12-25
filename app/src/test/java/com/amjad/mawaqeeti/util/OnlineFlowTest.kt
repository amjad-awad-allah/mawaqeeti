package com.amjad.mawaqeeti.util

import com.amjad.mawaqeeti.util.Connection.INTERNET
import com.amjad.mawaqeeti.util.Connection.NONE
import com.amjad.mawaqeeti.util.Connection.UNCONFIRMED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class OnlineFlowTest {

    private fun values(count: Int, connection: Connection, vararg answers: Boolean): List<Boolean> = runBlocking {
        var asked = 0
        val online = onlineFlow(MutableStateFlow(connection), { answers[asked++.coerceAtMost(answers.lastIndex)] }, 1, 1)
        withTimeout(5_000) { online.take(count).toList() }
    }

    /** The usual outage at home: the router is on, but its internet is gone. */
    @Test
    fun aRouterWithoutInternetIsNoticedAndSoIsItsReturn() =
        assertEquals(listOf(true, false, true), values(3, UNCONFIRMED, false, false, true))

    /** Every screen that starts to listen needs a value at once, not only the first one. */
    @Test
    fun everyListenerGetsAFirstValueAtOnce() = runBlocking {
        val online = onlineFlow(MutableStateFlow(UNCONFIRMED), { error("too early") }, 60_000, 60_000)
        repeat(2) { assertEquals(true, withTimeout(2_000) { online.first() }) }
    }

    /** Coming back, the network is not confirmed at first. That must not hide the notice too early. */
    @Test
    fun aNewNetworkCountsOnlyOnceItHasInternet() = runBlocking {
        val connection = MutableStateFlow(NONE)
        val seen = mutableListOf<Boolean>()
        val job = launch {
            onlineFlow(connection, { error("Android is faster") }, 60_000, 60_000).collect {
                seen += it
                if (seen.size == 1) connection.value = UNCONFIRMED
            }
        }
        delay(200)
        assertEquals(listOf(false), seen)
        connection.value = INTERNET
        delay(200)
        job.cancel()
        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun whatAndroidIsSureOfIsNotCheckedAgain() = runBlocking {
        val online = onlineFlow(flowOf(INTERNET, NONE), { error("no need") }, 0, 0)
        assertEquals(listOf(true, false), online.toList())
    }
}
