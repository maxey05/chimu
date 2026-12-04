package com.chimu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Group tab's phone-only choice: which group is listed first (v11). */
class GroupPrefsTest {
    private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : AlertStore {
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) {
            map[key] = value
        }
    }

    @Test
    fun nothingIsFirstUntilTheUserChoosesOne() {
        assertNull(GroupPrefs(MapStore()).first.value)
    }

    @Test
    fun theChoiceIsKept_andSurvivesANewObjectOnTheSameStore() {
        val store = MapStore()
        GroupPrefs(store).setFirst("g2")
        assertEquals("g2", GroupPrefs(store).first.value)
    }

    @Test
    fun toggleTurnsTheChoiceOnForThatGroup_andOffAgain() {
        val prefs = GroupPrefs(MapStore())
        prefs.toggleFirst("g1")
        assertEquals("g1", prefs.first.value)
        prefs.toggleFirst("g1")
        assertNull(prefs.first.value)
    }

    @Test
    fun choosingAnotherGroupReplacesTheFirstOne() {
        val prefs = GroupPrefs(MapStore())
        prefs.toggleFirst("g1")
        prefs.toggleFirst("g2")
        assertEquals("g2", prefs.first.value)
    }

    @Test
    fun clearingStoresNothing_soAReloadSeesNoChoice() {
        val store = MapStore()
        val prefs = GroupPrefs(store)
        prefs.setFirst("g1")
        prefs.setFirst(null)
        assertNull(GroupPrefs(store).first.value)
    }
}
