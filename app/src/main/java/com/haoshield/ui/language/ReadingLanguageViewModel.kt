package com.haoshield.ui.language

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.domain.reader.ReadingLanguageStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The language you read in, for the introduction's last page and for Settings. */
@HiltViewModel
class ReadingLanguageViewModel @Inject constructor(
    private val store: ReadingLanguageStore,
) : ViewModel() {

    /** Null only for the moment before the saved choice has been read. */
    val language: StateFlow<ReaderLanguage?> = store.observeLanguage()
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    fun select(language: ReaderLanguage) {
        viewModelScope.launch { store.saveLanguage(language) }
    }
}
