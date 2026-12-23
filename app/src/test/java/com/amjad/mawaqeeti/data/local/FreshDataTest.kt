package com.amjad.mawaqeeti.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreshDataTest {

    private val language = stringPreferencesKey("language")

    /** Its readers never hear of a change, as can happen when they start while it is saved. */
    private class DeafStore : DataStore<Preferences> {
        private var stored = emptyPreferences()
        override val data = flow {
            emit(stored)
            awaitCancellation()
        }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            transform(stored).also { stored = it }
    }

    @Test
    fun readersGetEveryChange(): Unit = runBlocking {
        val store = DeafStore()
        val seen = store.freshData.map { it[language] }.produceIn(this)
        withTimeout(5_000) {
            assertEquals(null, seen.receive())
            store.change { it[language] = "ar" }
            assertEquals("ar", seen.receive())
            store.change { it[language] = "ar" } // the same again, so nothing to tell
            repeat(10) { yield() }
            assertTrue(seen.tryReceive().isFailure)
            store.change { it[language] = "en" }
            assertEquals("en", seen.receive())
        }
        seen.cancel()
    }
}
