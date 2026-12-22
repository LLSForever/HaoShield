package com.haoshield.data.reader

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PDF lines on the phone. The Android build of PDFBox draws with the phone's own graphics,
 * and does not ask for the desktop Java classes that stop the app when Hong Yin is opened.
 */
@Singleton
class AndroidPdfLineSource @Inject constructor(
    @ApplicationContext context: Context,
) : PdfLineSource {

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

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
