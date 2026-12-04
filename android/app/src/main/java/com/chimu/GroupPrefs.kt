package com.chimu

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Choices about the Group tab that live only on this phone (DESIGN.md -> Screens -> Group). For now that is one: which
 * group the Groups list shows first. It is never sent to the server and is not part of any group, so leaving or losing a
 * group just means it stops applying ([GroupRules.ordered] ignores an id that is no longer one of the user's groups).
 *
 * @param store the app's `chimu` preferences as an [AlertStore], the same small text store the alerts use.
 */
class GroupPrefs(private val store: AlertStore) {
    private val _first = MutableStateFlow(store.get(KEY)?.takeIf { it.isNotEmpty() })

    /** The id of the group shown first, or null for "the order the list comes in". */
    val first: StateFlow<String?> = _first.asStateFlow()

    /** Shows [groupId] first, or (null) goes back to the normal order. */
    fun setFirst(groupId: String?) {
        store.put(KEY, groupId.orEmpty())
        _first.value = groupId
    }

    /** Turns "show this group first" on or off for [groupId]. Turning it off for a group that is not the first one changes nothing. */
    fun toggleFirst(groupId: String) {
        if (_first.value == groupId) setFirst(null) else setFirst(groupId)
    }

    companion object {
        const val KEY = "group_first_id"
    }
}
