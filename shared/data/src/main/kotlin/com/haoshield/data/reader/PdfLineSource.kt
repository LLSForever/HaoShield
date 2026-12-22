package com.haoshield.data.reader

/** One line of text from a PDF, with its distance down the page and in from the left. */
data class PdfTextLine(val y: Float, val text: String, val x: Float = 0f)

/**
 * Reads a PDF into lines. The phone and the JVM tests use different readers: Apache PDFBox
 * needs desktop Java classes the phone does not have, and the phone uses the Android build
 * of the same library.
 */
fun interface PdfLineSource {
    fun pages(bytes: ByteArray): List<List<PdfTextLine>>
}
