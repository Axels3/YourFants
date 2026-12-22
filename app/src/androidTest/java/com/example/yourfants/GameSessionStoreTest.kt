package com.example.yourfants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameSessionStoreTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun clearBefore() {
        GameSessionStore.clear(context)
    }

    @After
    fun clearAfter() {
        GameSessionStore.clear(context)
    }

    @Test
    fun saveAndLoad_preservesGameTypeAndState() {
        val state = JSONObject()
            .put("currentPlayer", 2)
            .put("pendingCardPosition", 4)
            .put("players", org.json.JSONArray().put("Анна").put("Иван"))

        GameSessionStore.save(context, GameSessionStore.TYPE_TRUTH_OR_DARE, state)

        val loaded = GameSessionStore.load(context)

        assertNotNull(loaded)
        assertEquals(GameSessionStore.TYPE_TRUTH_OR_DARE, loaded!!.gameType)
        assertEquals(2, loaded.state.getInt("currentPlayer"))
        assertEquals(4, loaded.state.getInt("pendingCardPosition"))
        assertEquals(2, loaded.state.getJSONArray("players").length())
    }

    @Test
    fun loadWithExpectedType_rejectsDifferentGameType() {
        GameSessionStore.save(
            context,
            GameSessionStore.TYPE_TRUTH_OR_DARE,
            JSONObject().put("value", 1)
        )

        assertNull(GameSessionStore.load(context, GameSessionStore.TYPE_COUPLES))
        assertNotNull(GameSessionStore.load(context, GameSessionStore.TYPE_TRUTH_OR_DARE))
    }

    @Test
    fun clear_removesSavedSession() {
        GameSessionStore.save(context, GameSessionStore.TYPE_TRUTH_OR_DARE, JSONObject())
        assertTrue(GameSessionStore.hasSavedGame(context))

        GameSessionStore.clear(context)

        assertFalse(GameSessionStore.hasSavedGame(context))
        assertNull(GameSessionStore.load(context))
    }

    @Test
    fun legacyState_isLoadedAsTruthOrDare() {
        val legacy = JSONObject().put("currentPlayer", 1)
        context.getSharedPreferences("YourFantsGameSession", 0)
            .edit()
            .putString("active_game_state", legacy.toString())
            .commit()

        val loaded = GameSessionStore.load(context)

        assertNotNull(loaded)
        assertEquals(GameSessionStore.TYPE_TRUTH_OR_DARE, loaded!!.gameType)
        assertEquals(1, loaded.version)
        assertEquals(1, loaded.state.getInt("currentPlayer"))
    }

    @Test
    fun corruptedState_isClearedAndReturnsNull() {
        context.getSharedPreferences("YourFantsGameSession", 0)
            .edit()
            .putString("active_game_state", "{broken json")
            .commit()

        assertNull(GameSessionStore.load(context))
        assertFalse(GameSessionStore.hasSavedGame(context))
    }
}
