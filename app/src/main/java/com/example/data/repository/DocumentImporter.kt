package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.text.HtmlCompat
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

object DocumentImporter {
    const val MAX_CHARS = 600_000

    /** Llamar fuera del hilo principal. */
    fun extractText(context: Context, uri: Uri, name: String?): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("No se pudo abrir el archivo.")
        val head = String(bytes, 0, minOf(bytes.size, 1024), Charsets.ISO_8859_1)
        val lowerName = name?.lowercase().orEmpty()

        return when {
            head.contains("%PDF") || lowerName.endsWith(".pdf") -> {
                runCatching { pdf(context, bytes) }.getOrElse {
                    val extracted = bytes.decodeToString()
                    if (extracted.isNotBlank()) extracted else error("No se pudo leer el archivo PDF.")
                }
            }
            head.startsWith("PK") || lowerName.endsWith(".epub") -> {
                runCatching { epub(bytes) }.getOrElse {
                    bytes.decodeToString()
                }
            }
            else -> bytes.decodeToString()
        }
    }

    private fun pdf(context: Context, bytes: ByteArray): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        val text = PDDocument.load(bytes).use { doc ->
            PDFTextStripper().apply { sortByPosition = true }.getText(doc)
        }.trim()
        if (text.isEmpty()) {
            val raw = bytes.decodeToString()
            if (raw.isNotBlank()) return raw
            error("Este PDF no tiene texto extraíble (parece escaneado).")
        }
        return text.replace("\r", "")
            .replace(Regex("(?<=\\p{L})-\n(?=\\p{Ll})"), "")
            .replace(Regex("(?<![.!?:\n])\n(?!\n)"), " ")
    }

    private fun epub(bytes: ByteArray): String {
        val files = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                val n = entry.name
                if (n.endsWith("html") || n.endsWith(".htm") || n.endsWith(".opf")) {
                    files[n] = zip.readBytes()
                }
            }
        }
        val opfName = files.keys.firstOrNull { it.endsWith(".opf") }
            ?: return bytes.decodeToString()
        val opf = files.getValue(opfName).decodeToString()
        val base = opfName.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        fun attr(tag: String, key: String) =
            Regex("\\s$key\\s*=\\s*[\"']([^\"']*)").find(tag)?.groupValues?.get(1)
        val manifest = Regex("<(?:\\w+:)?item\\s[^>]*>").findAll(opf)
            .associate { attr(it.value, "id") to attr(it.value, "href") }
        return Regex("<(?:\\w+:)?itemref\\s[^>]*>").findAll(opf)
            .mapNotNull { manifest[attr(it.value, "idref")] }
            .mapNotNull { files[base + Uri.decode(it)] }
            .joinToString("\n\n") {
                val body = it.decodeToString()
                    .replace(Regex("(?is)<(head|style|script)[ >].*?</\\1>"), "")
                HtmlCompat.fromHtml(body, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
                    .replace("\uFFFC", "").trim()
            }
    }
}
