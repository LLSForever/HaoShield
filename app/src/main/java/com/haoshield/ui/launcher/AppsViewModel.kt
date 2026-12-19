package com.haoshield.ui.launcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.launcher.InstalledApps
import com.haoshield.data.launcher.LaunchableApp
import com.haoshield.domain.launcher.HomeAppList
import com.haoshield.domain.repository.BlockingRepository
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class AppsUiState(
    val loaded: Boolean = false,
    val query: String = "",
    val apps: List<LaunchableApp> = emptyList(),
    val rested: List<LaunchableApp> = emptyList(),
    val restedOpen: Boolean = false,
    /** A search found nothing in view, and a rested app is being kept behind the closed line. */
    val someAreResting: Boolean = false,
)

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val installedApps: InstalledApps,
    sessionManager: SessionManager,
    blockingRepository: BlockingRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val restedOpen = MutableStateFlow(false)

    val uiState: StateFlow<AppsUiState> = combine(
        installedApps.observe(),
        query,
        sessionManager.observeSessionState(),
        blockingRepository.observeBlockedPackageNames(),
        restedOpen,
    ) { apps, q, session, blocked, open ->
        val arranged = HomeAppList.arrange(
            apps = apps,
            query = q,
            blocked = blocked,
            protected = session != null,
            restedOpen = open,
            packageName = { it.packageName },
            label = { it.label },
        )
        AppsUiState(
            loaded = true,
            query = q,
            apps = arranged.shown,
            rested = arranged.rested,
            restedOpen = open && session != null,
            someAreResting = arranged.someAreResting,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onToggleRested() {
        restedOpen.update { !it }
    }

    /** Opens the app; the search is cleared so the list is whole again on the way back. */
    fun onOpen(app: LaunchableApp) {
        if (installedApps.open(app)) query.value = ""
    }

    fun onOpenDetails(app: LaunchableApp) {
        installedApps.openDetails(app)
    }
}
