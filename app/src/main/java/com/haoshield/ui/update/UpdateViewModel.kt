package com.haoshield.ui.update

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.update.AppUpdater
import com.haoshield.data.update.UpdateState
import com.haoshield.domain.update.TestBuild
import com.haoshield.domain.update.UpdatePolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updater: AppUpdater,
) : ViewModel() {

    val enabled: Boolean get() = updater.enabled
    val installedVersionName: String get() = updater.installedVersionName

    val state: StateFlow<UpdateState> = updater.state

    val autoCheck: StateFlow<Boolean> = updater.observeAutoCheck()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /**
     * What Home shows, if anything: a newer build you haven't set aside, and then how its update
     * is going. A failed look is never shown on Home; Settings is the place to try again.
     */
    val homeState: StateFlow<UpdateState?> = combine(
        updater.state,
        updater.observeSetAside(),
    ) { state, setAside ->
        when (state) {
            is UpdateState.Available ->
                state.takeIf { UpdatePolicy.offerOnHome(updater.installedVersionCode, state.build, setAside) }
            UpdateState.CheckingAgain,
            is UpdateState.Downloading,
            is UpdateState.NeedsInstallPermission,
            is UpdateState.Installing,
            -> state
            is UpdateState.SignedDifferently ->
                state.takeIf { setAside == null || state.build.versionCode > setAside }
            is UpdateState.Failed ->
                state.takeIf { s -> s.build != null && (setAside == null || s.build.versionCode > setAside) }
            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onAppOpened() = updater.checkIfDue()
    fun onResume() = updater.onResume()
    fun checkNow() = updater.checkNow()
    fun update(build: TestBuild) = updater.update(build)
    fun setAside(build: TestBuild) = updater.setAside(build)
    fun setAutoCheck(on: Boolean) = updater.setAutoCheck(on)
    fun installPermissionIntent(): Intent = updater.installPermissionIntent()
    fun releasePageIntent(): Intent = updater.releasePageIntent()
}
