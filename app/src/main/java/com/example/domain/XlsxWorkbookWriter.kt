package com.example.domain

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class XlsxSheet(
  val name: String,
  val headers: List<String>,
  val rows: List<List<String>>,
)

/**
 * Pure-Kotlin lightweight OOXML (.xlsx) workbook writer using standard JDK ZipOutputStream.
 * Generates Excel 2007+ / Google Sheets compatible spreadsheets without external dependencies.
 */
object XlsxWorkbookWriter {

  fun writeWorkbookBytes(sheets: List<XlsxSheet>): ByteArray {
    val safeSheets =
      sheets.ifEmpty { listOf(XlsxSheet("Sheet1", listOf("No Data"), emptyList())) }.mapIndexed { idx, sheet ->
        val cleanName =
          sheet.name
            .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
            .trim()
            .ifBlank { "Sheet${idx + 1}" }
            .take(31)
        sheet.copy(name = cleanName)
      }

    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      writeEntry(zos, "[Content_Types].xml", buildContentTypesXml(safeSheets.size))
      writeEntry(zos, "_rels/.rels", buildRootRelsXml())
      writeEntry(zos, "xl/workbook.xml", buildWorkbookXml(safeSheets))
      writeEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(safeSheets.size))
      writeEntry(zos, "xl/styles.xml", buildStylesXml())
      safeSheets.forEachIndexed { index, sheet ->
        writeEntry(zos, "xl/worksheets/sheet${index + 1}.xml", buildSheetXml(sheet))
      }
    }
    return baos.toByteArray()
  }

  fun writeWorkbookToFile(file: File, sheets: List<XlsxSheet>): File {
    file.parentFile?.mkdirs()
    val bytes = writeWorkbookBytes(sheets)
    FileOutputStream(file).use { it.write(bytes) }
    return file
  }

  private fun writeEntry(zos: ZipOutputStream, path: String, content: String) {
    zos.putNextEntry(ZipEntry(path))
    zos.write(content.toByteArray(Charsets.UTF_8))
    zos.closeEntry()
  }

  private fun buildContentTypesXml(sheetCount: Int): String {
    val overrides =
      (1..sheetCount).joinToString("\n") { idx ->
        """  <Override PartName="/xl/worksheets/sheet$idx.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
      }
    return """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
        <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
        <Default Extension="xml" ContentType="application/xml"/>
        <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
        <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
      $overrides
      </Types>
    """.trimIndent()
  }

  private fun buildRootRelsXml(): String =
    """
    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
    </Relationships>
    """.trimIndent()

  private fun buildWorkbookXml(sheets: List<XlsxSheet>): String {
    val sheetNodes =
      sheets.mapIndexed { idx, s ->
        """    <sheet name="${escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
      }.joinToString("\n")
    return """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
        <sheets>
      $sheetNodes
        </sheets>
      </workbook>
    """.trimIndent()
  }

  private fun buildWorkbookRelsXml(sheetCount: Int): String {
    val sheetRels =
      (1..sheetCount).joinToString("\n") { idx ->
        """  <Relationship Id="rId$idx" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$idx.xml"/>"""
      }
    val styleRid = sheetCount + 1
    return """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
      $sheetRels
        <Relationship Id="rId$styleRid" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
      </Relationships>
    """.trimIndent()
  }

  private fun buildStylesXml(): String =
    """
    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
      <fonts count="2">
        <font><sz val="11"/><name val="Calibri"/></font>
        <font><b/><sz val="11"/><name val="Calibri"/></font>
      </fonts>
      <fills count="2">
        <fill><patternFill patternType="none"/></fill>
        <fill><patternFill patternType="gray125"/></fill>
      </fills>
      <borders count="1">
        <border><left/><right/><top/><bottom/><diagonal/></border>
      </borders>
      <cellStyleXfs count="1">
        <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
      </cellStyleXfs>
      <cellXfs count="2">
        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
        <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
      </cellXfs>
    </styleSheet>
    """.trimIndent()

  private fun buildSheetXml(sheet: XlsxSheet): String {
    val sb = StringBuilder()
    sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
    var rowNum = 1
    if (sheet.headers.isNotEmpty()) {
      sb.append("""<row r="$rowNum">""")
      sheet.headers.forEachIndexed { colIdx, h ->
        val cellRef = "${colLetter(colIdx)}$rowNum"
        sb.append("""<c r="$cellRef" s="1" t="inlineStr"><is><t>${escapeXml(h)}</t></is></c>""")
      }
      sb.append("</row>")
      rowNum++
    }
    for (row in sheet.rows) {
      sb.append("""<row r="$rowNum">""")
      row.forEachIndexed { colIdx, raw ->
        val cellRef = "${colLetter(colIdx)}$rowNum"
        val trimmed = raw.trim()
        val numeric = trimmed.toDoubleOrNull()
        val isSafeNumber =
          numeric != null &&
            numeric.isFinite() &&
            !trimmed.startsWith("0") || trimmed == "0" || trimmed.startsWith("0.")
        if (numeric != null && numeric.isFinite() && !trimmed.contains("E", ignoreCase = true) && isSafeNumber && !trimmed.startsWith("+")) {
          sb.append("""<c r="$cellRef"><v>$trimmed</v></c>""")
        } else {
          sb.append("""<c r="$cellRef" t="inlineStr"><is><t>${escapeXml(raw)}</t></is></c>""")
        }
      }
      sb.append("</row>")
      rowNum++
    }
    sb.append("</sheetData></worksheet>")
    return sb.toString()
  }

  private fun colLetter(index: Int): String {
    var i = index
    val sb = StringBuilder()
    while (i >= 0) {
      sb.insert(0, ('A'.code + (i % 26)).toChar())
      i = (i / 26) - 1
    }
    return sb.toString()
  }

  private fun escapeXml(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
      when (ch) {
        '&' -> sb.append("&amp;")
        '<' -> sb.append("&lt;")
        '>' -> sb.append("&gt;")
        '"' -> sb.append("&quot;")
        '\'' -> sb.append("&apos;")
        else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') sb.append(ch)
      }
    }
    return sb.toString()
  }
}
