package com.sridhar.travellingallowance

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.w3c.dom.Document
import org.w3c.dom.Element

/**
 * Reads and writes the KPL sheet. A record is a map of zero-based column index to text.
 * Column A (S/No.) is generated, so records use columns B..AI.
 */
object ExcelIO {
    val dataColumns = 1..34
    private const val TRAVEL_KM = 14
    private const val AMOUNT = 15
    private val dateColumns = setOf(16, 18, 20, 21, 22, 23)
    private val styledDateColumns = setOf(16, 18)
    private val timeColumns = setOf(17, 19)
    private const val DAY_MS = 86_400_000L
    private const val EXCEL_EPOCH_OFFSET = 25569L

    fun parseNumber(text: String): Double? =
        text.replace(",", "").trim().toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }

    fun total(amounts: List<String>): Double = amounts.sumOf { parseNumber(it) ?: 0.0 }

    private fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

    private fun utc(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
        isLenient = false
    }

    private class Book(val entries: LinkedHashMap<String, ByteArray>, val sheetPath: String, val shared: List<String>) {
        val sheet: Document = parseXml(entries.getValue(sheetPath))
        val sheetData: Element = elements(sheet.documentElement, "sheetData").firstOrNull() ?: error("Worksheet has no sheetData")
        fun rows(): MutableMap<Int, Element> =
            elements(sheetData, "row").associateBy { it.getAttribute("r").toInt() }.toMutableMap()

        fun value(cell: Element): String = when (cell.getAttribute("t")) {
            "inlineStr" -> elements(cell, "t").joinToString("") { it.textContent ?: "" }
            "s" -> shared.getOrNull(elements(cell, "v").firstOrNull()?.textContent?.toIntOrNull() ?: -1).orEmpty()
            else -> elements(cell, "v").firstOrNull()?.textContent?.trim().orEmpty()
        }

        fun values(row: Element): Map<Int, String> =
            elements(row, "c").associate { column(it.getAttribute("r")) to value(it).trim() }

        fun totalRow(): Int? = rows().entries.sortedBy { it.key }.firstOrNull { (number, row) ->
            val v = values(row)
            number > 1 && v[TRAVEL_KM].equals("Total", true) && v[2].isNullOrEmpty()
        }?.key
    }

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun xmlBytes(doc: Document): ByteArray {
        val out = ByteArrayOutputStream()
        val transformer = TransformerFactory.newInstance().newTransformer()
        transformer.setOutputProperty("encoding", "UTF-8")
        transformer.transform(DOMSource(doc), StreamResult(out))
        return out.toByteArray()
    }

    private fun elements(parent: Element, localName: String): List<Element> {
        val found = parent.getElementsByTagNameNS("*", localName)
        return (0 until found.length).mapNotNull { found.item(it) as? Element }
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        var result = ""
        while (n > 0) {
            result = ('A' + (n - 1) % 26) + result
            n = (n - 1) / 26
        }
        return result
    }

    private fun column(ref: String): Int =
        ref.takeWhile { it.isLetter() }.fold(0) { total, c -> total * 26 + (c - 'A' + 1) } - 1

    private fun open(bytes: ByteArray): Book {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
            }
        }
        val workbook = parseXml(entries["xl/workbook.xml"] ?: error("Not a valid .xlsx file"))
        val sheets = elements(workbook.documentElement, "sheet")
        val sheet = sheets.firstOrNull { it.getAttribute("name") == "KPL" } ?: sheets.firstOrNull() ?: error("No worksheet found")
        val relId = sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
        val rels = parseXml(entries["xl/_rels/workbook.xml.rels"] ?: error("Workbook relationships missing"))
        val target = elements(rels.documentElement, "Relationship").firstOrNull { it.getAttribute("Id") == relId }
            ?.getAttribute("Target") ?: error("Worksheet relationship not found")
        val path = if (target.startsWith("/")) target.removePrefix("/") else "xl/$target"
        if (path !in entries) error("Worksheet not found: $path")
        val shared = entries["xl/sharedStrings.xml"]?.let { data ->
            elements(parseXml(data).documentElement, "si").map { si -> elements(si, "t").joinToString("") { it.textContent ?: "" } }
        } ?: emptyList()
        val book = Book(entries, path, shared)
        val header = book.rows()[1]?.let { book.values(it) }.orEmpty()
        if (!header[2].equals("Branch Name", true) || !header[AMOUNT].equals("Amount", true))
            error("Columns do not match the KPL format (C1 = Branch Name, P1 = Amount)")
        return book
    }

    private fun display(col: Int, raw: String): String {
        val number = raw.toDoubleOrNull() ?: return raw
        return when {
            col in dateColumns && number > 20000 && number < 80000 ->
                utc("dd-MM-yyyy").format(Date((number.toLong() - EXCEL_EPOCH_OFFSET) * DAY_MS))
            col in timeColumns && number >= 0 && number < 1 -> utc("HH:mm").format(Date(Math.round(number * DAY_MS)))
            col == TRAVEL_KM || col == AMOUNT -> plain(number)
            else -> raw
        }
    }

    fun read(bytes: ByteArray): List<Map<Int, String>> {
        val book = open(bytes)
        val end = book.totalRow() ?: Int.MAX_VALUE
        return book.rows().entries.sortedBy { it.key }.filter { it.key > 1 && it.key < end }.mapNotNull { (_, row) ->
            val values = book.values(row)
            val record = dataColumns.filter { !values[it].isNullOrEmpty() }.associateWith { display(it, values.getValue(it)) }
            record.ifEmpty { null }
        }
    }

    private fun cell(doc: Document, row: Element, col: Int): Element {
        val reference = columnName(col) + row.getAttribute("r")
        val cells = elements(row, "c")
        cells.firstOrNull { it.getAttribute("r") == reference }?.let { return it }
        val created = doc.createElementNS(row.namespaceURI, "c")
        created.setAttribute("r", reference)
        val next = cells.firstOrNull { column(it.getAttribute("r")) > col }
        if (next != null) row.insertBefore(created, next) else row.appendChild(created)
        return created
    }

    private fun clear(cell: Element) {
        while (cell.hasChildNodes()) cell.removeChild(cell.firstChild)
        cell.removeAttribute("t")
    }

    private fun child(cell: Element, name: String, text: String) {
        val node = cell.ownerDocument.createElementNS(cell.namespaceURI, name)
        node.appendChild(cell.ownerDocument.createTextNode(text))
        cell.appendChild(node)
    }

    private fun setText(cell: Element, value: String) {
        clear(cell)
        val safe = value.filter { it == '\n' || it == '\t' || it == '\r' || it >= ' ' }
        if (safe.isEmpty()) return
        cell.setAttribute("t", "inlineStr")
        val inline = cell.ownerDocument.createElementNS(cell.namespaceURI, "is")
        val text = cell.ownerDocument.createElementNS(cell.namespaceURI, "t")
        text.setAttributeNS("http://www.w3.org/XML/1998/namespace", "xml:space", "preserve")
        text.appendChild(cell.ownerDocument.createTextNode(safe))
        inline.appendChild(text)
        cell.appendChild(inline)
    }

    private fun setValue(cell: Element, col: Int, value: String) {
        val number: String? = when (col) {
            TRAVEL_KM, AMOUNT -> parseNumber(value)?.let { plain(it) }
            in styledDateColumns ->
                if (Regex("\\d{2}-\\d{2}-\\d{4}").matches(value))
                    runCatching { (utc("dd-MM-yyyy").parse(value)!!.time / DAY_MS + EXCEL_EPOCH_OFFSET).toString() }.getOrNull()
                else null
            else -> null
        }
        if (number == null) setText(cell, value) else {
            clear(cell)
            child(cell, "v", number)
        }
    }

    private fun newRow(book: Book, model: Element?, number: Int): Element {
        val row = if (model != null) model.cloneNode(true) as Element
        else book.sheet.createElementNS(book.sheetData.namespaceURI, "row")
        row.setAttribute("r", number.toString())
        elements(row, "c").forEach {
            it.setAttribute("r", columnName(column(it.getAttribute("r"))) + number)
            clear(it)
        }
        val next = elements(book.sheetData, "row").firstOrNull { it.getAttribute("r").toInt() > number }
        if (next != null) book.sheetData.insertBefore(row, next) else book.sheetData.appendChild(row)
        return row
    }

    fun write(template: ByteArray, records: List<Map<Int, String>>): ByteArray {
        val book = open(template)
        val rows = book.rows()
        val oldTotal = book.totalRow() ?: 52
        val totalNumber = maxOf(oldTotal, records.size + 2)
        val oldTotalRow = rows.remove(oldTotal)
        val totalStyle = oldTotalRow?.let { row -> elements(row, "c").firstOrNull { column(it.getAttribute("r")) == AMOUNT }?.getAttribute("s") }.orEmpty()
        oldTotalRow?.let { book.sheetData.removeChild(it) }
        val model = (rows[oldTotal - 1] ?: rows[2])?.cloneNode(true) as Element?

        for (number in 2 until totalNumber) {
            val row = rows[number] ?: newRow(book, model, number)
            val record = records.getOrNull(number - 2)
            val serial = cell(book.sheet, row, 0)
            clear(serial)
            child(serial, "v", (number - 1).toString())
            dataColumns.forEach { col -> setValue(cell(book.sheet, row, col), col, record?.get(col).orEmpty()) }
        }

        val totalRow = rows[totalNumber]?.also { row -> elements(row, "c").forEach { clear(it) } }
            ?: newRow(book, null, totalNumber)
        setText(cell(book.sheet, totalRow, TRAVEL_KM), "Total")
        val totalCell = cell(book.sheet, totalRow, AMOUNT)
        clear(totalCell)
        if (totalStyle.isNotEmpty()) totalCell.setAttribute("s", totalStyle)
        // Formula plus its current result, so viewers that do not recalculate still show the total.
        child(totalCell, "f", "SUM(P2:P${totalNumber - 1})")
        child(totalCell, "v", plain(total(records.map { it[AMOUNT].orEmpty() })))

        elements(book.sheet.documentElement, "dimension").firstOrNull()?.let {
            val last = maxOf(totalNumber, book.rows().keys.maxOrNull() ?: totalNumber)
            it.setAttribute("ref", "A1:AI$last")
        }
        book.entries[book.sheetPath] = xmlBytes(book.sheet)
        removeCalcChain(book.entries)

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            book.entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    /** The calculation chain is only a cache. Excel rebuilds it, and a stale one triggers a repair prompt. */
    private fun removeCalcChain(entries: LinkedHashMap<String, ByteArray>) {
        if (entries.remove("xl/calcChain.xml") == null) return
        listOf("[Content_Types].xml" to "PartName", "xl/_rels/workbook.xml.rels" to "Target").forEach { (name, attribute) ->
            val doc = parseXml(entries[name] ?: return@forEach)
            val all = doc.documentElement.getElementsByTagNameNS("*", "*")
            (0 until all.length).map { all.item(it) as Element }
                .filter { it.getAttribute(attribute).endsWith("calcChain.xml") }
                .forEach { it.parentNode.removeChild(it) }
            entries[name] = xmlBytes(doc)
        }
    }
}
