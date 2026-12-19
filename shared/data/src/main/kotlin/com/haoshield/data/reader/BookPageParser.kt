package com.haoshield.data.reader

import com.haoshield.domain.reader.ReaderBlock
import com.haoshield.domain.reader.ReaderBlock.Kind
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor
import java.io.ByteArrayInputStream
import javax.inject.Inject

/**
 * Turns one lecture page from falundafa.org into the reader's blocks.
 *
 * The pages are old hand-made HTML: the English text sits in one table cell broken by `<br>`,
 * with each section title in bold; the Chinese pages set paragraphs off with a two-character
 * full-width indent and leave section titles unindented. So rather than trust any one tag, the
 * parser walks the page in order, breaks it into lines at every block element and line break,
 * and then decides what each line is.
 *
 * The words are kept exactly as the page has them. What is dropped is the page's furniture:
 * scripts, images (the navigation arrows and size buttons are images), and any site banner
 * before the chapter's own title.
 */
class BookPageParser @Inject constructor(
    private val pdfLines: PdfLineSource,
) {

    /**
     * @param bytes the page as downloaded; its own `<meta charset>` decides the encoding, since
     *   the Chinese pages are not all UTF-8.
     * @param chapterTitle the chapter's name from the contents, used to find where the chapter
     *   itself begins.
     */
    fun parse(bytes: ByteArray, baseUri: String, chapterTitle: String): List<ReaderBlock> {
        if (ReaderDocuments.isPdf(bytes)) return PoemPages.fromPdf(bytes, baseUri, chapterTitle, pdfLines)
        val source = baseUri.substringBefore('#')
        val document = Jsoup.parse(ByteArrayInputStream(bytes), null, source)
        PoemPages.fromHtml(document, baseUri, chapterTitle)?.let { return it }
        return parse(document.body(), chapterTitle)
    }

    fun parse(html: String, chapterTitle: String): List<ReaderBlock> =
        parse(Jsoup.parse(html).body(), chapterTitle)

    private fun parse(body: Element, chapterTitle: String): List<ReaderBlock> {
        body.select(FURNITURE).remove()
        val lines = LineCollector().also { NodeTraversor.traverse(it, body) }.finish()
        return classify(lines, chapterTitle)
    }

    /** One run of text between block boundaries, before it is known what it is. */
    private data class Line(val text: String, val allBold: Boolean, val anchor: String?)

    private class LineCollector : NodeVisitor {
        private val lines = mutableListOf<Line>()
        private val text = StringBuilder()
        private var sawPlain = false
        private var sawBold = false
        private var pendingAnchor: String? = null

        override fun head(node: Node, depth: Int) {
            when (node) {
                is TextNode -> {
                    val raw = collapse(node.wholeText)
                    if (raw.isEmpty()) return
                    text.append(raw)
                    if (raw.isNotBlank()) {
                        if (isBold(node)) sawBold = true else sawPlain = true
                    }
                }
                is Element -> {
                    anchorOf(node)?.let { pendingAnchor = it }
                    if (node.normalName() in BLOCK_TAGS) flush()
                }
            }
        }

        override fun tail(node: Node, depth: Int) {
            if (node is Element && node.normalName() in BLOCK_TAGS) flush()
        }

        private fun flush() {
            val line = trimEdges(text.toString())
            if (line.isNotEmpty()) {
                lines += Line(line, allBold = sawBold && !sawPlain, anchor = pendingAnchor)
                pendingAnchor = null
            }
            text.setLength(0)
            sawBold = false
            sawPlain = false
        }

        fun finish(): List<Line> {
            flush()
            return lines
        }

        private fun anchorOf(element: Element): String? {
            val candidate = element.attr("name").ifEmpty { element.id() }
            return candidate.takeIf { SECTION_ANCHOR.matches(it) }
        }

        private fun isBold(node: Node): Boolean {
            var parent = node.parentNode()
            while (parent is Element && parent.normalName() != "body") {
                if (parent.normalName() in BOLD_TAGS) return true
                if (parent.attr("style").contains(BOLD_STYLE)) return true
                parent = parent.parentNode()
            }
            return false
        }
    }

    private fun classify(lines: List<Line>, chapterTitle: String): List<ReaderBlock> {
        val start = lines.indexOfFirst { sameWords(it.text, chapterTitle) }
        val content = when {
            start >= 0 -> lines.drop(start)
            else -> lines.dropWhile { SITE_BANNER.matches(it.text) }
        }
        val pageHasAnchors = content.any { it.anchor != null }
        // Chinese pages mark paragraphs with a full-width indent; a short unindented line among
        // them is a section title.
        val longLines = content.filter { it.text.length > LONG_LINE }
        val indentedPage = longLines.isNotEmpty() &&
            longLines.count { it.text.startsWith(FULL_WIDTH_SPACE) } * 10 >= longLines.size * 6

        val blocks = mutableListOf<ReaderBlock>()
        var section: String? = null
        var nextSequential = 1
        content.forEachIndexed { i, line ->
            val isTitle = i == 0 && start >= 0
            val isHeading = !isTitle && looksLikeHeading(line, indentedPage)
            var startsSection = false
            if (isHeading) {
                val anchor = when {
                    line.anchor != null -> line.anchor
                    !pageHasAnchors && !line.text.endsWith(':') && !line.text.endsWith('：') ->
                        (nextSequential++).toString()
                    else -> null
                }
                if (anchor != null) {
                    section = anchor
                    startsSection = true
                }
            } else if (line.anchor != null && !isTitle) {
                // An anchor on a plain paragraph still marks where its section begins.
                section = line.anchor
            }
            blocks += ReaderBlock(
                index = blocks.size,
                kind = when {
                    isTitle -> Kind.CHAPTER_TITLE
                    isHeading -> Kind.HEADING
                    else -> Kind.PARAGRAPH
                },
                text = line.text,
                section = if (isTitle) null else section,
                startsSection = startsSection,
            )
        }
        return withSignOffAsText(blocks)
    }

    /**
     * A heading introduces the words after it, so short lines after the last paragraph are not
     * headings. On the Chinese article pages of Essentials for Further Advancement the author and
     * the date close each article as short unindented lines, which would otherwise read as
     * sections.
     */
    private fun withSignOffAsText(blocks: List<ReaderBlock>): List<ReaderBlock> {
        val lastParagraph = blocks.indexOfLast { it.kind == Kind.PARAGRAPH }
        if (lastParagraph < 0) return blocks
        val section = blocks[lastParagraph].section
        return blocks.mapIndexed { i, block ->
            if (i > lastParagraph && block.kind == Kind.HEADING) {
                block.copy(kind = Kind.PARAGRAPH, section = section, startsSection = false)
            } else {
                block
            }
        }
    }

    private fun looksLikeHeading(line: Line, indentedPage: Boolean): Boolean {
        if (line.text.length > MAX_HEADING) return false
        if (line.allBold) return true
        if (line.anchor != null && line.text.length <= SHORT_HEADING) return true
        return indentedPage &&
            !line.text.startsWith(FULL_WIDTH_SPACE) &&
            line.text.length <= SHORT_HEADING &&
            line.text.last() !in SENTENCE_ENDS
    }

    private fun sameWords(a: String, b: String): Boolean = letters(a) == letters(b)

    private fun letters(s: String) = buildString {
        s.forEach { if (it.isLetterOrDigit()) append(it.lowercaseChar()) }
    }

    private companion object {
        const val FURNITURE = "script, style, noscript, img, input, button, select, form, iframe, object, embed"

        val BLOCK_TAGS = setOf(
            "p", "div", "br", "hr", "table", "tbody", "thead", "tr", "td", "th", "ul", "ol", "li",
            "dl", "dt", "dd", "blockquote", "center", "pre", "section", "article",
            "h1", "h2", "h3", "h4", "h5", "h6",
        )
        val BOLD_TAGS = setOf("b", "strong", "h1", "h2", "h3", "h4", "h5", "h6")
        val BOLD_STYLE = Regex("font-weight\\s*:\\s*(bold|[6-9]00)", RegexOption.IGNORE_CASE)
        val SECTION_ANCHOR = Regex("\\d{1,3}")
        val SITE_BANNER = Regex("(www\\.)?falundafa\\.org", RegexOption.IGNORE_CASE)

        const val FULL_WIDTH_SPACE = '　'
        const val MAX_HEADING = 120
        const val SHORT_HEADING = 40
        const val LONG_LINE = 20
        val SENTENCE_ENDS = setOf('。', '！', '？', '：', '”', '」', '…', '；', '，', '.', '!', '?', ',', ';')

        /** HTML whitespace collapses to one space; the full-width indent is kept as written. */
        fun collapse(raw: String): String = raw.replace(Regex("[ \\t\\r\\n\\u00A0]+"), " ")

        /** Trims ordinary spaces from both ends but keeps a leading full-width indent. */
        fun trimEdges(line: String): String =
            line.trimStart(' ').trimEnd { it == ' ' || it == FULL_WIDTH_SPACE }
    }
}
