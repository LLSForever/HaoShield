package com.haoshield.data.reader

import com.haoshield.domain.reader.ReaderBlock
import com.haoshield.domain.reader.ReaderBlock.Kind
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
 * belongs to the narrow column and not to the word. Spaces that the PDF or Word export set
 * before punctuation are closed up, because the printed line has none. Indent that belongs to
 * a couplet is kept as indent, not as a stray leading space in the words.
 */
object PoemPages {

    fun fromPdf(
        bytes: ByteArray,
        baseUri: String,
        chapterTitle: String,
        lines: PdfLineSource,
    ): List<ReaderBlock> =
        try {
            blocksOf(pdfPoems(lines.pages(bytes)), baseUri, chapterTitle)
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
        // A lecture also numbers its later sections "10", "11". Those pages are poems only when
        // the anchors actually open poems; otherwise the lecture parser has to see the page.
        if (numbered.isNotEmpty()) {
            val poems = chinesePoems(document)
            if (poems.isNotEmpty()) return blocksOf(poems, baseUri, chapterTitle)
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
            else -> poems.firstOrNull { poem ->
                val chapter = letters(chapterTitle)
                chapter == letters(poem.title) ||
                    chapter == letters(poem.title + (poem.subtitle ?: ""))
            } ?: poems.first()
        }
        return poem.blocks()
    }

    private data class VerseLine(val text: String, val indent: Int = 0)

    private data class Poem(
        val title: String,
        val lines: List<VerseLine>,
        val footnotes: List<String>,
        val subtitle: String? = null,
    ) {
        fun blocks(): List<ReaderBlock> {
            val blocks = mutableListOf<ReaderBlock>()
            fun add(kind: Kind, text: String, indent: Int = 0) {
                blocks += ReaderBlock(
                    index = blocks.size,
                    kind = kind,
                    text = text,
                    section = null,
                    indent = indent,
                )
            }
            add(Kind.CHAPTER_TITLE, title)
            if (!subtitle.isNullOrEmpty()) add(Kind.SUBTITLE, subtitle)
            var previousBlank = false
            for ((i, raw) in lines.withIndex()) {
                val shown = tidy(raw.text)
                if (shown.isEmpty()) {
                    val next = lines.drop(i + 1).firstOrNull { tidy(it.text).isNotEmpty() }
                    if (next != null && isDate(tidy(next.text))) continue
                    if (!previousBlank && blocks.last().kind != Kind.CHAPTER_TITLE &&
                        blocks.last().kind != Kind.SUBTITLE
                    ) {
                        add(Kind.STANZA_BREAK, "")
                    }
                    previousBlank = true
                    continue
                }
                previousBlank = false
                val followsDate = blocks.lastOrNull()?.kind == Kind.COLOPHON
                val kind = when {
                    isDate(shown) -> Kind.COLOPHON
                    followsDate && raw.indent > 0 && shown.length <= 48 -> Kind.COLOPHON
                    isSubtitle(shown) && blocks.none { it.kind == Kind.VERSE } -> Kind.SUBTITLE
                    shown.startsWith("Note") || shown.startsWith("*") -> Kind.FOOTNOTE
                    else -> Kind.VERSE
                }
                add(kind, shown, indent = if (kind == Kind.VERSE || kind == Kind.COLOPHON) raw.indent else 0)
            }
            footnotes.forEach { add(Kind.FOOTNOTE, tidy(it)) }
            return blocks
        }
    }

    private fun pdfPoems(pages: List<List<PdfTextLine>>): List<Poem> {
        val poems = mutableListOf<PoemBuilder>()
        var notes: PoemBuilder? = null
        for (page in pages) {
            if (page.any { DOTS.containsMatchIn(it.text) }) continue
            val body = withoutFooter(page)
            if (body.isEmpty()) continue
            val first = tidy(body.first().text)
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
        private val lines = mutableListOf<VerseLine>()
        private var subtitle: String? = null
        fun append(body: List<PdfTextLine>, skip: Int) {
            var rest = body.drop(skip)
            if (subtitle == null && rest.isNotEmpty() && isSubtitle(tidy(rest.first().text))) {
                subtitle = tidy(rest.first().text)
                rest = rest.drop(1)
            }
            val left = rest.filter { indentOfPdf(it, 0f) == 0 }.minOfOrNull { it.x } ?: 0f
            var previous: PdfTextLine? = null
            for (line in rest) {
                if (previous != null && line.y - previous.y > STANZA_GAP) lines += VerseLine("")
                lines += VerseLine(line.text, indentOfPdf(line, left))
                previous = line
            }
        }
        fun build(): Poem = Poem(title, joinHyphens(lines), emptyList(), subtitle)
    }

    private fun withoutFooter(page: List<PdfTextLine>): List<PdfTextLine> {
        val lowest = page.maxOfOrNull { it.y } ?: return page
        return page.filterNot { line ->
            line.y >= lowest - FOOTER_BAND && line.text.trim().all { it.isDigit() }
        }
    }

    private fun titleOf(body: List<PdfTextLine>): String? {
        if (body.size < 2) return null
        val firstGap = body[1].y - body[0].y
        if (firstGap > TITLE_GAP) return tidy(body[0].text)
        if (isSubtitle(tidy(body[1].text))) return tidy(body[0].text)
        if (body.size > 2) {
            val after = if (body.size > 3 && isSubtitle(tidy(body[2].text))) 3 else 2
            if (after < body.size) {
                val closeGap = body[after].y - body[after - 1].y
                if (closeGap > TITLE_GAP && firstGap < TITLE_GAP) {
                    return tidy(body[0].text + " " + body[1].text)
                }
            }
        }
        return null
    }

    private fun titleLines(body: List<PdfTextLine>): Int {
        if (body.size < 2) return 1
        val firstGap = body[1].y - body[0].y
        return when {
            firstGap > TITLE_GAP -> 1
            isSubtitle(tidy(body[1].text)) -> 1
            else -> 2
        }
    }

    private fun isCover(title: String): Boolean {
        val name = letters(title)
        return name.startsWith("hongyin") || name == "thegrandverses"
    }

    private fun englishPoems(document: Document): List<Poem> {
        val footnotes = document.select("[id^=ftn], [id^=_ftn]").mapNotNull { note ->
            val text = tidy(note.text())
            text.takeIf { it.isNotEmpty() }?.let { noteKey(note.id()) to it }
        }.toMap()
        val poems = mutableListOf<Draft>()
        for (paragraph in document.select("p")) {
            if (inFootnote(paragraph)) continue
            val raw = paragraph.wholeText()
            val text = tidy(raw)
            if (paragraph.className().contains("PoemTitle")) {
                if (text.isNotEmpty()) poems += Draft(text)
            }
            val poem = poems.lastOrNull() ?: continue
            val refs = paragraph.select("a[href^=#_ftn], a[href^=#ftn]").map {
                noteKey(it.attr("href").removePrefix("#"))
            }
            poem.notes += refs
            if (paragraph.className().contains("PoemTitle")) continue
            if (poem.subtitle == null && poem.lines.isEmpty() && isSubtitle(text)) {
                poem.subtitle = text
                continue
            }
            if (text.isEmpty()) poem.lines += VerseLine("") else poem.lines += VerseLine(text, indentOfHtml(raw))
        }
        return poems.map { draft ->
            val notes = draft.notes.mapNotNull { footnotes[it] }.distinct()
            Poem(draft.title, draft.lines, notes, draft.subtitle)
        }
    }

    private class Draft(val title: String) {
        val lines = mutableListOf<VerseLine>()
        val notes = mutableListOf<String>()
        var subtitle: String? = null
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
            val title = tidy(cell.select("font[size=4]").first()?.text().orEmpty())
            if (title.isEmpty()) continue
            val segments = segmentsOf(cell)
            val body = mutableListOf<VerseLine>()
            var removedTitle = false
            for (segment in segments) {
                val text = tidy(segment)
                if (text.isEmpty()) {
                    body += VerseLine("")
                    continue
                }
                if (!removedTitle && (text == title || text.startsWith(title))) {
                    removedTitle = true
                    val rest = text.removePrefix(title).trim()
                    if (rest.isNotEmpty()) body += VerseLine(rest)
                    continue
                }
                body += VerseLine(text)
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

    private fun joinHyphens(lines: List<VerseLine>): List<VerseLine> {
        val joined = mutableListOf<VerseLine>()
        for (line in lines) {
            val previous = joined.lastOrNull()
            val next = line.text.trimStart()
            if (previous != null && previous.text.endsWith("-") && next.firstOrNull()?.isLowerCase() == true) {
                joined[joined.lastIndex] = previous.copy(text = previous.text.dropLast(1) + next)
            } else {
                joined += line
            }
        }
        return joined
    }

    /**
     * Collapses the spacing that extraction added, and closes the gap PDF glyph positions leave
     * before punctuation. The words and the punctuation themselves stay as the page has them.
     * A full-width space inside a Chinese line is kept.
     */
    private fun tidy(text: String): String {
        val ascii = buildString(text.length) {
            text.forEach { ch ->
                append(
                    when (ch) {
                        '\u00A0', '\n', '\r', '\t' -> ' '
                        else -> ch
                    },
                )
            }
        }
        return ascii
            .replace(Regex(" {2,}"), " ")
            .replace(Regex(" +([,.;:!?])"), "$1")
            .replace(Regex(" ([’'])"), "$1")
            .replace(Regex("(\\p{L}) +-(\\p{L})"), "$1-$2")
            .trim()
    }

    private fun indentOfHtml(raw: String): Int {
        var n = 0
        for (ch in raw) {
            when (ch) {
                ' ', '\u00A0' -> n++
                '\t' -> n += 4
                '\n', '\r' -> continue
                else -> break
            }
        }
        return when {
            n >= 4 -> 2
            n >= 1 -> 1
            else -> 0
        }
    }

    private fun indentOfPdf(line: PdfTextLine, left: Float): Int {
        if (line.text.startsWith(" ") || line.text.startsWith("\u00A0") || line.text.startsWith("\t")) {
            val deeper = line.text.takeWhile { it == ' ' || it == '\u00A0' || it == '\t' }.length
            return if (deeper >= 4) 2 else 1
        }
        if (left > 0f && line.x - left > INDENT_X) {
            return if (line.x - left > INDENT_X * 2) 2 else 1
        }
        return 0
    }

    private fun isSubtitle(line: String): Boolean =
        line.length in 3..40 && line.startsWith("(") && line.endsWith(")")

    private fun letters(text: String) = buildString {
        text.forEach { if (it.isLetterOrDigit()) append(it.lowercaseChar()) }
    }

    private fun isDate(line: String): Boolean {
        val text = line.trim()
        if (MONTH.containsMatchIn(text)) return true
        if (REVISED.containsMatchIn(text)) return true
        if (text.length <= 40 && YEAR.containsMatchIn(text) &&
            (MONTH_ANYWHERE.containsMatchIn(text) || text.contains("New Year", ignoreCase = true))
        ) {
            return true
        }
        return text.length <= 40 && text.contains('年') && (text.contains('月') || text.contains('日'))
    }

    private fun titleBlock(title: String) =
        ReaderBlock(index = 0, kind = Kind.CHAPTER_TITLE, text = title, section = null)

    private val ANCHOR = Regex("\\d{2,}")
    private val DOTS = Regex("(?:\\.\\s+){3,}")
    private val MONTH = Regex(
        "^(January|February|March|April|May|June|July|August|September|October|November|December|Spring|Summer|Autumn|Fall|Winter)\\b",
    )
    private val MONTH_ANYWHERE = Regex(
        "\\b(January|February|March|April|May|June|July|August|September|October|November|December|Spring|Summer|Autumn|Fall|Winter)\\b",
    )
    private val YEAR = Regex("\\b(19|20)\\d{2}\\b")
    private val REVISED = Regex("^Revised\\b", RegexOption.IGNORE_CASE)
    private const val BREAK = "\u0001"
    private const val TITLE_GAP = 26f
    private const val STANZA_GAP = 26f
    private const val FOOTER_BAND = 30f
    private const val MAX_TEXT_ON_A_SCAN = 80
    private const val INDENT_X = 8f
}
