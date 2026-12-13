package com.haoshield.domain.reader

/**
 * The books the reader knows how to open.
 *
 * Only the structure lives here: which pages make up a book, and what each page is called. The
 * words themselves are never part of the app. The site's notice forbids copying or redistributing
 * its materials, so the reader fetches each page from falundafa.org on the phone, the way a
 * browser would, and keeps a private copy there. Nothing in this repository is book text.
 */
enum class ReaderLanguage {
    ENGLISH,

    /** Simplified Chinese, from gb.falundafa.org. Never converted from or to Traditional. */
    CHINESE_SIMPLIFIED,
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

/** Step one of the reading mode: Zhuan Falun, in the 2018 English translation and in Chinese. */
object ZhuanFalun {

    private const val EN_BASE = "https://en.falundafa.org/eng/"
    private const val GB_BASE = "https://gb.falundafa.org/chigb/"

    val English2018 = ReaderEdition(
        id = "zfl_en_2018",
        bookTitle = "Zhuan Falun",
        editionLabel = "English · 2018 translation",
        language = ReaderLanguage.ENGLISH,
        chapters = listOf(
            "0" to "On Dafa",
            "1" to "The First Talk",
            "2" to "The Second Talk",
            "3" to "The Third Talk",
            "4" to "The Fourth Talk",
            "5" to "The Fifth Talk",
            "6" to "The Sixth Talk",
            "7" to "The Seventh Talk",
            "8" to "The Eighth Talk",
            "9" to "The Ninth Talk",
            "post" to "Postscript",
        ).map { (suffix, title) ->
            ReaderChapter(id = "zfl_2018_$suffix", title = title, url = "${EN_BASE}zfl_2018_$suffix.html")
        },
    )

    val ChineseSimplified = ReaderEdition(
        id = "zfl_gb",
        bookTitle = "转法轮",
        editionLabel = "中文 · 简体",
        language = ReaderLanguage.CHINESE_SIMPLIFIED,
        chapters = listOf(
            "01" to "论语",
            "1" to "第一讲",
            "2" to "第二讲",
            "3" to "第三讲",
            "4" to "第四讲",
            "5" to "第五讲",
            "6" to "第六讲",
            "7" to "第七讲",
            "8" to "第八讲",
            "9" to "第九讲",
        ).map { (suffix, title) ->
            ReaderChapter(id = "zfl_$suffix", title = title, url = "${GB_BASE}zfl_$suffix.htm")
        },
    )

    val editions: List<ReaderEdition> = listOf(English2018, ChineseSimplified)

    fun edition(id: String): ReaderEdition? = editions.firstOrNull { it.id == id }
}
