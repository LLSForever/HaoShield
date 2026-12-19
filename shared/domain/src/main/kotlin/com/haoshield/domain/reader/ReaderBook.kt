package com.haoshield.domain.reader

/**
 * The books the reader knows how to open.
 *
 * Only the structure lives here: which pages make up a book, and what each page is called. The
 * words themselves are never part of the app. The site's notice forbids copying or redistributing
 * its materials, so the reader fetches each page from falundafa.org on the phone, the way a
 * browser would, and keeps a private copy there. Nothing in this repository is book text.
 */
enum class ReaderLanguage(
    /** The language's name in its own words, as someone who reads it would look for it. */
    val nativeName: String,
    /** Its name in English, said beside the native name where the two differ. */
    val englishName: String,
    /** The language codes a phone's own language setting uses for it, e.g. `zh` in `zh-CN`. */
    private val phoneLanguageCodes: Set<String>,
) {
    ENGLISH(nativeName = "English", englishName = "English", phoneLanguageCodes = setOf("en")),

    /** Simplified Chinese, from gb.falundafa.org. Never converted from or to Traditional. */
    CHINESE_SIMPLIFIED(
        nativeName = "简体中文",
        englishName = "Chinese, Simplified",
        phoneLanguageCodes = setOf("zh"),
    ),
    ;

    /** Whether a phone set to [languageTag] (`en-AU`, `zh-Hans-CN`, `zh_TW`) reads this language. */
    fun isSpokenBy(languageTag: String): Boolean =
        languageTag.substringBefore('-').substringBefore('_').lowercase() in phoneLanguageCodes
}

data class ReaderChapter(
    /** Stable id: the page's file name without extension, e.g. `zfl_2018_3`. */
    val id: String,
    /** The chapter's name as the site's contents give it, e.g. "The Third Talk". */
    val title: String,
    val url: String,
)

data class ReaderEdition(
    /** Stable id, used for the offline copy's folder and the saved place. */
    val id: String,
    val bookTitle: String,
    /** "2018 translation", "简体" — what tells this edition apart from the others. */
    val editionLabel: String,
    val language: ReaderLanguage,
    val chapters: List<ReaderChapter>,
) {
    fun chapter(id: String): ReaderChapter? = chapters.firstOrNull { it.id == id }

    fun indexOf(chapterId: String): Int = chapters.indexOfFirst { it.id == chapterId }

    fun next(chapterId: String): ReaderChapter? =
        indexOf(chapterId).takeIf { it >= 0 }?.let { chapters.getOrNull(it + 1) }

    fun previous(chapterId: String): ReaderChapter? =
        indexOf(chapterId).takeIf { it > 0 }?.let { chapters.getOrNull(it - 1) }
}

/**
 * Builds a contents list from the site's own pages, in order. Each entry is the page's file name
 * and the title its contents give it; the file name, less its extension, becomes the chapter's
 * stable id.
 */
fun chaptersOf(baseUrl: String, vararg pages: Pair<String, String>): List<ReaderChapter> =
    pages.map { (file, title) ->
        ReaderChapter(id = file.substringBeforeLast('.'), title = title, url = baseUrl + file)
    }

/**
 * Every edition on the reader's shelf, in the order the shelf shows them.
 *
 * The shelf is plain data: a book is a title, an edition label and its contents list of pages.
 * Adding another book, from any tradition, means adding a preset like [FalunDafaBooks] to
 * [presets]; the reader, its contents, the offline copy and the allowed hosts all follow from it.
 */
object ReaderLibrary {

    private val presets: List<List<ReaderEdition>> = listOf(FalunDafaBooks.editions, HongYinBooks.editions)

    val editions: List<ReaderEdition> = presets.flatten()

    fun edition(id: String): ReaderEdition? = editions.firstOrNull { it.id == id }

    /** The edition a reader opens with when it's given none. */
    val default: ReaderEdition get() = editions.first()

    /** Every language the shelf has books in, in the order the shelf first meets them. */
    val languages: List<ReaderLanguage> = editions.map { it.language }.distinct()

    fun editionsIn(language: ReaderLanguage): List<ReaderEdition> =
        editions.filter { it.language == language }

    /** The first book in [language], or the shelf's first book if it has none in it. */
    fun defaultFor(language: ReaderLanguage): ReaderEdition = editionsIn(language).firstOrNull() ?: default
}
