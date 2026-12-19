package com.haoshield.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.gong.GongRepository
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The door after the five pages. The choice is stored when it is made. The introduction counts
 * as seen only once "Two ways to begin" is left, so a person who stops in between is not silently
 * given the practice path.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val gongRepository: GongRepository,
) : ViewModel() {

    fun choose(way: WayIn, onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.setWayIn(way)
            if (way.opensPractice) gongRepository.seedPresets()
            onDone()
        }
    }

    fun finishIntro(onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.setHasSeenIntro(true)
            onDone()
        }
    }
}
