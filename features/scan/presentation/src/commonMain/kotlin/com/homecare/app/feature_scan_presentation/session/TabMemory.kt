package com.homecare.app.feature_scan_presentation.session

import com.homecare.app.feature_scan_domain.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.serializer

/** Remembers the open tab, so reopening the app returns to where the user was. */
class TabMemory(private val store: SessionStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _tab = MutableStateFlow<String?>(null)

    /** Tab name, or null until loaded / never set. */
    val tab: StateFlow<String?> = _tab.asStateFlow()

    init {
        scope.launch {
            val saved = store.load(KEY, String.serializer())
            if (_tab.value == null) _tab.value = saved
        }
    }

    fun select(name: String) {
        _tab.value = name
        scope.launch { store.save(KEY, String.serializer(), name) }
    }

    private companion object {
        const val KEY = "tab"
    }
}
