package com.haoshield.data.reader

import com.haoshield.domain.reader.ReaderBlock
import com.haoshield.domain.reader.ReaderBlock.Kind
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException

/**
 * Turns a Hong Yin volume into the blocks of one poem.
 *
 * English I–III arrive as the PDF the site's reader opens. English IV–VI are Word HTML, one
 * poem title to a `PoemTitle` paragraph. The Chinese of Hong Yin and Hong Yin II is one HTML
 * page of poems, each marked with a numbered anchor. Scanned volumes are a page of pictures
 * and come back as picture blocks whose text is the picture's address.
 *
 * The poem asked for is the number in the address fragment (`#3` is the third poem). The lines
 * are the page's own. A line break that only hyphenates a word is joined, because that hyphen
 * belongs to the narrow column and not to the word.
 */
object PoemPages {

    fun fromPdf(bytes: ByteArray, baseUri: String, chapterTitle: String): List<ReaderBlock> =
        try {
            blocksOf(pdfPoems(bytes), baseUri, chapterTitle)
        } catch (e: IOException) {
            listOf(titleBlock(chapterTitle))
        }

    /**
     * A poem volume, or a scanned page, or null when this is an ordinary lecture page.
     */
    fun fromHtml(document: Document, baseUri: String, chapterTitle: String): List<ReaderBlock>? {
        if (document.select("p.PoemTitle").isNotEmpty()) {
            return blocksOf(englishPoems(document), baseUri, chapterTitle)
        }
        val numbered = document.select("a[name]").filter { ANCHOR.matches(it.attr("name")) }
        // Two-digit anchors are how these volumes mark poems. A lecture's sections are "1", "2".
        if (numbered.isNotEmpty()) {
            return blocksOf(chinesePoems(document), baseUri, chapterTitle)
        }
        val pictures = pictureUrls(document)
        val words = document.body()?.text()?.trim().orEmpty()
        if (pictures.isNotEmpty() && words.length < MAX_TEXT_ON_A_SCAN) {
            return pictures.mapIndexed { index, url ->
                ReaderBlock(index = index, kind = Kind.PICTURE, text = url, section = null)
            }
        }
        return null
    }

    private fun blocksOf(poems: List<Poem>, baseUri: String, chapterTitle: String): List<ReaderBlock> {
        if (poems.isEmpty()) return listOf(titleBlock(chapterTitle))
        val index = baseUri.substringAfter('#', "").toIntOrNull()?.minus(1)
        val poem = when {
            index != null && index in poems.indices -> poems[index]
            else -> poems.firstOrNull { letters(it.title) == letters(chapterTitle) } ?: poems.first()
        }
        return poem.blocks()
    }

    private data class Poem(val title: String, val lines: List<String>, val footnotes: List<String>) {
        fun blocks(): List<ReaderBlock> {
            val blocks = mutableListOf<ReaderBlock>()
            fun add(kind: Kind, text: String) {
                blocks += ReaderBlock(index = blocks.size, kind = kind, text = text, section = null)
            }
            add(Kind.CHAPTER_TITLE, title)
            var previousBlank = false
            for (raw in lines) {
                val shown = verseText(raw)
                if (shown.isEmpty()) {
                    if (!previousBlank && blocks.last().kind != Kind.CHAPTER_TITLE) add(Kind.STANZA_BREAK, "")
                    previousBlank = true
                    continue
                }
                previousBlank = false
                val kind = when {
                    isDate(shown) -> Kind.COLOPHON
                    shown.startsWith("Note") || shown.startsWith("*") -> Kind.FOOTNOTE
                    else -> Kind.VERSE
                }
                add(kind, shown)
            }
            footnotes.forEach { add(Kind.FOOTNOTE, it) }
            return blocks
        }
    }

    private fun pdfPoems(bytes: ByteArray): List<Poem> {
        val stripper = LineStripper()
        PDDocument.load(bytes).use { document -> stripper.getText(document) }
        val poems = mutableListOf<PoemBuilder>()
        var notes: PoemBuilder? = null
        for (page in stripper.pages) {
            if (page.any { DOTS.containsMatchIn(it.text) }) continue
            val body = withoutFooter(page)
            if (body.isEmpty()) continue
            val first = clean(body.first().text)
            if (notes != null || first.startsWith("p. ") || first.startsWith("endnote", ignoreCase = true)) {
                if (notes == null) {
                    notes = PoemBuilder("Endnotes")
                    poems += notes
                }
                notes.append(body, skip = 0)
                continue
            }
            val title = titleOf(body)
            if (title == null) {
                poems.lastOrNull()?.append(body, skip = 0)
                continue
            }
            if (isCover(title)) continue
            val poem = PoemBuilder(if (letters(title).startsWith("endnote")) "Endnotes" else title)
            poems += poem
            poem.append(body, skip = titleLines(body))
            if (poem.title == "Endnotes") notes = poem
        }
        return poems.map { it.build() }
    }

    private class PoemBuilder(val title: String) {
        private val lines = mutableListOf<String>()
        fun append(body: List<PdfLine>, skip: Int) {
            val rest = body.drop(skip)
            var previous: PdfLine? = null
            for (line in rest) {
                if (previous != null && line.y - previous.y > STANZA_GAP) lines += ""
                lines += line.text
                previous = line
            }
        }
        fun build(): Poem = Poem(title, joinHyphens(lines), emptyList())
    }

    private class LineStripper : PDFTextStripper() {
        val pages = mutableListOf<List<PdfLine>>()
        private val current = mutableListOf<PdfLine>()
        init {
            sortByPosition = true
        }
        override fun startPage(page: PDPage) {
            current.clear()
        }
        override fun endPage(page: PDPage) {
            pages += current.toList()
        }
        override fun writeString(text: String, textPositions: List<TextPosition>) {
            if (textPositions.isEmpty() || text.isBlank()) return
            val y = textPositions[0].yDirAdj
            val last = current.lastOrNull()
            if (last != null && kotlin.math.abs(last.y - y) < SAME_LINE) {
                last.text += text
            } else {
                current += PdfLine(y, text)
            }
        }
    }

    private data class PdfLine(val y: Float, var text: String)

    private fun withoutFooter(page: List<PdfLine>): List<PdfLine> {
        val lowest = page.maxOfOrNull { it.y } ?: return page
        return page.filterNot { line ->
            line.y >= lowest - FOOTER_BAND && line.text.trim().all { it.isDigit() }
        }
    }

    private fun titleOf(body: List<PdfLine>): String? {
        if (body.size < 2) return null
        val firstGap = body[1].y - body[0].y
        if (firstGap > TITLE_GAP) return clean(body[0].text)
        if (body.size > 2) {
            val secondGap = body[2].y - body[1].y
            if (secondGap > TITLE_GAP && firstGap < TITLE_GAP) {
                return clean(body[0].text + " " + body[1].text)
            }
        }
        return null
    }

    private fun titleLines(body: List<PdfLine>): Int {
        if (body.size < 2) return 1
        val firstGap = body[1].y - body[0].y
        if (firstGap > TITLE_GAP) return 1
        return 2
    }

    private fun isCover(title: String): Boolean {
        val name = letters(title)
        return name.startsWith("hongyin") || name == "thegrandverses"
    }

    private fun englishPoems(document: Document): List<Poem> {
        val footnotes = document.select("[id^=ftn], [id^=_ftn]").mapNotNull { note ->
            val text = clean(note.text())
            text.takeIf { it.isNotEmpty() }?.let { noteKey(note.id()) to it }
        }.toMap()
        val poems = mutableListOf<Draft>()
        for (paragraph in document.select("p")) {
            if (inFootnote(paragraph)) continue
            val text = clean(paragraph.text())
            if (paragraph.className().contains("PoemTitle")) {
                if (text.isNotEmpty()) poems += Draft(text)
            }
            val poem = poems.lastOrNull() ?: continue
            val refs = paragraph.select("a[href^=#_ftn], a[href^=#ftn]").map {
                noteKey(it.attr("href").removePrefix("#"))
            }
            poem.notes += refs
            if (paragraph.className().contains("PoemTitle")) continue
            if (text.isEmpty()) poem.lines += "" else poem.lines += text
        }
        return poems.map { draft ->
            val notes = draft.notes.mapNotNull { footnotes[it] }.distinct()
            Poem(draft.title, draft.lines, notes)
        }
    }

    private class Draft(val title: String) {
        val lines = mutableListOf<String>()
        val notes = mutableListOf<String>()
    }

    private fun chinesePoems(document: Document): List<Poem> {
        val seen = mutableSetOf<String>()
        val poems = mutableListOf<Poem>()
        val anchors = document.select("a[name]")
            .filter { ANCHOR.matches(it.attr("name")) }
            .sortedBy { it.attr("name").toIntOrNull() ?: 0 }
        for (anchor in anchors) {
            val name = anchor.attr("name")
            if (!seen.add(name)) continue
            val cell = anchor.parents().firstOrNull { it.normalName() == "td" } ?: continue
            val title = clean(cell.select("font[size=4]").first()?.text().orEmpty())
            if (title.isEmpty()) continue
            val segments = segmentsOf(cell)
            val body = mutableListOf<String>()
            var removedTitle = false
            for (segment in segments) {
                val text = clean(segment)
                if (text.isEmpty()) {
                    body += ""
                    continue
                }
                if (!removedTitle && (text == title || text.startsWith(title))) {
                    removedTitle = true
                    val rest = text.removePrefix(title).trim()
                    if (rest.isNotEmpty()) body += rest
                    continue
                }
                body += text
            }
            poems += Poem(title, body, emptyList())
        }
        return poems
    }

    private fun segmentsOf(cell: Element): List<String> {
        val html = cell.html().replace(Regex("(?i)<br\\s*/?>"), BREAK)
        return org.jsoup.Jsoup.parse(html).text().split(BREAK)
    }

    private fun pictureUrls(document: Document): List<String> =
        document.select("img[src]").mapNotNull { image ->
            val url = image.absUrl("src").ifEmpty { return@mapNotNull null }
            val name = url.substringAfterLast('/').substringBefore('?').lowercase()
            if (name.startsWith("up.") || name.startsWith("left.") || name.startsWith("right.")) return@mapNotNull null
            if ("1pix" in name) return@mapNotNull null
            url
        }

    private fun noteKey(id: String): String = id.trim().trimStart('_')

    private fun inFootnote(element: Element): Boolean =
        element.className().contains("Footnote") || element.parents().any { it.id().startsWith("ftn") }

    private fun joinHyphens(lines: List<String>): List<String> {
        val joined = mutableListOf<String>()
        for (line in lines) {
            val previous = joined.lastOrNull()
            val next = line.trimStart()
            if (previous != null && previous.endsWith("-") && next.firstOrNull()?.isLowerCase() == true) {
                joined[joined.lastIndex] = previous.dropLast(1) + next
            } else {
                joined += line
            }
        }
        return joined
    }

    /** Keeps one leading space when the line was indented, and collapses the rest. */
    private fun verseText(raw: String): String {
        val single = raw.replace("\n", "")
        val indented = single.startsWith(" ")
        val collapsed = clean(single)
        if (collapsed.isEmpty()) return ""
        return if (indented) " $collapsed" else collapsed
    }

    private fun clean(text: String): String = text.replace(Regex("\\s+"), " ").trim()

    private fun letters(text: String) = buildString {
        text.forEach { if (it.isLetterOrDigit()) append(it.lowercaseChar()) }
    }

    private fun isDate(line: String): Boolean {
        val text = line.trim()
        if (MONTH.containsMatchIn(text)) return true
        return text.length <= 40 && text.contains('年') && (text.contains('月') || text.contains('日'))
    }

    private fun titleBlock(title: String) =
        ReaderBlock(index = 0, kind = Kind.CHAPTER_TITLE, text = title, section = null)

    private val ANCHOR = Regex("\\d{2,}")
    private val DOTS = Regex("(?:\\.\\s+){3,}")
    private val MONTH = Regex(
        "^(January|February|March|April|May|June|July|August|September|October|November|December|Spring|Summer|Autumn|Fall|Winter)\\b",
    )
    private const val BREAK = "\u0001"
    private const val SAME_LINE = 1.5f
    private const val TITLE_GAP = 26f
    private const val STANZA_GAP = 26f
    private const val FOOTER_BAND = 30f
    private const val MAX_TEXT_ON_A_SCAN = 80
}
