package com.knarrstudio.familypettracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings for this phone only, such as who is using it. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    private val _currentMemberId = MutableStateFlow(sp.getString(KEY_MEMBER, null))
    val currentMemberId: StateFlow<String?> = _currentMemberId.asStateFlow()

    fun setCurrentMember(id: String?) {
        sp.edit().putString(KEY_MEMBER, id).apply()
        _currentMemberId.value = id
    }

    private val _householdId = MutableStateFlow(sp.getString(KEY_HOUSEHOLD, null))
    /** The shared household this phone syncs with, or null when the data stays on this phone only. */
    val householdId: StateFlow<String?> = _householdId.asStateFlow()

    fun setHousehold(id: String?) {
        sp.edit().putString(KEY_HOUSEHOLD, id).apply()
        _householdId.value = id
    }

    private val _fedWindowHours = MutableStateFlow(sp.getInt(KEY_FED_WINDOW, 3))
    /** A pet's dashboard tile is highlighted if it ate within this many hours. */
    val fedWindowHours: StateFlow<Int> = _fedWindowHours.asStateFlow()

    fun setFedWindowHours(hours: Int) {
        sp.edit().putInt(KEY_FED_WINDOW, hours).apply()
        _fedWindowHours.value = hours
    }

    private companion object {
        const val KEY_FED_WINDOW = "fed_window_hours"
        const val KEY_MEMBER = "current_member_id"
        const val KEY_HOUSEHOLD = "household_id"
    }
}
