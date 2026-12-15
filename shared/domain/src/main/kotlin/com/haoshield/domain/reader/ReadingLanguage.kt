package com.haoshield.domain.reader

import kotlinx.coroutines.flow.Flow

/**
 * Which language you read in. Its books come first on the Read shelf; the books in other
 * languages wait under "Other languages", a tap away. Asked once at the end of the introduction,
 * and changed in Settings.
 */
interface ReadingLanguageStore {
    /** The language you chose, or until you've chosen, the best guess from [ReadingLanguageGuess]. */
    fun observeLanguage(): Flow<ReaderLanguage>

    suspend fun saveLanguage(language: ReaderLanguage)
}

/**
 * The language to assume before anyone has chosen one, so that people who finished the intro
 * before the choice existed still get a sensible shelf.
 *
 * The books you've already been reading say the most: if every book you have a place in is in one
 * language, that's yours. Otherwise the phone's own language, where the shelf has books in it.
 * Otherwise the shelf's first language.
 */
object ReadingLanguageGuess {

    fun guess(
        readEditionIds: Collection<String>,
        phoneLanguageTag: String,
        shelf: List<ReaderEdition> = ReaderLibrary.editions,
    ): ReaderLanguage {
        val shelfLanguages = shelf.map { it.language }.distinct()
        val readLanguages = readEditionIds
            .mapNotNull { id -> shelf.firstOrNull { it.id == id }?.language }
            .distinct()
        readLanguages.singleOrNull()?.let { return it }
        shelfLanguages.firstOrNull { it.isSpokenBy(phoneLanguageTag) }?.let { return it }
        return shelfLanguages.firstOrNull() ?: ReaderLanguage.ENGLISH
    }
}
