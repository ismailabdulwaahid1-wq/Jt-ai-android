package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.DocumentFileType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.nio.charset.Charset
import java.util.zip.ZipInputStream

data class ExtractedDocumentResult(
    val title: String,
    val fileType: DocumentFileType,
    val extractedText: String,
    val pageCount: Long,
    val previewBitmap: Bitmap? = null
)

object DocumentExtractor {

    private const val MAX_FILE_BYTES = 18L * 1024L * 1024L // 18MB validation limit
    private const val MAX_TEXT_CHARS = 180_000

    suspend fun extractFromUri(context: Context, uri: Uri): Result<ExtractedDocumentResult> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri).orEmpty().lowercase()
                var fileName = "Imported Material"
                var fileSize = -1L

                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }

                if (fileSize > MAX_FILE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("File exceeds 18 MB limit. Please upload a smaller document.")
                    )
                }

                val lowerName = fileName.lowercase()
                val title = fileName.substringBeforeLast('.').ifBlank { fileName }

                when {
                    mime.startsWith("image/") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                        lowerName.endsWith(".png") || lowerName.endsWith(".webp") -> {
                        val bitmap = decodeDownscaledBitmap(context, uri, 1440)
                            ?: return@withContext Result.failure(IllegalStateException("Could not decode image."))
                        Result.success(
                            ExtractedDocumentResult(
                                title = title,
                                fileType = DocumentFileType.IMAGE,
                                extractedText = "[Scanned note image attached: $fileName. Use 'Ask AI / Transcribe' to extract handwritten or printed text.]",
                                pageCount = 1L,
                                previewBitmap = bitmap
                            )
                        )
                    }

                    mime == "application/pdf" || lowerName.endsWith(".pdf") -> {
                        extractPdf(context, uri, title)
                    }

                    lowerName.endsWith(".docx") || mime.contains("wordprocessingml") -> {
                        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@withContext Result.failure(IllegalStateException("Cannot read DOCX file."))
                        val text = extractZipXmlText(bytes, entryPrefix = "word/document", exactName = "word/document.xml")
                        val pages = (text.length / 1800L).coerceAtLeast(1L)
                        Result.success(
                            ExtractedDocumentResult(
                                title = title,
                                fileType = DocumentFileType.DOCX,
                                extractedText = text.ifBlank { "No readable text found in Word document." }.take(MAX_TEXT_CHARS),
                                pageCount = pages
                            )
                        )
                    }

                    lowerName.endsWith(".pptx") || mime.contains("presentationml") -> {
                        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@withContext Result.failure(IllegalStateException("Cannot read PPTX file."))
                        val text = extractPptxSlides(bytes)
                        val slideCount = Regex("--- Slide \\d+ ---").findAll(text).count().toLong().coerceAtLeast(1L)
                        Result.success(
                            ExtractedDocumentResult(
                                title = title,
                                fileType = DocumentFileType.PPTX,
                                extractedText = text.ifBlank { "No readable slide text found in PowerPoint." }.take(MAX_TEXT_CHARS),
                                pageCount = slideCount
                            )
                        )
                    }

                    mime.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".md") || lowerName.endsWith(".csv") -> {
                        val text = resolver.openInputStream(uri)?.use {
                            it.bufferedReader(Charset.forName("UTF-8")).readText()
                        }.orEmpty()
                        val pages = (text.length / 1800L).coerceAtLeast(1L)
                        Result.success(
                            ExtractedDocumentResult(
                                title = title,
                                fileType = DocumentFileType.TXT,
                                extractedText = text.ifBlank { "Empty text file." }.take(MAX_TEXT_CHARS),
                                pageCount = pages
                            )
                        )
                    }

                    else -> {
                        Result.failure(
                            IllegalArgumentException("Unsupported file type ($fileName). Supported formats: PDF, DOCX, PPTX, TXT, PNG, JPG.")
                        )
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun extractPdf(context: Context, uri: Uri, title: String): Result<ExtractedDocumentResult> {
        val resolver = context.contentResolver
        var pageCount = 1L
        var firstPageBitmap: Bitmap? = null

        resolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                pageCount = renderer.pageCount.toLong().coerceAtLeast(1L)
                if (renderer.pageCount > 0) {
                    renderer.openPage(0).use { page ->
                        val scale = minOf(1200f / page.width.coerceAtLeast(1), 1600f / page.height.coerceAtLeast(1), 2f)
                        val w = (page.width * scale).toInt().coerceAtLeast(100)
                        val h = (page.height * scale).toInt().coerceAtLeast(100)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        firstPageBitmap = bmp
                    }
                }
            }
        }

        // Lightweight text stream extraction for uncompressed/ASCII PDF text blocks
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        val extracted = extractBasicPdfStrings(rawBytes)
        val finalText = if (extracted.length >= 40) {
            extracted.take(MAX_TEXT_CHARS)
        } else {
            "[PDF imported ($pageCount page(s)). Page 1 preview captured for AI multimodal reading & OCR.]"
        }

        return Result.success(
            ExtractedDocumentResult(
                title = title,
                fileType = DocumentFileType.PDF,
                extractedText = finalText,
                pageCount = pageCount,
                previewBitmap = firstPageBitmap
            )
        )
    }

    private fun extractBasicPdfStrings(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val sb = StringBuilder()
        val regex = Regex("\\(([^()\\\\]{2,200})\\)\\s*Tj|\\[([^\\]]{2,400})\\]\\s*TJ")
        for (match in regex.findAll(raw)) {
            val part = match.groupValues[1].ifEmpty {
                match.groupValues[2].replace(Regex("\\(([^()]*)\\)"), "$1 ").replace(Regex("-?\\d+"), " ")
            }
            val cleaned = part.replace(Regex("[^\\x20-\\x7E\\n]"), " ").replace(Regex("\\s+"), " ").trim()
            if (cleaned.length >= 2) {
                sb.append(cleaned).append(' ')
            }
            if (sb.length > MAX_TEXT_CHARS) break
        }
        return sb.toString().trim()
    }

    private fun extractZipXmlText(bytes: ByteArray, entryPrefix: String, exactName: String? = null): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val match = if (exactName != null) entry.name == exactName else entry.name.startsWith(entryPrefix)
                if (match) {
                    val xmlBytes = zis.readBytes()
                    sb.append(parseXmlTextNodes(xmlBytes))
                    sb.append("\n")
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim()
    }

    private fun extractPptxSlides(bytes: ByteArray): String {
        val slides = mutableListOf<Pair<Int, String>>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.startsWith("ppt/slides/slide") && entry.name.endsWith(".xml")) {
                    val num = entry.name.substringAfter("slide").substringBefore(".xml").toIntOrNull() ?: 999
                    val xmlBytes = zis.readBytes()
                    val text = parseXmlTextNodes(xmlBytes)
                    if (text.isNotBlank()) {
                        slides.add(num to text)
                    }
                }
                entry = zis.nextEntry
            }
        }
        return slides.sortedBy { it.first }.joinToString("\n\n") { (num, text) ->
            "--- Slide $num ---\n$text"
        }
    }

    private fun parseXmlTextNodes(xmlBytes: ByteArray): String {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val sb = StringBuilder()
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.TEXT) {
                val t = parser.text?.trim().orEmpty()
                if (t.isNotEmpty()) {
                    sb.append(t).append(' ')
                }
            } else if (eventType == XmlPullParser.END_TAG && (parser.name == "p" || parser.name == "br")) {
                sb.append('\n')
            }
            eventType = parser.next()
        }
        return sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun decodeDownscaledBitmap(context: Context, uri: Uri, maxDim: Int = 1440): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val maxOrig = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sample = 1
        while (maxOrig / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }
}
