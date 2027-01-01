package com.haoshield.ui.launcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.blocking.SoftBlockGate
import com.haoshield.data.blocking.SoftBlockPreferencesDataStore
import com.haoshield.data.launcher.BubbleSide
import com.haoshield.data.launcher.InstalledApps
import com.haoshield.data.launcher.LaunchableApp
import com.haoshield.data.launcher.LauncherPreferencesDataStore
import com.haoshield.domain.launcher.LauncherCatalog
import com.haoshield.domain.launcher.LauncherFavourites
import com.haoshield.domain.launcher.LauncherOpen
import com.haoshield.domain.model.SessionState
import com.haoshield.domain.repository.BlockingRepository
import com.haoshield.domain.service.Clock
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LauncherApp(
    val app: LaunchableApp,
    val favourite: Boolean,
    val faded: Boolean,
)

data class LauncherUiState(
    val loaded: Boolean = false,
    val favourites: List<LauncherApp> = emptyList(),
    val others: List<LauncherApp> = emptyList(),
    val hidden: List<LaunchableApp> = emptyList(),
    val query: String = "",
    val searchFavourites: List<LauncherApp> = emptyList(),
    val searchOthers: List<LauncherApp> = emptyList(),
    val bubbleSide: BubbleSide = BubbleSide.RIGHT,
    val quietLine: Boolean = true,
)

private data class PrefBundle(
    val apps: List<LaunchableApp>,
    val favourites: List<String>,
    val hidden: Set<String>,
    val side: BubbleSide,
    val quiet: Boolean,
)

private data class BlockBundle(
    val query: String,
    val session: SessionState?,
    val blocked: Set<String>,
    val softOn: Boolean,
    val social: Set<String>,
    val softAllowed: Set<String>,
)

@HiltViewModel
class LauncherViewModel @Inject constructor(
    private val installedApps: InstalledApps,
    private val prefs: LauncherPreferencesDataStore,
    sessionManager: SessionManager,
    blockingRepository: BlockingRepository,
    private val softBlockGate: SoftBlockGate,
    private val softPasses: SoftBlockPreferencesDataStore,
    private val clock: Clock,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val softSocial = MutableStateFlow<Set<String>>(emptySet())
    private val softAllowed = MutableStateFlow<Set<String>>(emptySet())

    private val prefBundle = combine(
        installedApps.observe(),
        prefs.observeFavourites(),
        prefs.observeHidden(),
        prefs.observeBubbleSide(),
        prefs.observeQuietLine(),
    ) { apps, favourites, hidden, side, quiet ->
        PrefBundle(apps, favourites, hidden, side, quiet)
    }

    private val blockBundle = combine(
        query,
        sessionManager.observeSessionState(),
        blockingRepository.observeBlockedPackageNames(),
        softBlockGate.observeEnabled(),
        combine(softSocial, softAllowed) { social, allowed -> social to allowed },
    ) { q, session, blocked, softOn, soft ->
        BlockBundle(q, session, blocked, softOn, soft.first, soft.second)
    }

    val uiState: StateFlow<LauncherUiState> = combine(prefBundle, blockBundle) { pref, block ->
        arrange(pref, block)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LauncherUiState())

    init {
        viewModelScope.launch {
            prefBundle.collect { pref ->
                val present = pref.apps.map { it.key }.toSet()
                val prunedFav = LauncherFavourites.prune(pref.favourites, present)
                val prunedHidden = pref.hidden.filter { it in present }.toSet()
                if (prunedFav != pref.favourites) prefs.setFavourites(prunedFav)
                if (prunedHidden != pref.hidden) prefs.setHidden(prunedHidden)
            }
        }
        viewModelScope.launch {
            combine(
                softBlockGate.observeEnabled(),
                blockingRepository.observeBlockedPackageNames(),
                sessionManager.observeSessionState(),
            ) { _, _, _ -> }.collect { refreshSoft() }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clearQuery() {
        query.value = ""
    }

    /** Starts the app. Blocking is unchanged: the existing cover still decides. */
    fun open(item: LauncherApp) {
        if (installedApps.open(item.app)) query.value = ""
    }

    fun openDetails(item: LauncherApp) {
        installedApps.openDetails(item.app)
    }

    fun uninstall(item: LauncherApp) {
        installedApps.requestUninstall(item.app)
    }

    fun toggleFavourite(item: LauncherApp) {
        viewModelScope.launch {
            val current = uiState.value.favourites.map { it.app.key }
            val next = if (item.app.key in current) {
                LauncherFavourites.remove(current, item.app.key)
            } else {
                LauncherFavourites.add(current, item.app.key)
            }
            prefs.setFavourites(next)
        }
    }

    fun moveFavourite(from: Int, to: Int) {
        viewModelScope.launch {
            val current = uiState.value.favourites.map { it.app.key }
            prefs.setFavourites(LauncherFavourites.move(current, from, to))
        }
    }

    fun hide(item: LauncherApp) {
        viewModelScope.launch {
            val hidden = uiState.value.hidden.map { it.key }.toSet() + item.app.key
            prefs.setHidden(hidden)
            val fav = uiState.value.favourites.map { it.app.key }
            prefs.setFavourites(LauncherFavourites.remove(fav, item.app.key))
        }
    }

    fun restore(app: LaunchableApp) {
        viewModelScope.launch {
            val hidden = uiState.value.hidden.map { it.key }.toSet() - app.key
            prefs.setHidden(hidden)
        }
    }

    fun setBubbleSide(side: BubbleSide) {
        viewModelScope.launch { prefs.setBubbleSide(side) }
    }

    fun setQuietLine(shown: Boolean) {
        viewModelScope.launch { prefs.setQuietLine(shown) }
    }

    private fun arrange(pref: PrefBundle, block: BlockBundle): LauncherUiState {
        val present = pref.apps.map { it.key }.toSet()
        val favouriteKeys = LauncherFavourites.prune(pref.favourites, present)
        val hidden = pref.hidden.filter { it in present }.toSet()
        val now = clock.nowMillis()
        val sessionAllowed = block.session?.temporarilyAllowedPackages
            ?.filterValues { it > now }
            ?.keys
            .orEmpty()
        fun wrap(app: LaunchableApp, favourite: Boolean) = LauncherApp(
            app = app,
            favourite = favourite,
            faded = LauncherOpen.boundaryExpected(
                packageName = app.packageName,
                sessionActive = block.session != null,
                blocked = block.blocked,
                temporarilyAllowed = sessionAllowed,
                softBlockEnabled = block.softOn,
                softSocialPackages = block.social,
                softAllowed = block.softAllowed,
            ),
        )
        val favApps = LauncherCatalog.favourites(pref.apps, favouriteKeys, hidden) { it.key }
        val otherApps = LauncherCatalog.others(
            pref.apps, favouriteKeys, hidden, { it.key }, { it.label },
        )
        val search = LauncherCatalog.search(
            pref.apps, block.query, favouriteKeys, hidden, { it.key }, { it.label },
        )
        return LauncherUiState(
            loaded = true,
            favourites = favApps.map { wrap(it, true) },
            others = otherApps.map { wrap(it, false) },
            hidden = pref.apps.filter { it.key in hidden },
            query = block.query,
            searchFavourites = search.favourites.map { wrap(it, true) },
            searchOthers = search.others.map { wrap(it, false) },
            bubbleSide = pref.side,
            quietLine = pref.quiet,
        )
    }

    private suspend fun refreshSoft() {
        softSocial.value = softBlockGate.socialPackages()
        val now = clock.nowMillis()
        softAllowed.value = softPasses.getPasses(now).keys
    }
}
