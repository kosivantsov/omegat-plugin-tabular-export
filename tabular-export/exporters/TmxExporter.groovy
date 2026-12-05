import org.omegat.core.Core
import org.omegat.util.StaticUtils
import org.truetranslation.omegat.tabularexport.core.ExportContext
import org.truetranslation.omegat.tabularexport.model.ExportField
import org.truetranslation.omegat.tabularexport.model.ExportLayout
import org.truetranslation.omegat.tabularexport.model.ExportRow

import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Properties
import java.util.TimeZone

Properties loadMsgs() {
    Properties p = new Properties()
    String lang = Locale.getDefault().getLanguage()
    String configDir = StaticUtils.getConfigDir()
    Path baseDir = (configDir != null && !configDir.isEmpty())
        ? Paths.get(configDir, "tabular-export", "exporters")
        : Paths.get(System.getProperty("user.home"), ".omegat", "tabular-export", "exporters")
    for (String name : ["TmxExporter.properties", "TmxExporter_" + lang + ".properties"]) {
        Path f = baseDir.resolve(name)
        if (Files.isRegularFile(f)) {
            Files.newInputStream(f).withCloseable { ins ->
                p.load(new InputStreamReader(ins, StandardCharsets.UTF_8))
            }
        }
    }
    return p
}

msgs = loadMsgs()
String msg(String key, String fallback) {
    return msgs.getProperty(key, fallback)
}

ALT_KEEP = msg("opt.altMode.keep", "Keep as-is")
ALT_REWRITE = msg("opt.altMode.rewrite", "Rewrite binding properties")
ALT_DISCARD = msg("opt.altMode.discard", "Discard alternative translations")
ALT_MAKE_ALL = msg("opt.altMode.makeAll", "Make all translations alternative")
BIND_ID = msg("opt.altBinding.id", "Segment ID (fallback to prev/next)")
BIND_PREV_NEXT = msg("opt.altBinding.prevNext", "prev/next")

meta = [
    id       : "tmx",
    label    : msg("label", "TMX 1.4 (.tmx)"),
    extension: "tmx",
    layouts  : ["FLAT", "PER_FILE"],
    fields   : [
        "source", "target", "note", "comment",
        "creator", "creation_date", "changer", "change_date",
        "origin", "linked"
    ],
    headers: false,
    options  : [
        [key: "segtype", type: "choice", label: msg("opt.segtype.label", "Segment type (segtype)"), choices: ["sentence", "paragraph"], default: "sentence"],
        [key: "altMode", type: "choice", label: msg("opt.altMode.label", "Alternative translations"), choices: [
            ALT_KEEP, ALT_REWRITE, ALT_DISCARD, ALT_MAKE_ALL
        ], default: ALT_KEEP],
        [key: "altIncludeFile", type: "boolean", label: msg("opt.altIncludeFile.label", "Include source file name to identify alternative translations"), default: true,
         visibleWhen: [key: "altMode", values: [ALT_REWRITE, ALT_MAKE_ALL]]],
        [key: "altBinding", type: "choice", label: msg("opt.altBinding.label", "Binding property"), choices: [
            BIND_ID, BIND_PREV_NEXT
        ], default: BIND_ID,
         visibleWhen: [key: "altMode", values: [ALT_REWRITE, ALT_MAKE_ALL]]]
    ]
]

Map<Integer, String[]> buildNeighbourIndex() {
    Map<Integer, String[]> idx = new HashMap<>()
    def project = Core.getProject()
    if (project == null) return idx
    for (def fi : project.getProjectFiles()) {
        def es = fi.entries
        for (int i = 0; i < es.size(); i++) {
            String prev = i > 0 ? es.get(i - 1).getSrcText() : ""
            String next = i + 1 < es.size() ? es.get(i + 1).getSrcText() : ""
            idx.put(es.get(i).entryNum(), [prev, next] as String[])
        }
    }
    return idx
}

String reconstructedContext(ExportRow row, boolean prev) {
    String v = row.get(prev ? ExportField.CONTEXT_PREV : ExportField.CONTEXT_NEXT)
    if (v != null && !v.isEmpty()) return v
    String[] n = neighbours.get(row.getSegmentNumber())
    return n != null ? n[prev ? 0 : 1] : ""
}

void export(ExportContext ctx) throws IOException {
    String srcLang = ctx.getSourceLangFull()
    String tgtLang = ctx.getTargetLangFull()
    boolean includeUntranslated = ctx.getConfig().isUntranslatedSubEnabled()
    String segtype = ctx.getCustomOption("segtype", "sentence")
    String altMode = ctx.getCustomOption("altMode", ALT_KEEP)
    boolean altIncludeFile = ctx.getCustomBooleanOption("altIncludeFile", true)
    String altBinding = ctx.getCustomOption("altBinding", BIND_ID)

    neighbours = buildNeighbourIndex()

    Set<ExportField> enabledFields = EnumSet.noneOf(ExportField.class)
    for (ExportContext.ResolvedColumn col : ctx.getColumns()) {
        enabledFields.add(col.field)
    }

    if (ctx.getLayout() == ExportLayout.PER_FILE) {
        Files.createDirectories(ctx.getOutputPath())
        for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
            String safeName = entry.getKey().replaceAll("[/\\\\]", "_") + ".tmx"
            Path outFile = ctx.getOutputPath().resolve(safeName)
            writeTmx(outFile, entry.getValue(), srcLang, tgtLang, includeUntranslated, segtype, altMode, altIncludeFile, altBinding, enabledFields)
        }
    } else {
        writeTmx(ctx.getOutputPath(), ctx.getRows(), srcLang, tgtLang, includeUntranslated, segtype, altMode, altIncludeFile, altBinding, enabledFields)
    }
}

void writeTmx(Path target, List<ExportRow> rows, String srcLang, String tgtLang, boolean includeUntranslated,
              String segtype, String altMode, boolean altIncludeFile, String altBinding,
              Set<ExportField> enabledFields) throws IOException {
    if (target.getParent() != null) {
        Files.createDirectories(target.getParent())
    }

    Set<String> seenKeys = new HashSet<>()

    Files.newBufferedWriter(target, StandardCharsets.UTF_8).withWriter { w ->
        w.write('<?xml version="1.0" encoding="UTF-8"?>\n')
        w.write('<!DOCTYPE tmx SYSTEM "tmx14.dtd">\n')
        w.write('<tmx version="1.4">\n')
        w.write('  <header creationtool="Export OmegaT project" creationtoolversion="1.0" segtype="' + escapeXml(segtype) + '" o-tmf="OmegaT TMX" adminlang="en-US" srclang="' + escapeXml(srcLang) + '" datatype="plaintext"/>\n')
        w.write('  <body>\n')

        for (ExportRow row : rows) {
            if (row.getTranslationState() == ExportRow.TranslationState.UNTRANSLATED && !includeUntranslated) {
                continue
            }

            boolean isAlt = isTrue(row.get(ExportField.IS_ALTERNATIVE))
            if (ALT_DISCARD.equals(altMode) && isAlt) {
                continue
            }

            List<Map.Entry<String, String>> bindingProps = new ArrayList<>()
            if (ALT_KEEP.equals(altMode)) {
                if (isAlt) {
                    addIfNotEmpty(bindingProps, "file", firstNonEmpty(row.get(ExportField.FILE_PATH), row.get(ExportField.FILE_NAME)))
                    addIfNotEmpty(bindingProps, "id", row.get(ExportField.SEGMENT_ID))
                    addIfNotEmpty(bindingProps, "prev", row.get(ExportField.CONTEXT_PREV))
                    addIfNotEmpty(bindingProps, "next", row.get(ExportField.CONTEXT_NEXT))
                }
            } else if ((ALT_REWRITE.equals(altMode) && isAlt) || ALT_MAKE_ALL.equals(altMode)) {
                if (altIncludeFile) {
                    addIfNotEmpty(bindingProps, "file", firstNonEmpty(row.get(ExportField.FILE_PATH), row.get(ExportField.FILE_NAME)))
                }
                String segId = row.get(ExportField.SEGMENT_ID)
                if (BIND_ID.equals(altBinding) && segId != null && !segId.trim().isEmpty()) {
                    bindingProps.add(new AbstractMap.SimpleEntry<>("id", segId))
                } else {
                    bindingProps.add(new AbstractMap.SimpleEntry<>("prev", reconstructedContext(row, true)))
                    bindingProps.add(new AbstractMap.SimpleEntry<>("next", reconstructedContext(row, false)))
                }
            }

            String src = row.get(ExportField.SOURCE)
            String tgt = row.get(ExportField.TARGET)
            String dedupKey = (src != null ? src : "") + "\u0000" + (tgt != null ? tgt : "") + "\u0000" + bindingProps.toString()
            if (!seenKeys.add(dedupKey)) {
                continue
            }

            StringBuilder tuAttrs = new StringBuilder()
            if (enabledFields.contains(ExportField.CREATOR)) {
                String creator = row.get(ExportField.CREATOR)
                if (creator != null && !creator.isEmpty()) tuAttrs.append(' creationid="').append(escapeXml(creator)).append('"')
            }
            if (enabledFields.contains(ExportField.CREATION_DATE)) {
                String cdate = formatTmxDate(row.getTimestamp(ExportField.CREATION_DATE))
                if (!cdate.isEmpty()) tuAttrs.append(' creationdate="').append(escapeXml(cdate)).append('"')
            }
            if (enabledFields.contains(ExportField.CHANGER)) {
                String changer = row.get(ExportField.CHANGER)
                if (changer != null && !changer.isEmpty()) tuAttrs.append(' changeid="').append(escapeXml(changer)).append('"')
            }
            if (enabledFields.contains(ExportField.CHANGE_DATE)) {
                String chdate = formatTmxDate(row.getTimestamp(ExportField.CHANGE_DATE))
                if (!chdate.isEmpty()) tuAttrs.append(' changedate="').append(escapeXml(chdate)).append('"')
            }

            w.write('    <tu' + tuAttrs.toString() + '>\n')

            for (Map.Entry<String, String> prop : bindingProps) {
                w.write('      <prop type="' + escapeXml(prop.getKey()) + '">' + escapeXml(stripInvalidXmlChars(prop.getValue())) + '</prop>\n')
            }

            if (enabledFields.contains(ExportField.ORIGIN)) {
                String origin = row.get(ExportField.ORIGIN)
                if (origin != null && !origin.isEmpty()) {
                    w.write('      <prop type="origin">' + escapeXml(stripInvalidXmlChars(origin)) + '</prop>\n')
                }
            }
            if (enabledFields.contains(ExportField.LINKED)) {
                String linked = row.get(ExportField.LINKED)
                if (linked != null && !linked.isEmpty()) {
                    w.write('      <prop type="x-' + escapeXml(linked.toLowerCase()) + '">true</prop>\n')
                }
            }

            if (enabledFields.contains(ExportField.NOTE)) {
                String note = row.get(ExportField.NOTE)
                if (note != null && !note.isEmpty()) {
                    w.write('      <note>' + escapeXml(stripInvalidXmlChars(note)) + '</note>\n')
                }
            }
            if (enabledFields.contains(ExportField.COMMENT)) {
                String comment = row.get(ExportField.COMMENT)
                if (comment != null && !comment.isEmpty()) {
                    w.write('      <note>' + escapeXml(stripInvalidXmlChars(comment)) + '</note>\n')
                }
            }

            w.write('      <tuv xml:lang="' + escapeXml(srcLang) + '"><seg>' + escapeXml(stripInvalidXmlChars(src)) + '</seg></tuv>\n')
            w.write('      <tuv xml:lang="' + escapeXml(tgtLang) + '"><seg>' + escapeXml(stripInvalidXmlChars(tgt)) + '</seg></tuv>\n')
            w.write('    </tu>\n')
        }

        w.write('  </body>\n')
        w.write('</tmx>\n')
    }
}

void addIfNotEmpty(List<Map.Entry<String, String>> list, String key, String val) {
    if (val != null && !val.trim().isEmpty()) {
        list.add(new AbstractMap.SimpleEntry<>(key, val))
    }
}

String firstNonEmpty(String a, String b) {
    if (a != null && !a.trim().isEmpty()) return a
    return b
}

boolean isTrue(String val) {
    return val != null && ("true".equalsIgnoreCase(val.trim()) || "yes".equalsIgnoreCase(val.trim()) || "1".equals(val.trim()))
}

String formatTmxDate(long ts) {
    if (ts <= 0) return ""
    SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'")
    f.setTimeZone(TimeZone.getTimeZone("UTC"))
    return f.format(new Date(ts))
}

String stripInvalidXmlChars(String s) {
    if (s == null || s.isEmpty()) return ""
    StringBuilder sb = new StringBuilder(s.length())
    int i = 0
    while (i < s.length()) {
        int cp = s.codePointAt(i)
        boolean valid = (cp == 0x9 || cp == 0xA || cp == 0xD
            || (cp >= 0x20 && cp <= 0xD7FF)
            || (cp >= 0xE000 && cp <= 0xFFFD)
            || (cp >= 0x10000 && cp <= 0x10FFFF))
        if (valid) {
            sb.appendCodePoint(cp)
        }
        i += Character.charCount(cp)
    }
    return sb.toString()
}

String escapeXml(String s) {
    if (s == null || s.isEmpty()) return ""
    StringBuilder sb = new StringBuilder(s.length())
    for (int i = 0; i < s.length(); i++) {
        char c = s.charAt(i)
        switch (c) {
            case '&': sb.append("&amp;"); break
            case '<': sb.append("&lt;"); break
            case '>': sb.append("&gt;"); break
            case '"': sb.append("&quot;"); break
            case '\'': sb.append("&apos;"); break
            default: sb.append(c); break
        }
    }
    return sb.toString()
}
