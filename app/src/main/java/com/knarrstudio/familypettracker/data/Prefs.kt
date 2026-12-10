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

    private companion object {
        const val KEY_MEMBER = "current_member_id"
    }
}
