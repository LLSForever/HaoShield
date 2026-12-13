package com.haoshield.ui.websites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.permission.ShieldPermissions
import com.haoshield.data.websites.WebsitePreferencesDataStore
import com.haoshield.domain.websites.DailyAllowance
import com.haoshield.domain.websites.WebsiteGroup
import com.haoshield.domain.websites.WebsiteHosts
import com.haoshield.domain.websites.WebsitePresets
import com.haoshield.domain.websites.WebsiteRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WebsitesUiState(
    val loaded: Boolean = false,
    val rules: WebsiteRules = WebsiteRules(),
    val serviceOn: Boolean = true,
    val usedTodayMillis: Long = 0L,
) {
    /** Sites the person added that no preset group lists. */
    val ownHosts: List<String>
        get() = rules.hosts
            .filter { host -> WebsitePresets.groups.none { host in it.hosts } }
            .sorted()
}

/**
 * Websites in browsers: which sites rest, when, and for how long a day they stay open. Every
 * change is saved straight away; the blocking service reads the same store.
 */
@HiltViewModel
class WebsitesViewModel @Inject constructor(
    private val store: WebsitePreferencesDataStore,
    private val shieldPermissions: ShieldPermissions,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WebsitesUiState())
    val uiState: StateFlow<WebsitesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            store.observeRules().collect { rules ->
                _uiState.update { it.copy(loaded = true, rules = rules) }
            }
        }
    }

    fun onResume() {
        viewModelScope.launch {
            val usage = store.getUsage()
            val used = if (usage?.date == LocalDate.now()) usage.millis else 0L
            _uiState.update {
                it.copy(
                    serviceOn = shieldPermissions.isAccessibilityServiceEnabled(),
                    usedTodayMillis = used,
                )
            }
        }
    }

    fun onEnabled(enabled: Boolean) = change { it.copy(enabled = enabled) }

    fun onToggleHost(host: String) = change { rules ->
        val hosts = rules.hosts
        rules.copy(customHosts = if (host in hosts) hosts - host else hosts + host)
    }

    /** All of a group on, or all of it off when every one of its sites is already on. */
    fun onToggleGroup(group: WebsiteGroup) = change { rules ->
        val hosts = rules.hosts
        val allOn = group.hosts.all { it in hosts }
        rules.copy(customHosts = if (allOn) hosts - group.hosts.toSet() else hosts + group.hosts)
    }

    /** Adds a site typed by the person. False when the text can't be a site, so nothing changes. */
    fun onAddHost(text: String): Boolean {
        val host = WebsiteHosts.normaliseEntry(text.trim().lowercase()) ?: return false
        change { rules -> rules.copy(customHosts = rules.hosts + host) }
        return true
    }

    fun onHoursEnabled(enabled: Boolean) = change { it.copy(restHours = it.restHours.copy(enabled = enabled)) }

    fun onToggleDay(day: DayOfWeek) = change { rules ->
        val days = rules.restHours.days
        rules.copy(restHours = rules.restHours.copy(days = if (day in days) days - day else days + day))
    }

    fun onStart(hour: Int, minute: Int) = change {
        it.copy(restHours = it.restHours.copy(startMinute = hour * 60 + minute))
    }

    fun onEnd(hour: Int, minute: Int) = change {
        it.copy(restHours = it.restHours.copy(endMinute = hour * 60 + minute))
    }

    fun onAllowanceEnabled(enabled: Boolean) = change {
        it.copy(allowance = it.allowance.copy(enabled = enabled))
    }

    fun onAllowanceStep(up: Boolean) = change { rules ->
        val now = rules.allowance.minutes
        val next = if (up) {
            (now / STEP_MINUTES + 1) * STEP_MINUTES
        } else {
            ((now - 1) / STEP_MINUTES) * STEP_MINUTES
        }
        rules.copy(allowance = rules.allowance.copy(minutes = next.coerceIn(STEP_MINUTES, MAX_SHOWN_MINUTES)))
    }

    private fun change(edit: (WebsiteRules) -> WebsiteRules) {
        viewModelScope.launch { store.updateRules(edit) }
    }

    companion object {
        const val STEP_MINUTES = 5
        val MAX_SHOWN_MINUTES = minOf(4 * 60, DailyAllowance.MAX_MINUTES)
    }
}
