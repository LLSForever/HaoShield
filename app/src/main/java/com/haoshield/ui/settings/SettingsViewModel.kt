package com.haoshield.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.blocking.SoftBlockGate
import com.haoshield.data.blocking.StrictBlockingController
import com.haoshield.data.focus.DoNotDisturbPreferences
import com.haoshield.data.focus.ProtectedTimeDoNotDisturb
import com.haoshield.data.gong.GongRepository
import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.data.lock.StayOnProtectionLocks
import com.haoshield.data.permission.ShieldPermissions
import com.haoshield.data.root.RootShell
import com.haoshield.data.service.accessibility.AccessibilityButtonAction
import com.haoshield.domain.model.BlockingMode
import com.haoshield.domain.model.SessionMode
import com.haoshield.domain.model.ShieldTokenKind
import com.haoshield.domain.model.ThemePreference
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.BlockingRepository
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.service.ShieldTokenStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BlockedGroupSummary(
    val name: String,
    val count: Int,
)

data class SettingsUiState(
    val mode: BlockingMode = BlockingMode.SOFTWARE,
    val hasNfcToken: Boolean = false,
    val hasQrToken: Boolean = false,
    val blockedGroups: List<BlockedGroupSummary> = emptyList(),
    val ambientSound: Boolean = true,
    val strictBlocking: Boolean = false,
    val rootAvailable: Boolean = false,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val accessibilityButtonAction: AccessibilityButtonAction = AccessibilityButtonAction.OPEN_APP,
    /** A Shield session is running, so the door at the foot of the page leads somewhere. */
    val canLeaveWithoutShield: Boolean = false,
    val softBlockSocial: Boolean = false,
) {
    val hasAnyToken: Boolean get() = hasNfcToken || hasQrToken
}

/** Soft block of social media, and whether the permissions it needs are already granted. */
data class SoftBlockSetting(
    val enabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
)

/** Do Not Disturb during protected time: whether you chose it, and whether the phone allows it. */
data class DoNotDisturbSetting(
    val enabled: Boolean = false,
    val accessGranted: Boolean = false,
)

/** The two optional locks, and whether snap-back can actually run. */
data class StayOnProtectionSetting(
    val locks: StayOnProtectionLocks = StayOnProtectionLocks.DEFAULT,
    val accessibilityEnabled: Boolean = false,
)

private data class SessionToggles(
    val ambient: Boolean,
    val strict: Boolean,
    val theme: ThemePreference,
    val accessibilityButton: AccessibilityButtonAction,
    val softBlock: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val strictBlockingController: StrictBlockingController,
    private val androidSettings: SettingsPreferencesDataStore,
    rootShell: RootShell,
    shieldTokenStore: ShieldTokenStore,
    blockingRepository: BlockingRepository,
    sessionManager: SessionManager,
    private val doNotDisturbPreferences: DoNotDisturbPreferences,
    private val doNotDisturb: ProtectedTimeDoNotDisturb,
    private val gongRepository: GongRepository,
    private val shieldPermissions: ShieldPermissions,
    private val softBlockGate: SoftBlockGate,
) : ViewModel() {

    private val doNotDisturbAccess = MutableStateFlow(doNotDisturb.isAccessGranted())
    private val accessibilityEnabled = MutableStateFlow(shieldPermissions.isAccessibilityServiceEnabled())
    private val overlayGranted = MutableStateFlow(shieldPermissions.canDrawOverlay())

    val doNotDisturbSetting: StateFlow<DoNotDisturbSetting> = combine(
        doNotDisturbPreferences.observeEnabled(),
        doNotDisturbAccess,
    ) { enabled, access -> DoNotDisturbSetting(enabled, access) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DoNotDisturbSetting(accessGranted = doNotDisturbAccess.value),
        )

    val stayOnProtectionSetting: StateFlow<StayOnProtectionSetting> = combine(
        androidSettings.observeStayOnProtectionLocks(),
        accessibilityEnabled,
    ) { locks, accessibility -> StayOnProtectionSetting(locks, accessibility) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StayOnProtectionSetting(
                accessibilityEnabled = accessibilityEnabled.value,
            ),
        )

    val softBlockSetting: StateFlow<SoftBlockSetting> = combine(
        softBlockGate.observeEnabled(),
        accessibilityEnabled,
        overlayGranted,
    ) { enabled, accessibility, overlay ->
        SoftBlockSetting(enabled, accessibility, overlay)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SoftBlockSetting(
            accessibilityEnabled = accessibilityEnabled.value,
            overlayGranted = overlayGranted.value,
        ),
    )

    // Passive check (no su invocation, no root prompt) — just whether Strict mode can be offered.
    private val rootAvailable: Boolean = rootShell.isRootBinaryPresent()

    private val sessionToggles = combine(
        settingsRepository.observeAmbientSoundEnabled(),
        settingsRepository.observeStrictBlockingEnabled(),
        settingsRepository.observeThemePreference(),
        androidSettings.observeAccessibilityButtonAction(),
        softBlockGate.observeEnabled(),
    ) { ambient, strict, theme, button, softBlock ->
        SessionToggles(ambient, strict, theme, button, softBlock)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.observeBlockingMode(),
        shieldTokenStore.observeRegisteredTokens(),
        blockingRepository.observeBlockedGroups(),
        sessionToggles,
        sessionManager.observeSessionState(),
    ) { mode, tokens, groups, toggles, session ->
        SettingsUiState(
            canLeaveWithoutShield = session?.session?.mode == SessionMode.SHIELD,
            mode = mode,
            hasNfcToken = tokens.any { it.kind == ShieldTokenKind.NFC },
            hasQrToken = tokens.any { it.kind == ShieldTokenKind.QR },
            blockedGroups = groups.map { BlockedGroupSummary(it.displayName, it.packageNames.size) },
            ambientSound = toggles.ambient,
            strictBlocking = toggles.strict,
            rootAvailable = rootAvailable,
            theme = toggles.theme,
            accessibilityButtonAction = toggles.accessibilityButton,
            softBlockSocial = toggles.softBlock,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(rootAvailable = rootAvailable),
    )

    /** The path in force. An upgrade with no stored choice stays on the practice path. */
    val way: StateFlow<WayIn> = combine(
        settingsRepository.observeWayIn(),
        settingsRepository.observeHasSeenIntro(),
    ) { stored, seen ->
        WayIn.resolve(stored, seen) ?: WayIn.PRACTISE
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WayIn.PRACTISE)

    fun onSelectWay(way: WayIn) {
        viewModelScope.launch {
            settingsRepository.setWayIn(way)
            // The first-run gong preset is written once, for the life of the install, and only
            // once this path is chosen. Leaving and returning does not hand a deleted preset back.
            if (way.opensPractice) gongRepository.seedPresets()
        }
    }

    fun onSelectMode(mode: BlockingMode) {
        viewModelScope.launch { settingsRepository.setBlockingMode(mode) }
    }

    fun onToggleAmbientSound(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAmbientSoundEnabled(enabled) }
    }

    /**
     * Turning it on without access saves the choice and returns true, so the screen can open the
     * phone's Do Not Disturb access list. It takes effect once access is granted.
     */
    fun onToggleDoNotDisturb(enabled: Boolean): Boolean {
        viewModelScope.launch { doNotDisturbPreferences.setEnabled(enabled) }
        return enabled && !doNotDisturb.isAccessGranted()
    }

    /** Back from the phone's settings: access may have changed, so look again and apply it. */
    fun onResume() {
        doNotDisturbAccess.value = doNotDisturb.isAccessGranted()
        doNotDisturb.reapply()
        accessibilityEnabled.value = shieldPermissions.isAccessibilityServiceEnabled()
        overlayGranted.value = shieldPermissions.canDrawOverlay()
    }

    /**
     * Turning the soft block on without the accessibility service or overlay permission saves the
     * choice and returns true, so the screen can open the phone's settings. It takes effect once
     * those are granted.
     */
    fun onToggleSoftBlockSocial(enabled: Boolean): Boolean {
        viewModelScope.launch { softBlockGate.setEnabled(enabled) }
        return enabled && (
            !shieldPermissions.isAccessibilityServiceEnabled() ||
                !shieldPermissions.canDrawOverlay()
            )
    }

    fun doNotDisturbAccessIntent() = doNotDisturb.accessSettingsIntent()

    fun onSelectTheme(preference: ThemePreference) {
        viewModelScope.launch { settingsRepository.setThemePreference(preference) }
    }

    fun onSelectAccessibilityButtonAction(action: AccessibilityButtonAction) {
        viewModelScope.launch { androidSettings.setAccessibilityButtonAction(action) }
    }

    fun onToggleStrictBlocking(enabled: Boolean) {
        if (enabled && !rootAvailable) return
        viewModelScope.launch {
            settingsRepository.setStrictBlockingEnabled(enabled)
            // If turned off while apps are suspended, release them immediately rather than waiting
            // for the session to end.
            if (!enabled) {
                strictBlockingController.releaseAll()
            }
        }
    }

    fun onToggleSnapBackIfLeave(enabled: Boolean) {
        viewModelScope.launch { androidSettings.setSnapBackIfLeave(enabled) }
    }

    fun onTogglePinScreen(enabled: Boolean) {
        viewModelScope.launch { androidSettings.setPinScreen(enabled) }
    }
}
