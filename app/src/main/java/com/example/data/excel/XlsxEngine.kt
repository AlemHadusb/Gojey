package com.example.data.excel

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

sealed class ExcelCell {
    data class Text(val value: String) : ExcelCell()
    data class Integer(val value: Long) : ExcelCell()
    data class Decimal(val value: Double) : ExcelCell()
    data class CurrencyEtb(val minorUnits: Long) : ExcelCell()
    data class DateMillis(val epochMillis: Long?) : ExcelCell()
}

data class ExcelSheet(
    val name: String,
    val headers: List<String>,
    val rows: List<List<ExcelCell>>,
    val totalRow: List<ExcelCell>? = null
)

data class ParsedWorkbook(
    val sheets: Map<String, List<List<String>>>
)

object XlsxEngine {

    // Style indices in xl/styles.xml
    private const val STYLE_DEFAULT = 0
    private const val STYLE_HEADER = 1
    private const val STYLE_CURRENCY = 2
    private const val STYLE_DATE = 3
    private const val STYLE_TOTAL_TEXT = 4
    private const val STYLE_TOTAL_CURRENCY = 5
    private const val STYLE_ALT_ROW = 6
    private const val STYLE_ALT_CURRENCY = 7
    private const val STYLE_ALT_DATE = 8

    fun writeWorkbook(sheets: List<ExcelSheet>, outputStream: OutputStream) {
        val sanitizedSheets = sheets.map { sheet ->
            sheet.copy(name = sanitizeSheetName(sheet.name))
        }

        // Collect all shared strings
        val sharedStrings = LinkedHashMap<String, Int>()
        fun internString(text: String): Int {
            return sharedStrings.getOrPut(text) { sharedStrings.size }
        }

        sanitizedSheets.forEach { sheet ->
            sheet.headers.forEach { internString(it) }
            sheet.rows.forEach { row ->
                row.forEach { cell ->
                    if (cell is ExcelCell.Text) internString(cell.value)
                }
            }
            sheet.totalRow?.forEach { cell ->
                if (cell is ExcelCell.Text) internString(cell.value)
            }
        }

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sanitizedSheets.size))
            writeZipEntry(zip, "_rels/.rels", buildRootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sanitizedSheets))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sanitizedSheets.size))
            writeZipEntry(zip, "xl/styles.xml", buildStylesXml())
            writeZipEntry(zip, "xl/sharedStrings.xml", buildSharedStringsXml(sharedStrings.keys.toList()))

            sanitizedSheets.forEachIndexed { index, sheet ->
                val sheetXml = buildWorksheetXml(sheet, sharedStrings)
                writeZipEntry(zip, "xl/worksheets/sheet${index + 1}.xml", sheetXml)
            }
        }
    }

    fun readWorkbook(inputStream: InputStream): ParsedWorkbook {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var len: Int
                    while (zip.read(buf).also { len = it } > 0) {
                        out.write(buf, 0, len)
                    }
                    entries[entry.name.trimStart('/')] = out.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val workbookBytes = entries["xl/workbook.xml"]
            ?: throw IllegalArgumentException("xl/workbook.xml missing")
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]
            ?: throw IllegalArgumentException("xl/_rels/workbook.xml.rels missing")

        val relTargetById = parseWorkbookRels(relsBytes)
        val sheetInfos = parseWorkbookSheets(workbookBytes)

        val result = LinkedHashMap<String, List<List<String>>>()
        for ((name, rId) in sheetInfos) {
            val target = relTargetById[rId] ?: continue
            val normalizedPath = if (target.startsWith("xl/")) target else "xl/${target.trimStart('/')}"
            val sheetBytes = entries[normalizedPath] ?: continue
            result[name] = parseWorksheet(sheetBytes, sharedStrings)
        }
        return ParsedWorkbook(result)
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun sanitizeSheetName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/*?:\\[\\]]"), "_").trim()
        return cleaned.take(31).ifEmpty { "Sheet" }
    }

    private fun escapeXml(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun colIndexToLetters(indexZeroBased: Int): String {
        var n = indexZeroBased + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun lettersToColIndex(letters: String): Int {
        var col = 0
        for (ch in letters.uppercase(Locale.US)) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun toExcelSerialDate(epochMillis: Long): Double {
        // Days since 1899-12-30 (Excel 1900 date system with leap year bug offset)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epochMillis
        val epoch1899 = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val diffMillis = epochMillis - epoch1899
        return diffMillis / 86_400_000.0
    }

    fun excelSerialToDateString(serialStr: String): String {
        val serial = serialStr.toDoubleOrNull() ?: return serialStr
        if (serial < 20_000 || serial > 100_000) return serialStr
        val epoch1899 = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val millis = epoch1899 + (serial * 86_400_000.0).toLong()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheets: List<ExcelSheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { index, sheet ->
            append("""<sheet name="${escapeXml(sheet.name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""<Relationship Id="rId${sheetCount + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>""")
        append("</Relationships>")
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="#,##0.00 &quot;ETB&quot;"/>
    <numFmt numFmtId="165" formatCode="yyyy-mm-dd"/>
  </numFmts>
  <fonts count="3">
    <font><sz val="11"/><color rgb="FF1B241E"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0E4D2E"/><name val="Calibri"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0E4D2E"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF4E8C1"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF9F6EC"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFD5CFC0"/></left>
      <right style="thin"><color rgb="FFD5CFC0"/></right>
      <top style="thin"><color rgb="FFD5CFC0"/></top>
      <bottom style="thin"><color rgb="FFD5CFC0"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="9">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="165" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFill="1" applyBorder="1"/>
  </cellXfs>
</styleSheet>"""

    private fun buildSharedStringsXml(strings: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${strings.size}" uniqueCount="${strings.size}">""")
        for (str in strings) {
            append("""<si><t xml:space="preserve">${escapeXml(str)}</t></si>""")
        }
        append("</sst>")
    }

    private fun buildWorksheetXml(
        sheet: ExcelSheet,
        sharedStrings: Map<String, Int>
    ): String {
        val colCount = maxOf(
            sheet.headers.size,
            sheet.rows.maxOfOrNull { it.size } ?: 0,
            sheet.totalRow?.size ?: 0
        ).coerceAtLeast(1)

        // Calculate automatic column widths
        val maxWidths = IntArray(colCount) { idx ->
            (sheet.headers.getOrNull(idx)?.length ?: 8).coerceAtLeast(8)
        }
        fun updateWidth(colIdx: Int, cell: ExcelCell) {
            if (colIdx >= colCount) return
            val len = when (cell) {
                is ExcelCell.Text -> cell.value.length + 2
                is ExcelCell.Integer -> cell.value.toString().length + 2
                is ExcelCell.Decimal -> String.format(Locale.US, "%.2f", cell.value).length + 2
                is ExcelCell.CurrencyEtb -> String.format(Locale.US, "%,.2f ETB", cell.minorUnits / 100.0).length + 2
                is ExcelCell.DateMillis -> 14
            }
            if (len > maxWidths[colIdx]) maxWidths[colIdx] = len
        }
        sheet.rows.forEach { row -> row.forEachIndexed(::updateWidth) }
        sheet.totalRow?.forEachIndexed(::updateWidth)

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
            append("<cols>")
            for (c in 0 until colCount) {
                val width = (maxWidths[c] + 3).coerceIn(10, 48)
                append("""<col min="${c + 1}" max="${c + 1}" width="$width" customWidth="1"/>""")
            }
            append("</cols><sheetData>")

            // Header row (row 1)
            append("""<row r="1" ht="24" customHeight="1">""")
            sheet.headers.forEachIndexed { cIdx, header ->
                val ref = "${colIndexToLetters(cIdx)}1"
                val strIdx = sharedStrings[header] ?: 0
                append("""<c r="$ref" t="s" s="$STYLE_HEADER"><v>$strIdx</v></c>""")
            }
            append("</row>")

            // Data rows
            sheet.rows.forEachIndexed { rIdx, row ->
                val excelRowNum = rIdx + 2
                val isAlt = rIdx % 2 == 1
                append("""<row r="$excelRowNum">""")
                row.forEachIndexed { cIdx, cell ->
                    val ref = "${colIndexToLetters(cIdx)}$excelRowNum"
                    appendCellXml(this, ref, cell, isAlt, isTotal = false, sharedStrings = sharedStrings)
                }
                append("</row>")
            }

            // Optional Total row
            sheet.totalRow?.let { totalCells ->
                val totalRowNum = sheet.rows.size + 2
                append("""<row r="$totalRowNum" ht="22" customHeight="1">""")
                totalCells.forEachIndexed { cIdx, cell ->
                    val ref = "${colIndexToLetters(cIdx)}$totalRowNum"
                    appendCellXml(this, ref, cell, isAlt = false, isTotal = true, sharedStrings = sharedStrings)
                }
                append("</row>")
            }

            append("</sheetData></worksheet>")
        }
    }

    private fun appendCellXml(
        sb: StringBuilder,
        ref: String,
        cell: ExcelCell,
        isAlt: Boolean,
        isTotal: Boolean,
        sharedStrings: Map<String, Int>
    ) {
        when (cell) {
            is ExcelCell.Text -> {
                val style = if (isTotal) STYLE_TOTAL_TEXT else if (isAlt) STYLE_ALT_ROW else STYLE_DEFAULT
                val idx = sharedStrings[cell.value] ?: 0
                sb.append("""<c r="$ref" t="s" s="$style"><v>$idx</v></c>""")
            }
            is ExcelCell.Integer -> {
                val style = if (isTotal) STYLE_TOTAL_TEXT else if (isAlt) STYLE_ALT_ROW else STYLE_DEFAULT
                sb.append("""<c r="$ref" s="$style"><v>${cell.value}</v></c>""")
            }
            is ExcelCell.Decimal -> {
                val style = if (isTotal) STYLE_TOTAL_TEXT else if (isAlt) STYLE_ALT_ROW else STYLE_DEFAULT
                sb.append("""<c r="$ref" s="$style"><v>${cell.value}</v></c>""")
            }
            is ExcelCell.CurrencyEtb -> {
                val style = if (isTotal) STYLE_TOTAL_CURRENCY else if (isAlt) STYLE_ALT_CURRENCY else STYLE_CURRENCY
                val amountEtb = cell.minorUnits / 100.0
                sb.append("""<c r="$ref" s="$style"><v>$amountEtb</v></c>""")
            }
            is ExcelCell.DateMillis -> {
                if (cell.epochMillis == null) {
                    val style = if (isAlt) STYLE_ALT_ROW else STYLE_DEFAULT
                    sb.append("""<c r="$ref" t="inlineStr" s="$style"><is><t></t></is></c>""")
                } else {
                    val style = if (isAlt) STYLE_ALT_DATE else STYLE_DATE
                    val serial = toExcelSerialDate(cell.epochMillis)
                    sb.append("""<c r="$ref" s="$style"><v>$serial</v></c>""")
                }
            }
        }
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
        val siNodes = doc.getElementsByTagName("si")
        val list = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as Element
            val tNodes = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent ?: "")
            }
            list.add(sb.toString())
        }
        return list
    }

    private fun parseWorkbookRels(bytes: ByteArray): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(ByteArrayInputStream(bytes))
        val relNodes = doc.getElementsByTagName("Relationship")
        val map = mutableMapOf<String, String>()
        for (i in 0 until relNodes.length) {
            val el = relNodes.item(i) as Element
            val id = el.getAttribute("Id")
            val target = el.getAttribute("Target")
            if (id.isNotBlank() && target.isNotBlank()) {
                map[id] = target
            }
        }
        return map
    }

    private fun parseWorkbookSheets(bytes: ByteArray): List<Pair<String, String>> {
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
        val sheetNodes = doc.getElementsByTagName("sheet")
        val list = mutableListOf<Pair<String, String>>()
        for (i in 0 until sheetNodes.length) {
            val el = sheetNodes.item(i) as Element
            val name = el.getAttribute("name")
            val rId = el.getAttributeNS(
                "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                "id"
            ).ifBlank { el.getAttribute("r:id") }
            if (name.isNotBlank() && rId.isNotBlank()) {
                list.add(name to rId)
            }
        }
        return list
    }

    private fun parseWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
        val rowNodes = doc.getElementsByTagName("row")
        val rows = mutableListOf<List<String>>()
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as Element
            val cellNodes = rowEl.getElementsByTagName("c")
            val rowMap = mutableMapOf<Int, String>()
            var maxCol = -1
            for (j in 0 until cellNodes.length) {
                val cEl = cellNodes.item(j) as Element
                val ref = cEl.getAttribute("r")
                val letters = ref.takeWhile { it.isLetter() }
                val colIdx = if (letters.isNotEmpty()) lettersToColIndex(letters) else j
                if (colIdx > maxCol) maxCol = colIdx

                val type = cEl.getAttribute("t")
                val styleIdx = cEl.getAttribute("s").toIntOrNull()
                val valueText = when (type) {
                    "s" -> {
                        val idx = cEl.getElementsByTagName("v").item(0)?.textContent?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        val tNode = cEl.getElementsByTagName("t").item(0)
                        tNode?.textContent ?: ""
                    }
                    "str" -> {
                        cEl.getElementsByTagName("v").item(0)?.textContent ?: ""
                    }
                    else -> {
                        val raw = cEl.getElementsByTagName("v").item(0)?.textContent?.trim() ?: ""
                        if (styleIdx == STYLE_DATE || styleIdx == STYLE_ALT_DATE) {
                            excelSerialToDateString(raw)
                        } else {
                            raw
                        }
                    }
                }
                rowMap[colIdx] = valueText
            }
            if (maxCol >= 0) {
                val rowList = (0..maxCol).map { rowMap[it] ?: "" }
                if (rowList.any { it.isNotBlank() }) {
                    rows.add(rowList)
                }
            }
        }
        return rows
    }
}
