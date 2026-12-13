package com.haoshield.ui.launcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.launcher.InstalledApps
import com.haoshield.data.launcher.LaunchableApp
import com.haoshield.domain.launcher.AppSearch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AppsUiState(
    val loaded: Boolean = false,
    val query: String = "",
    val apps: List<LaunchableApp> = emptyList(),
)

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val installedApps: InstalledApps,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<AppsUiState> = combine(installedApps.observe(), query) { apps, q ->
        AppsUiState(
            loaded = true,
            query = q,
            apps = AppSearch.rank(apps, q) { it.label },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    /** Opens the app; the search is cleared so the list is whole again on the way back. */
    fun onOpen(app: LaunchableApp) {
        if (installedApps.open(app)) query.value = ""
    }

    fun onOpenDetails(app: LaunchableApp) {
        installedApps.openDetails(app)
    }
}
