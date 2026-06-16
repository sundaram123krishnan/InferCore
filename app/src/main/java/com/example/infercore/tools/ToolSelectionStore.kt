package com.example.infercore.tools

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.tools.ToolRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.toolSelectionDataStore: DataStore<Preferences> by preferencesDataStore(name = "tool_selection")

@Singleton
class ToolSelectionStore @Inject constructor(
    @ApplicationContext context: Context,
    dispatchers: DispatcherProvider,
    registry: ToolRegistry,
) {
    private val dataStore = context.toolSelectionDataStore
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val availableIds: Set<ToolId> =
        registry.availableTools().mapTo(LinkedHashSet()) { it.id }

    private val _enabled = MutableStateFlow(availableIds)
    val enabled: StateFlow<Set<ToolId>> = _enabled.asStateFlow()

    private val _applied = MutableStateFlow<Set<ToolId>?>(null)
    val applied: StateFlow<Set<ToolId>?> = _applied.asStateFlow()

    init {
        scope.launch {
            dataStore.data.collect { prefs -> _enabled.value = decode(prefs) }
        }
    }

    fun current(): Set<ToolId> = _enabled.value

    fun markApplied(selection: Set<ToolId>) {
        _applied.value = selection
    }

    fun markUnloaded() {
        _applied.value = null
    }

    fun setEnabled(id: ToolId, enabled: Boolean) {
        if (id !in availableIds) return
        scope.launch {
            dataStore.edit { prefs ->
                val current = prefs[KEY_ENABLED] ?: availableIds.mapTo(HashSet()) { it.value }
                prefs[KEY_ENABLED] = if (enabled) current + id.value else current - id.value
            }
        }
    }

    private fun decode(prefs: Preferences): Set<ToolId> {
        val stored = prefs[KEY_ENABLED] ?: return availableIds
        return stored.mapTo(LinkedHashSet(), ::ToolId).intersect(availableIds)
    }

    private companion object {
        val KEY_ENABLED = stringSetPreferencesKey("enabled_tools")
    }
}
