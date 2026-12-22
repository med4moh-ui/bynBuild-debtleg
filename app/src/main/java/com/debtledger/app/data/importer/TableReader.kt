package com.debtledger.app.data.importer

import android.content.Context
import android.net.Uri
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser

/** يقرأ CSV أو xlsx (دون مكتبات خارجية) ويعيد الصفوف كنصوص. */
object TableReader {
    fun read(ctx: Context, uri: Uri): List<List<String>> {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("cannot open")
        val isZip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        return if (isZip) readXlsx(bytes) else readCsv(String(bytes, Charsets.UTF_8))
    }

    fun readCsv(raw: String): List<List<String>> {
        val text = raw.removePrefix("\uFEFF")
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val delimiter = listOf(',', ';', '\t').maxByOrNull { d -> firstLine.count { it == d } } ?: ','
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && c == delimiter -> { row.add(cell.toString()); cell.setLength(0) }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        row.add(cell.toString())
        if (row.any { it.isNotBlank() }) rows.add(row)
        return rows
    }

    private fun colIndex(ref: String): Int {
        var n = 0
        for (ch in ref) {
            if (ch.isLetter()) n = n * 26 + (ch.uppercaseChar() - 'A' + 1) else break
        }
        return n - 1
    }

    fun readXlsx(bytes: ByteArray): List<List<String>> {
        var sharedXml: ByteArray? = null
        val sheets = sortedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                when {
                    e.name == "xl/sharedStrings.xml" -> sharedXml = zip.readBytes()
                    e.name.startsWith("xl/worksheets/") && e.name.endsWith(".xml") -> sheets[e.name] = zip.readBytes()
                }
                zip.closeEntry()
                e = zip.nextEntry
            }
        }
        val sheet = sheets.values.firstOrNull() ?: return emptyList()
        val shared = sharedXml?.let { parseShared(it) } ?: emptyList()
        return parseSheet(sheet, shared)
    }

    private fun parseShared(xml: ByteArray): List<String> {
        val out = mutableListOf<String>()
        val p = Xml.newPullParser()
        p.setInput(ByteArrayInputStream(xml), null)
        val sb = StringBuilder()
        var inT = false
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "si" -> sb.setLength(0)
                    "t" -> inT = true
                }
                XmlPullParser.TEXT -> if (inT) sb.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "t" -> inT = false
                    "si" -> out.add(sb.toString())
                }
            }
            ev = p.next()
        }
        return out
    }

    private fun parseSheet(xml: ByteArray, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val p = Xml.newPullParser()
        p.setInput(ByteArrayInputStream(xml), null)
        var rowMap = sortedMapOf<Int, String>()
        var ref = ""
        var type = ""
        val text = StringBuilder()
        var inText = false
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> rowMap = sortedMapOf()
                    "c" -> {
                        ref = p.getAttributeValue(null, "r").orEmpty()
                        type = p.getAttributeValue(null, "t").orEmpty()
                        text.setLength(0)
                    }
                    "v", "t" -> inText = true
                }
                XmlPullParser.TEXT -> if (inText) text.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inText = false
                    "c" -> {
                        val raw = text.toString()
                        val value = if (type == "s") shared.getOrNull(raw.trim().toIntOrNull() ?: -1).orEmpty() else raw
                        val idx = colIndex(ref)
                        if (idx >= 0) rowMap[idx] = value
                    }
                    "row" -> {
                        val max = rowMap.keys.maxOrNull() ?: -1
                        val list = (0..max).map { rowMap[it].orEmpty() }
                        if (list.any { it.isNotBlank() }) rows.add(list)
                    }
                }
            }
            ev = p.next()
        }
        return rows
    }
}
