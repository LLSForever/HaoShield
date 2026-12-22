package com.haoshield.data.reader

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition

/**
 * PDF lines for the JVM tests. Not used on the phone: this library refers to `java.awt`,
 * which Android does not ship, and loading it stops the app.
 */
class PdfBoxLineSource : PdfLineSource {
    override fun pages(bytes: ByteArray): List<List<PdfTextLine>> {
        val stripper = LineStripper()
        PDDocument.load(bytes).use { document -> stripper.getText(document) }
        return stripper.pages
    }

    private class LineStripper : PDFTextStripper() {
        val pages = mutableListOf<List<PdfTextLine>>()
        private val current = mutableListOf<PdfTextLine>()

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
            val x = textPositions[0].xDirAdj
            val last = current.lastOrNull()
            if (last != null && kotlin.math.abs(last.y - y) < 1.5f) {
                current[current.lastIndex] = last.copy(text = last.text + text)
            } else {
                current += PdfTextLine(y, text, x)
            }
        }
    }
}
