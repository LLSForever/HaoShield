package com.haoshield.data.reader

import com.haoshield.domain.reader.FalunDafaBooks
import com.haoshield.domain.reader.HongYinBooks
import com.haoshield.domain.reader.ReaderBlock.Kind
import com.haoshield.domain.reader.ReaderLibrary
import com.haoshield.domain.reader.sections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pages here imitate the site's markup with made-up words. The book's own text never goes
 * in the repository, not even as a test fixture.
 */
class BookPageParserTest {

    private val parser = BookPageParser(PdfBoxLineSource())

    private val englishStyle = """
        <html><head><title>BOOK-The First Talk</title><script>var x = 1;</script></head>
        <body>
        <p>Falundafa.org</p>
        <table><tr><td><a href="zfl.html"><img src="up.gif"></a><img src="smallA.gif"><img src="bigA.gif"></td></tr>
        <tr><td><b>The First Talk</b></td></tr>
        <tr><td>
          <a name="1"></a><b>Rivers and Mills</b><br>
          The first paragraph talks about the river, and goes on for a while<a href="#Note">*</a>.<br>
          A second paragraph, about&nbsp;grain carts.<br>
          <br><br>
          <a name="2"></a><b>Winter</b><br>
          The wheel freezes in winter.<br>
          <b>Footnotes:</b><br>
          * A note about the river.<br>
        </td></tr></table>
        <a href="zfl_2018_0.html"><img src="left.gif"></a>
        </body></html>
    """.trimIndent()

    @Test
    fun `English page becomes title, headings and paragraphs`() {
        val blocks = parser.parse(englishStyle, chapterTitle = "The First Talk")
        assertEquals(Kind.CHAPTER_TITLE, blocks.first().kind)
        assertEquals("The First Talk", blocks.first().text)
        assertEquals(
            listOf("Rivers and Mills", "Winter"),
            blocks.sections().map { it.title },
        )
        assertEquals(listOf("1", "2"), blocks.sections().map { it.anchor })
        val paragraphs = blocks.filter { it.kind == Kind.PARAGRAPH }.map { it.text }
        assertEquals(
            "The first paragraph talks about the river, and goes on for a while*.",
            paragraphs.first(),
        )
        assertTrue("A second paragraph, about grain carts." in paragraphs)
    }

    @Test
    fun `site banner, scripts and image furniture are left out`() {
        val texts = parser.parse(englishStyle, chapterTitle = "The First Talk").map { it.text }
        assertFalse(texts.any { "Falundafa.org" in it })
        assertFalse(texts.any { "var x" in it })
    }

    @Test
    fun `paragraphs carry the section they sit in`() {
        val blocks = parser.parse(englishStyle, chapterTitle = "The First Talk")
        val freezes = blocks.first { it.text.startsWith("The wheel freezes") }
        assertEquals("2", freezes.section)
        val footnoteLabel = blocks.first { it.text == "Footnotes:" }
        assertFalse(footnoteLabel.startsSection)
    }

    @Test
    fun `Chinese page without anchors numbers its sections in order`() {
        val chinese = """
            <html><head><meta http-equiv="Content-Type" content="text/html; charset=gb2312"></head>
            <body>
            <p><b>第一讲</b></p>
            <p>山中小庙</p>
            <p>　　山中有一座小庙，庙里住着一位老人，每天早上他都要扫地，然后坐在门口看着远处的山。</p>
            <p>　　第二段也很长，讲的是下雪以后村子里的事情，孩子们在池塘上滑冰，大人们围着火炉。</p>
            <p>冬天</p>
            <p>　　冬天水车冻住了，村里的人都在等春天，等河水重新流动起来，磨坊又可以开工了。</p>
            </body></html>
        """.trimIndent()
        val bytes = chinese.toByteArray(charset("GB2312"))
        val blocks = parser.parse(bytes, "https://gb.falundafa.org/chigb/zfl_1.htm", "第一讲")
        assertEquals("第一讲", blocks.first().text)
        assertEquals(listOf("山中小庙" to "1", "冬天" to "2"), blocks.sections().map { it.title to it.anchor })
        val first = blocks.first { it.kind == Kind.PARAGRAPH }
        assertTrue("the full-width indent is kept", first.text.startsWith("　　山中"))
    }

    @Test
    fun `short article page keeps its title and sign-off, with no sections`() {
        val article = """
            <html><head><title>BOOK</title></head>
            <body>
            <ul><li>Falundafa.org</li></ul>
            <p><b>Millers’ Habits</b></p>
            <p>The first paragraph is about how millers start their day, and it runs on a while.</p>
            <p>The second paragraph is about how they end it, and it also runs on a while.</p>
            <hr>
            <p>A. Writer</p>
            <p>April 15, 1996</p>
            <hr>
            <a href="jjyz.htm"><img src="up.gif"></a><a href="jjyz32.htm"><img src="right.gif"></a>
            </body></html>
        """.trimIndent()
        // The contents spell the apostrophe plainly; only the letters have to agree.
        val blocks = parser.parse(article, chapterTitle = "Millers' Habits")
        assertEquals(Kind.CHAPTER_TITLE, blocks.first().kind)
        assertEquals("Millers’ Habits", blocks.first().text)
        assertTrue(blocks.sections().isEmpty())
        assertEquals("April 15, 1996", blocks.last().text)
        assertFalse(blocks.any { "Falundafa.org" in it.text })
    }

    @Test
    fun `Chinese article's author and date are not read as sections`() {
        val chinese = """
            <html><body>
            <p>磨坊</p>
            <p>　　第一段很长，讲的是磨坊早上开门的事情，工人们一个一个走进来，把麦子倒进石磨。</p>
            <p>小结</p>
            <p>　　第二段也很长，讲的是傍晚关门以后的事情，河水还在流，水车慢慢地停下来了。</p>
            <p>某作者</p>
            <p>一九九六年四月十五日</p>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(chinese, chapterTitle = "磨坊")
        assertEquals(listOf("小结"), blocks.sections().map { it.title })
        val signOff = blocks.takeLast(2)
        assertTrue(signOff.all { it.kind == Kind.PARAGRAPH && !it.startsSection })
        assertEquals("1", signOff.last().section)
    }

    @Test
    fun `a poem page keeps the title, the lines, the break and the date`() {
        val html = """
            <html><body>
            <p class="PoemTitle"><b>First Verse</b></p>
            <p>The opening line of the poem.</p>
            <p>Its second line, still in the stanza.</p>
            <p>&nbsp;</p>
            <p>A second stanza begins.</p>
            <p>March 6, 1996</p>
            <p class="PoemTitle"><b>Second Verse</b><a href="#_ftn1"><span>[1]</span></a></p>
            <p>Only one line here.</p>
            <div id="ftn1"><p class="MsoFootnoteText">[1] A note on the second verse.</p></div>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(html.toByteArray(), "https://en.falundafa.org/eng/book.htm#1", "First Verse")
        assertEquals(Kind.CHAPTER_TITLE, blocks.first().kind)
        assertEquals("First Verse", blocks.first().text)
        assertEquals(listOf("The opening line of the poem.", "Its second line, still in the stanza."), verses(blocks).take(2))
        assertTrue(blocks.any { it.kind == Kind.STANZA_BREAK })
        assertEquals("March 6, 1996", blocks.last { it.kind == Kind.COLOPHON }.text)
        assertTrue(blocks.none { it.text.startsWith(" ") })
        assertTrue(blocks.none { it.text == "Second Verse" })

        val second = parser.parse(html.toByteArray(), "https://en.falundafa.org/eng/book.htm#2", "Second Verse")
        assertEquals("Second Verse[1]", second.first().text)
        assertEquals("Only one line here.", verses(second).single())
        assertEquals("[1] A note on the second verse.", second.last().text)
        assertEquals(Kind.FOOTNOTE, second.last().kind)
    }

    @Test
    fun `Chinese poems are taken one anchor at a time`() {
        val html = """
            <html><body>
            <hr>
            <table><tr><td>
              <b><font size="4">第一首<a name="01"></a></font></b><br>
              <br>
              第一行<br>
              第二行<br>
              <br>
              一九九六年三月六日
            </td></tr></table>
            <hr>
            <table><tr><td>
              <b><font size="4"><a name="02">第二首</a></font></b><br>
              另一行
            </td></tr></table>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(html.toByteArray(), "https://gb.falundafa.org/chigb/book.htm#2", "第二首")
        assertEquals("第二首", blocks.first().text)
        assertEquals(listOf("另一行"), verses(blocks))
        assertTrue(blocks.none { it.text.contains("第一") })
    }

    @Test
    fun `a scanned page keeps its pictures and drops the arrow buttons`() {
        val html = """
            <html><body>
            <a href="up.htm"><img src="up.gif"></a>
            <a href="next.htm"><img src="right.gif"></a>
            <p align="center"><img src="images/page_001.png"></p>
            <p align="center"><img src="images/page_002.png"></p>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(
            html.toByteArray(),
            "https://gb.falundafa.org/chigb/hy4/hy4-001.htm",
            "1",
        )
        assertEquals(listOf(Kind.PICTURE, Kind.PICTURE), blocks.map { it.kind })
        assertEquals(
            listOf(
                "https://gb.falundafa.org/chigb/hy4/images/page_001.png",
                "https://gb.falundafa.org/chigb/hy4/images/page_002.png",
            ),
            blocks.map { it.text },
        )
    }

    @Test
    fun `a made PDF yields one poem per title, and the fragment picks which`() {
        val bytes = twoPoemPdf()
        val first = parser.parse(bytes, "https://en.falundafa.org/eng/pdf/sample.pdf#1", "First Poem")
        assertEquals("First Poem", first.first().text)
        assertEquals(Kind.CHAPTER_TITLE, first.first().kind)
        assertTrue(verses(first).any { it == "A made up opening line." })
        assertEquals("June 1, 2000", first.last { it.kind == Kind.COLOPHON }.text)
        assertTrue(first.none { it.text == "Second Poem" })

        val second = parser.parse(bytes, "https://en.falundafa.org/eng/pdf/sample.pdf#2", "Second Poem")
        assertEquals("Second Poem", second.first().text)
        assertTrue(verses(second).any { it == "Another made up line." })
        assertTrue(second.none { it.text == "First Poem" })
    }

    @Test
    fun `the published Hong Yin files open on the poem their contents name`() {
        // These files are the site's own, used when this machine has them. CI does not.
        val checks = listOf(
            "/tmp/hy/hy1.pdf" to HongYinBooks.HongYin1English,
            "/tmp/hy/pages/en-hy4.htm" to HongYinBooks.HongYin4English,
            "/tmp/hy/pages/gb-hy1.htm" to HongYinBooks.HongYin1Chinese,
        )
        checks.forEach { (path, edition) ->
            val file = java.io.File(path)
            if (!file.isFile) return@forEach
            val chapter = edition.chapters.first()
            val blocks = parser.parse(file.readBytes(), chapter.url, chapter.title)
            assertEquals(chapter.url, chapter.title, blocks.first().text)
            assertEquals(Kind.CHAPTER_TITLE, blocks.first().kind)
            assertTrue(blocks.none { it.text == edition.chapters[1].title })
            assertTrue(verses(blocks).none { it.startsWith(" ") || it.startsWith("\u00A0") })
            assertTrue(verses(blocks).none { SPACE_BEFORE_PUNCTUATION.containsMatchIn(it) })
        }
    }

    @Test
    fun `Hong Yin HTML keeps wrapped lines, couplet indent, subtitle, stanza and date`() {
        val html = """
            <html><body>
            <p class="PoemTitle"><b>A Couplet by the
                River</b></p>
            <p>(in couplet form)</p>
            <p>The mill wheel turns beside the
                quiet bank</p>
            <p>&nbsp;&nbsp;and the water answers it</p>
            <p>A second couplet opens here</p>
            <p>&nbsp;&nbsp;&nbsp;&nbsp;still in the same stanza</p>
            <p>&nbsp;</p>
            <p>After the pause the river widens</p>
            <p>Summer of 2013</p>
            <p class="PoemTitle"><b>Another Verse</b></p>
            <p>Only one line here.</p>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(html.toByteArray(), "https://en.falundafa.org/eng/book.htm#1", "A Couplet by the River")
        assertEquals("A Couplet by the River", blocks.first().text)
        assertEquals(Kind.SUBTITLE, blocks[1].kind)
        assertEquals("(in couplet form)", blocks[1].text)
        val verse = blocks.filter { it.kind == Kind.VERSE }
        assertEquals("The mill wheel turns beside the quiet bank", verse[0].text)
        assertEquals(0, verse[0].indent)
        assertEquals("and the water answers it", verse[1].text)
        assertEquals(1, verse[1].indent)
        assertEquals("still in the same stanza", verse[3].text)
        assertEquals(2, verse[3].indent)
        assertTrue(blocks.any { it.kind == Kind.STANZA_BREAK })
        assertEquals("Summer of 2013", blocks.last { it.kind == Kind.COLOPHON }.text)
        assertTrue(verse.none { it.text.startsWith(" ") })
        assertTrue(blocks.none { it.text == "Another Verse" })
    }

    @Test
    fun `a Chinese poem keeps the full-width pause inside the line`() {
        val html = """
            <html><body>
            <table><tr><td>
              <b><font size="4">問答<a name="01"></a></font></b><br>
              <br>
              何為人　情意滿身<br>
              何為仙　心無牽掛<br>
              <br>
              一九九五年十一月十日
            </td></tr></table>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(html.toByteArray(), "https://gb.falundafa.org/chigb/book.htm#1", "問答")
        assertEquals(listOf("何為人　情意滿身", "何為仙　心無牽掛"), verses(blocks))
        assertEquals("一九九五年十一月十日", blocks.last { it.kind == Kind.COLOPHON }.text)
    }

    @Test
    fun `a PDF poem closes extraction spaces and keeps the couplet indent`() {
        val bytes = coupletPdf()
        val blocks = parser.parse(bytes, "https://en.falundafa.org/eng/pdf/sample.pdf#1", "問答 English")
        assertEquals("The Difference Between Asking and Answering", blocks.first().text)
        val verse = blocks.filter { it.kind == Kind.VERSE }
        assertEquals("What is a miller?", verse[0].text)
        assertEquals(0, verse[0].indent)
        assertEquals("Full is he of flour and grain.", verse[1].text)
        assertEquals(1, verse[1].indent)
        assertTrue(verse.none { it.text.startsWith(" ") })
        assertTrue(verse.none { SPACE_BEFORE_PUNCTUATION.containsMatchIn(it.text) })
        assertEquals("November 10, 1995", blocks.last { it.kind == Kind.COLOPHON }.text)
        assertTrue(blocks.none { it.kind == Kind.STANZA_BREAK && it.index == blocks.lastIndex - 1 })
    }

    private fun verses(blocks: List<com.haoshield.domain.reader.ReaderBlock>) =
        blocks.filter { it.kind == Kind.VERSE }.map { it.text }

    private val SPACE_BEFORE_PUNCTUATION = Regex("\\s+[,.;:!?]")

    private fun twoPoemPdf(): ByteArray {
        val document = org.apache.pdfbox.pdmodel.PDDocument()
        fun page(title: String, line: String, date: String) {
            val pdfPage = org.apache.pdfbox.pdmodel.PDPage()
            document.addPage(pdfPage)
            val stream = org.apache.pdfbox.pdmodel.PDPageContentStream(document, pdfPage)
            stream.beginText()
            stream.setFont(org.apache.pdfbox.pdmodel.font.PDType1Font.TIMES_BOLD, 16f)
            stream.newLineAtOffset(72f, 700f)
            stream.showText(title)
            stream.setFont(org.apache.pdfbox.pdmodel.font.PDType1Font.TIMES_ROMAN, 12f)
            stream.newLineAtOffset(0f, -40f)
            stream.showText(line)
            stream.newLineAtOffset(20f, -40f)
            stream.showText(date)
            stream.endText()
            stream.close()
        }
        page("First Poem", "A made up opening line.", "June 1, 2000")
        page("Second Poem", "Another made up line.", "June 2, 2000")
        val out = java.io.ByteArrayOutputStream()
        document.save(out)
        document.close()
        return out.toByteArray()
    }

    private fun coupletPdf(): ByteArray {
        val document = org.apache.pdfbox.pdmodel.PDDocument()
        val pdfPage = org.apache.pdfbox.pdmodel.PDPage()
        document.addPage(pdfPage)
        val stream = org.apache.pdfbox.pdmodel.PDPageContentStream(document, pdfPage)
        stream.beginText()
        stream.setFont(org.apache.pdfbox.pdmodel.font.PDType1Font.TIMES_BOLD, 16f)
        stream.newLineAtOffset(72f, 700f)
        stream.showText("The Difference Between")
        stream.newLineAtOffset(0f, -22f)
        stream.showText("Asking and Answering")
        stream.setFont(org.apache.pdfbox.pdmodel.font.PDType1Font.TIMES_ROMAN, 12f)
        stream.newLineAtOffset(0f, -36f)
        stream.showText("What is a miller?")
        stream.newLineAtOffset(18f, -18f)
        stream.showText(" Full is he of flour and grain .")
        stream.newLineAtOffset(-18f, -40f)
        stream.showText("November 10, 1995")
        stream.endText()
        stream.close()
        val out = java.io.ByteArrayOutputStream()
        document.save(out)
        document.close()
        return out.toByteArray()
    }

    @Test
    fun `poems that share a file share one offline copy`() {
        val edition = HongYinBooks.HongYin1English
        val first = edition.chapters.first()
        val last = edition.chapters.last()
        assertEquals(ReaderDocuments.cacheId(edition, first), ReaderDocuments.cacheId(edition, last))
        assertTrue(ReaderDocuments.cacheId(edition, first).startsWith("doc_"))
        val lecture = FalunDafaBooks.ZhuanFalunEnglish.chapters.first()
        assertEquals(lecture.id, ReaderDocuments.cacheId(FalunDafaBooks.ZhuanFalunEnglish, lecture))
    }

    @Test
    fun `a lecture whose later section is numbered 10 still shows its paragraphs`() {
        // The Third Talk numbers a section "10". That used to be mistaken for a poem volume,
        // and a page already saved on the phone was read the same way, so the body went blank.
        val lecture = """
            <html><body>
            <p><b>The Third Talk</b></p>
            <p><a name="1"></a><b>A Section</b></p>
            <p>The first paragraph of the talk runs on for a while, as a lecture does.</p>
            <p><a name="10"></a><b>A Later Section</b></p>
            <p>The paragraph under the tenth section is still part of the talk.</p>
            </body></html>
        """.trimIndent()
        val blocks = parser.parse(lecture.toByteArray(), "https://en.falundafa.org/eng/zfl_2018_3.html", "The Third Talk")
        assertEquals(Kind.CHAPTER_TITLE, blocks.first().kind)
        assertTrue(blocks.any { it.kind == Kind.PARAGRAPH && it.text.startsWith("The first paragraph") })
        assertTrue(blocks.any { it.kind == Kind.PARAGRAPH && it.text.startsWith("The paragraph under the tenth") })
        assertEquals(listOf("A Section", "A Later Section"), blocks.sections().map { it.title })
    }

    @Test
    fun `every page on the shelf is on an allowed host`() {
        ReaderLibrary.editions.flatMap { it.chapters }.forEach {
            assertTrue(it.url, ReaderHosts.isAllowed(it.url))
        }
    }

    @Test
    fun `only the two book sites over https are reachable`() {
        assertTrue(ReaderHosts.isAllowed("https://en.falundafa.org/eng/zfl_2018_1.html"))
        assertTrue(ReaderHosts.isAllowed("https://gb.falundafa.org/chigb/zfl_1.htm"))
        assertFalse(ReaderHosts.isAllowed("http://en.falundafa.org/eng/zfl_2018_1.html"))
        assertFalse(ReaderHosts.isAllowed("https://example.com/eng/zfl_2018_1.html"))
        assertFalse(ReaderHosts.isAllowed("https://en.falundafa.org.example.com/x.html"))
        assertFalse(ReaderHosts.isAllowed("https://user@en.falundafa.org/x.html"))
        assertFalse(ReaderHosts.isAllowed("not a url"))
    }
}
