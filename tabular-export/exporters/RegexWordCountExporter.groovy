import org.apache.poi.ss.usermodel.CellStyle
import org.apache.poi.ss.usermodel.Font
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.Sheet
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.omegat.core.Core
import org.omegat.core.data.IProject
import org.omegat.core.data.ProtectedPart
import org.omegat.core.data.SourceTextEntry
import org.omegat.core.statistics.Statistics
import org.truetranslation.omegat.tabularexport.core.ExportContext
import org.truetranslation.omegat.tabularexport.model.ExportField
import org.truetranslation.omegat.tabularexport.model.ExportLayout
import org.truetranslation.omegat.tabularexport.model.ExportRow

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

meta = [
    id          : "regex-wordcount",
    label       : "Regex Word Count (.csv / .xlsx)",
    extension   : "csv",
    layouts     : ["FLAT", "PER_FILE"],
    fields      : [],
    substitutions: false,
    headers     : false,
    editorFilter: false,
    options     : [
        [key: "regex", type: "string", label: "Regular expression", default: ""],
        [key: "caseSensitive", type: "boolean", label: "Case sensitive", default: false],
        [key: "matchSource", type: "boolean", label: "Match in source", default: true],
        [key: "matchTarget", type: "boolean", label: "Match in target", default: false],
        [key: "matchComments", type: "boolean", label: "Match in comments", default: false],
        [key: "statusFilter", type: "choice", label: "Segment status", choices: [
            "All (with breakdown)", "Translated only", "Untranslated only"
        ], default: "All (with breakdown)"],
        [key: "author", type: "string", label: "Author contains", default: ""],
        [key: "changedAfter", type: "string", label: "Changed after (yyyy-MM-dd)", default: ""],
        [key: "changedBefore", type: "string", label: "Changed before (yyyy-MM-dd)", default: ""],
        [key: "alsoXlsx", type: "boolean", label: "Also write .xlsx", default: false]
    ]
]

void export(ExportContext ctx) throws IOException {
    IProject project = Core.getProject()
    if (project == null || !project.isProjectLoaded()) {
        throw new IOException("No OmegaT project loaded.")
    }

    String regex = ctx.getCustomOption("regex", "")
    boolean caseSensitive = ctx.getCustomBooleanOption("caseSensitive", false)
    boolean matchSource = ctx.getCustomBooleanOption("matchSource", true)
    boolean matchTarget = ctx.getCustomBooleanOption("matchTarget", false)
    boolean matchComments = ctx.getCustomBooleanOption("matchComments", false)
    String statusChoice = ctx.getCustomOption("statusFilter", "All (with breakdown)")
    String author = ctx.getCustomOption("author", "").trim()
    String changedAfter = ctx.getCustomOption("changedAfter", "").trim()
    String changedBefore = ctx.getCustomOption("changedBefore", "").trim()
    boolean alsoXlsx = ctx.getCustomBooleanOption("alsoXlsx", false)

    List<String> fields = []
    if (matchSource) fields.add("Source")
    if (matchTarget) fields.add("Target")
    if (matchComments) fields.add("Comments")
    if (fields.isEmpty()) {
        throw new IllegalArgumentException("Select at least one match field (Source, Target, or Comments).")
    }

    List<String> reportStatuses
    if ("Translated only".equals(statusChoice)) {
        reportStatuses = ["Translated"]
    } else if ("Untranslated only".equals(statusChoice)) {
        reportStatuses = ["Untranslated"]
    } else {
        reportStatuses = ["All", "Translated", "Untranslated"]
    }

    LocalDate after = parseDate(changedAfter, "Changed after")
    LocalDate before = parseDate(changedBefore, "Changed before")
    if (after != null && before != null && after.isAfter(before)) {
        throw new IllegalArgumentException("Changed after must not be later than Changed before.")
    }

    ZoneId zone = ZoneId.systemDefault()
    Long afterMillis = after == null ? null : after.atStartOfDay(zone).toInstant().toEpochMilli()
    Long beforeMillis = before == null ? null : before.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    String authorLower = author.toLowerCase()

    Pattern pattern = compileRegex(regex, caseSensitive)

    Map<Integer, SourceTextEntry> entryByNum = [:]
    for (SourceTextEntry ste : project.getAllEntries()) {
        entryByNum[ste.entryNum()] = ste
    }

    Map<String, Object> baseSummary = [
        "Regular expression"     : regex,
        "Case sensitive"         : caseSensitive ? "yes" : "no",
        "Match fields"           : fields,
        "Segment status filters" : statusChoice,
        "Author filter"          : author ?: "[none]",
        "Changed after"          : changedAfter ?: "[none]",
        "Changed before"         : changedBefore ?: "[none]",
        "Word count basis"       : "SOURCE segments",
        "Project memory only"    : "yes",
        "External TMs counted"   : "no"
    ]

    if (ctx.getLayout() == ExportLayout.PER_FILE) {
        Path outDir = ctx.getOutputPath()
        Files.createDirectories(outDir)
        int fileCount = 0
        ctx.getRowsByFile().each { String filePath, List<ExportRow> fileRows ->
            List<Map> fileResults = countRows(
                project, entryByNum, fileRows, fields, reportStatuses,
                authorLower, afterMillis, beforeMillis, pattern
            )
            Map<String, Object> fileSummary = new LinkedHashMap<>(baseSummary)
            fileSummary["Source file"] = filePath
            Path csvPath = outDir.resolve(filePath + ".csv")
            if (csvPath.getParent() != null) {
                Files.createDirectories(csvPath.getParent())
            }
            writeCsv(csvPath, fileSummary, fileResults)
            if (alsoXlsx) {
                Path xlsxPath = outDir.resolve(filePath + ".xlsx")
                writeXlsx(xlsxPath, fileSummary, fileResults)
            }
            fileCount++
        }
        List<Map> totalResults = countRows(
            project, entryByNum, ctx.getRows(), fields, reportStatuses,
            authorLower, afterMillis, beforeMillis, pattern
        )
        ctx.setExtraInfoHtml(
            "<p>Wrote per-file reports for " + fileCount + " source file(s). Scope totals:</p>" +
            buildHtmlTable(totalResults)
        )
    } else {
        List<Map> results = countRows(
            project, entryByNum, ctx.getRows(), fields, reportStatuses,
            authorLower, afterMillis, beforeMillis, pattern
        )
        Path csvPath = ctx.getOutputPath()
        if (csvPath.getParent() != null) {
            Files.createDirectories(csvPath.getParent())
        }
        writeCsv(csvPath, baseSummary, results)
        if (alsoXlsx) {
            String name = csvPath.getFileName().toString()
            String base = name.toLowerCase().endsWith(".csv") ? name[0..-5] : name
            writeXlsx(csvPath.resolveSibling(base + ".xlsx"), baseSummary, results)
        }
        ctx.setExtraInfoHtml(buildHtmlTable(results))
    }
}

List<Map> countRows(
    IProject project, Map<Integer, SourceTextEntry> entryByNum, List<ExportRow> rows,
    List<String> fields, List<String> reportStatuses,
    String authorLower, Long afterMillis, Long beforeMillis, Pattern pattern
) {
    Map<String, Map<String, Map>> counters = [:]
    List<Map> results = []
    for (String field : fields) {
        counters[field] = [:]
        for (String status : reportStatuses) {
            Map counter = [
                field: field, status: status,
                segsIncl: 0L, wordsIncl: 0L,
                segsExcl: 0L, wordsExcl: 0L,
                seenKeys: new HashSet<String>()
            ]
            counters[field][status] = counter
            results.add(counter)
        }
    }

    List<String> translatedStatuses = reportStatuses.findAll { it != "Untranslated" }
    List<String> untranslatedStatuses = reportStatuses.findAll { it != "Translated" }
    boolean filterByDate = afterMillis != null || beforeMillis != null

    for (ExportRow row : rows) {
        Integer segNum = null
        try {
            segNum = Integer.valueOf(row.get(ExportField.SEG_NUM))
        } catch (Exception ignored) {}
        SourceTextEntry ste = segNum != null ? entryByNum[segNum] : null
        if (ste == null) continue

        String source = ste.getSrcText() ?: ""
        if (!source.trim()) continue

        def info = project.getTranslationInfo(ste)
        List<String> activeStatuses = info?.isTranslated() ? translatedStatuses : untranslatedStatuses
        if (activeStatuses.isEmpty()) continue

        if (!authorLower.isEmpty()) {
            String changer = info?.changer ?: ""
            if (!changer.toLowerCase().contains(authorLower)) continue
        }
        if (filterByDate) {
            long rawDate = info?.changeDate ?: 0L
            if (rawDate <= 0L) continue
            long changeMillis = rawDate < 100000000000L ? rawDate * 1000L : rawDate
            if (afterMillis != null && changeMillis < afterMillis) continue
            if (beforeMillis != null && changeMillis >= beforeMillis) continue
        }

        Integer sourceWords = null
        String uniquenessKey = null
        for (String field : fields) {
            String textToSearch
            switch (field) {
                case "Source":   textToSearch = source; break
                case "Target":   textToSearch = info?.translation ?: ""; break
                case "Comments": textToSearch = ste.getComment() ?: ""; break
                default:         textToSearch = ""
            }
            if (!textToSearch.trim() || !pattern.matcher(textToSearch).find()) continue

            if (sourceWords == null) {
                sourceWords = Statistics.numberOfWords(source)
                uniquenessKey = segmentUniquenessKey(ste, source)
            }
            for (String status : activeStatuses) {
                Map c = counters[field][status]
                c.segsIncl++
                c.wordsIncl += sourceWords
                if (c.seenKeys.add(uniquenessKey)) {
                    c.segsExcl++
                    c.wordsExcl += sourceWords
                }
            }
        }
    }
    return results
}

LocalDate parseDate(String text, String label) {
    if (!text) return null
    try {
        if (!(text ==~ /[0-9]{4}-[0-9]{2}-[0-9]{2}/)) {
            throw new DateTimeParseException("Expected yyyy-MM-dd", text, 0)
        }
        LocalDate date = LocalDate.parse(text)
        if (date.year == 0) throw new DateTimeParseException("Year must be positive", text, 0)
        return date
    } catch (DateTimeParseException e) {
        throw new IllegalArgumentException(label + ": invalid date \"" + text + "\". Use yyyy-MM-dd.")
    }
}

Pattern compileRegex(String expression, boolean caseSensitive) {
    if (!expression) throw new IllegalArgumentException("Enter a regular expression.")
    int flags = caseSensitive ? 0 : (Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
    try {
        return Pattern.compile(expression, flags)
    } catch (PatternSyntaxException e) {
        throw new IllegalArgumentException("Invalid regex: " + e.description + " (index " + e.index + ").", e)
    }
}

String segmentUniquenessKey(SourceTextEntry entry, String source) {
    String key = source
    for (ProtectedPart part : entry.getProtectedParts()) {
        key = key.replace(part.getTextInSourceSegment(),
                          part.getReplacementUniquenessCalculation())
    }
    return key
}

String csvEscape(String text) {
    if (text == null) return ""
    String clean = text.replace("\r", " ").replace("\n", " ")
    if (clean.contains(",") || clean.contains("\"") || clean != clean.trim()) {
        return "\"" + clean.replace("\"", "\"\"") + "\""
    }
    return clean
}

void writeCsvRow(Writer writer, List values) {
    List<String> cells = values.collect { csvEscape(it?.toString()) }
    while (cells.size() < 8) cells.add("")
    writer.write(cells.join(",") + "\r\n")
}

void writeCsv(Path outFile, Map summary, List<Map> results) throws IOException {
    Files.newBufferedWriter(outFile, StandardCharsets.UTF_8).withWriter { writer ->
        writer.write("\uFEFF")
        writeCsvRow(writer, ["SEARCH SUMMARY"])
        summary.each { label, value ->
            String text = value instanceof List ? value.join(" | ") : value.toString()
            writeCsvRow(writer, [label, text])
        }
        writeCsvRow(writer, [])
        writeCsvRow(writer, [
            "Match field", "Status",
            "Segments including repetitions", "Source words including repetitions",
            "Segments excluding repetitions", "Source words excluding repetitions"
        ])
        String previousField = null
        results.each { row ->
            List values = [row.field, row.status, row.segsIncl, row.wordsIncl, row.segsExcl, row.wordsExcl]
            if (row.field == previousField) values[0] = ""
            writeCsvRow(writer, values)
            previousField = row.field
        }
    }
}

void writeXlsx(Path outFile, Map summary, List<Map> results) throws IOException {
    XSSFWorkbook wb = new XSSFWorkbook()
    try {
        Sheet sheet = wb.createSheet("Regex Word Count")
        CellStyle bold = wb.createCellStyle()
        Font font = wb.createFont()
        font.setBold(true)
        bold.setFont(font)

        int r = 0
        Row titleRow = sheet.createRow(r++)
        def titleCell = titleRow.createCell(0)
        titleCell.setCellValue("SEARCH SUMMARY")
        titleCell.setCellStyle(bold)

        summary.each { label, value ->
            Row row = sheet.createRow(r++)
            row.createCell(0).setCellValue(label.toString())
            row.createCell(1).setCellValue(value instanceof List ? value.join(" | ") : value.toString())
        }
        r++

        Row hdr = sheet.createRow(r++)
        [
            "Match field", "Status",
            "Segments including repetitions", "Source words including repetitions",
            "Segments excluding repetitions", "Source words excluding repetitions"
        ].eachWithIndex { h, idx ->
            def c = hdr.createCell(idx)
            c.setCellValue(h)
            c.setCellStyle(bold)
        }

        String previousField = null
        results.each { res ->
            Row row = sheet.createRow(r++)
            row.createCell(0).setCellValue(res.field == previousField ? "" : res.field.toString())
            row.createCell(1).setCellValue(res.status.toString())
            row.createCell(2).setCellValue((double) res.segsIncl)
            row.createCell(3).setCellValue((double) res.wordsIncl)
            row.createCell(4).setCellValue((double) res.segsExcl)
            row.createCell(5).setCellValue((double) res.wordsExcl)
            previousField = res.field
        }

        for (int c = 0; c < 6; c++) {
            sheet.autoSizeColumn(c)
        }
        Files.newOutputStream(outFile).withCloseable { os ->
            wb.write(os)
        }
    } finally {
        wb.close()
    }
}

String buildHtmlTable(List<Map> results) {
    StringBuilder sb = new StringBuilder()
    sb.append("<br><br><table border='1' cellspacing='0' cellpadding='4'>")
    sb.append("<tr><th>Match field</th><th>Status</th><th>Segs (incl)</th><th>Words (incl)</th><th>Segs (excl)</th><th>Words (excl)</th></tr>")
    String previousField = null
    results.each { r ->
        String f = (r.field == previousField) ? "" : escapeHtml(r.field.toString())
        sb.append("<tr>")
        sb.append("<td>").append(f).append("</td>")
        sb.append("<td>").append(escapeHtml(r.status.toString())).append("</td>")
        sb.append("<td align='right'>").append(r.segsIncl).append("</td>")
        sb.append("<td align='right'>").append(r.wordsIncl).append("</td>")
        sb.append("<td align='right'>").append(r.segsExcl).append("</td>")
        sb.append("<td align='right'>").append(r.wordsExcl).append("</td>")
        sb.append("</tr>")
        previousField = r.field
    }
    sb.append("</table>")
    return sb.toString()
}

String escapeHtml(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
