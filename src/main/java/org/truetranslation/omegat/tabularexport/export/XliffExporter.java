package org.truetranslation.omegat.tabularexport.export;

import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.core.ExportValidationException;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;
import org.truetranslation.omegat.tabularexport.model.FallbackNotice;
import org.truetranslation.omegat.tabularexport.model.XliffOptions;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class XliffExporter implements TabularExporter {
    @Override public String getId() { return "xliff"; }
    @Override public String getLabel() { return "XLIFF 1.2 (.xlf)"; }
    @Override public String getExtension() { return "xlf"; }
    @Override public Set<ExportLayout> getSupportedLayouts() {
        return EnumSet.of(ExportLayout.FLAT, ExportLayout.PER_FILE);
    }

    @Override
    public void export(ExportContext ctx) throws IOException {
        ExportConfig cfg = ctx.getConfig();
        XliffOptions opts = cfg.getXliffOptions();
        String srcLang = opts.isLowercaseLangs() ? ctx.getSourceLangFull().toLowerCase(Locale.ROOT) : ctx.getSourceLangFull();
        String tgtLang = opts.isLowercaseLangs() ? ctx.getTargetLangFull().toLowerCase(Locale.ROOT) : ctx.getTargetLangFull();

        Stats stats = new Stats();
        stats.ignored = ctx.getSkippedTagOnlySegments().size();

        if (ctx.getLayout() == ExportLayout.PER_FILE) {
            Files.createDirectories(ctx.getOutputPath());
            for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                String safeName = entry.getKey().replaceAll("[/\\\\]", "_") + ".xlf";
                Path outFile = ctx.getOutputPath().resolve(safeName);
                Map<String, List<ExportRow>> single = Collections.singletonMap(entry.getKey(), entry.getValue());
                writeXliff(outFile, single, srcLang, tgtLang, cfg, opts, false, stats);
            }
            if (opts.isRainbowEnabled()) {
                Path rnbPath = ctx.getOutputPath().resolve(ctx.getOutputPath().getFileName().toString() + ".xlf2tmx.rnb");
                writeRainbow(rnbPath, srcLang, tgtLang, opts.isRainbowApprovedOnly());
            }
        } else {
            writeXliff(ctx.getOutputPath(), ctx.getRowsByFile(), srcLang, tgtLang, cfg, opts, opts.isFilenameMarkerUnit(), stats);
            if (opts.isRainbowEnabled()) {
                String xlfName = ctx.getOutputPath().getFileName().toString();
                String base = xlfName.endsWith(".xlf") ? xlfName.substring(0, xlfName.length() - 4) : xlfName;
                Path rnbPath = ctx.getOutputPath().resolveSibling(base + ".xlf2tmx.rnb");
                writeRainbow(rnbPath, srcLang, tgtLang, opts.isRainbowApprovedOnly());
            }
        }

        int processed = stats.written + stats.ignored;
        ctx.addNotice(new FallbackNotice("XLIFF_STATS",
            Messages.format("xliff.notice.stats", processed, stats.translated, stats.untranslated, stats.empty, stats.written, stats.ignored)));
    }

    private void writeXliff(
        Path target, Map<String, List<ExportRow>> rowsByFile,
        String srcLang, String tgtLang, ExportConfig cfg, XliffOptions opts,
        boolean includeFilenameMarker, Stats stats
    ) throws IOException {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        String xmlSpaceAttr = opts.isPreserveSpace() ? " xml:space=\"preserve\"" : "";

        try (BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            w.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            w.write("<xliff xmlns=\"urn:oasis:names:tc:xliff:document:1.2\" version=\"1.2\">\n");

            for (Map.Entry<String, List<ExportRow>> fileEntry : rowsByFile.entrySet()) {
                String filePath = fileEntry.getKey();
                validateXmlChars(filePath, 0);
                String escFilePath = escapeXml(filePath);

                w.write("  <file original=\"" + escFilePath + "\" source-language=\"" + escapeXml(srcLang)
                    + "\" target-language=\"" + escapeXml(tgtLang) + "\" datatype=\"x-application/x-tmx+xml\">\n");
                w.write("    <body>\n");

                if (includeFilenameMarker) {
                    w.write("      <trans-unit id=\"0\" approved=\"yes\">\n");
                    w.write("        <source xml:lang=\"" + escapeXml(srcLang) + "\"><ph id=\"filename\">==FILENAME: \""
                        + escFilePath + "\"==</ph></source>\n");
                    w.write("        <target xml:lang=\"" + escapeXml(tgtLang) + "\" state=\"final\"><ph id=\"filename\">==FILENAME: \""
                        + escFilePath + "\"==</ph></target>\n");
                    w.write("      </trans-unit>\n");
                }

                for (ExportRow row : fileEntry.getValue()) {
                    int segNum = row.getSegmentNumber();
                    String rawSrc = row.getRawSource();
                    String effTgt = row.getEffectiveTarget();
                    String segId = row.get(ExportField.SEGMENT_ID);
                    String comment = row.get(ExportField.COMMENT);
                    String note = row.get(ExportField.NOTE);

                    validateXmlChars(rawSrc, segNum);
                    validateXmlChars(effTgt, segNum);
                    validateXmlChars(segId, segNum);
                    validateXmlChars(comment, segNum);
                    validateXmlChars(note, segNum);

                    Map<String, Integer> tagIds = new LinkedHashMap<>();
                    for (String pp : row.getProtectedParts()) {
                        if (!pp.isEmpty() && !tagIds.containsKey(pp)) {
                            tagIds.put(pp, tagIds.size());
                        }
                    }

                    String wrappedSrc = wrapTagsSinglePass(rawSrc, tagIds);
                    String wrappedTgt = wrapTagsSinglePass(effTgt, tagIds);

                    ExportRow.TranslationState state = row.getTranslationState();
                    boolean writeTarget;
                    String approvedAttr = "";
                    String stateAttrs;
                    if (state == ExportRow.TranslationState.UNTRANSLATED) {
                        stats.untranslated++;
                        writeTarget = cfg.isUntranslatedSubEnabled();
                        stateAttrs = "state=\"needs-translation\" state-qualifier=\"x-untranslated-omegat\"";
                    } else {
                        stats.translated++;
                        if (state == ExportRow.TranslationState.EMPTY) {
                            stats.empty++;
                        }
                        writeTarget = true;
                        approvedAttr = " approved=\"yes\"";
                        StringBuilder sb = new StringBuilder();
                        String tState = opts.getTranslatedState();
                        if (!tState.isEmpty()) {
                            sb.append("state=\"").append(escapeXml(tState)).append("\"");
                        }
                        String tQual = opts.getTranslatedStateQualifier();
                        if (!tQual.isEmpty()) {
                            if (sb.length() > 0) sb.append(" ");
                            sb.append("state-qualifier=\"").append(escapeXml(tQual)).append("\"");
                        }
                        stateAttrs = sb.toString();
                    }

                    String resnameAttr = !segId.isEmpty() ? " resname=\"" + escapeXml(segId) + "\"" : "";
                    w.write("      <trans-unit id=\"" + segNum + "\"" + resnameAttr + xmlSpaceAttr + approvedAttr + ">\n");
                    w.write("        <source xml:lang=\"" + escapeXml(srcLang) + "\">" + wrappedSrc + "</source>\n");
                    w.write("        <seg-source><mrk mid=\"0\" mtype=\"seg\">" + wrappedSrc + "</mrk></seg-source>\n");
                    if (writeTarget) {
                        String targetStatePart = stateAttrs.isEmpty() ? "" : " " + stateAttrs;
                        w.write("        <target" + targetStatePart + " xml:lang=\"" + escapeXml(tgtLang)
                            + "\"><mrk mid=\"0\" mtype=\"seg\">" + wrappedTgt + "</mrk></target>\n");
                    }
                    if (!comment.isEmpty()) {
                        w.write("        <note from=\"" + escapeXml(opts.getCommentNoteFrom()) + "\">" + escapeXml(comment) + "</note>\n");
                    }
                    if (!note.isEmpty()) {
                        w.write("        <note from=\"" + escapeXml(opts.getNoteNoteFrom()) + "\">" + escapeXml(note) + "</note>\n");
                    }
                    w.write("      </trans-unit>\n");
                    stats.written++;
                }

                w.write("    </body>\n");
                w.write("  </file>\n");
            }

            w.write("</xliff>\n");
        }
    }

    private static String wrapTagsSinglePass(String text, Map<String, Integer> tagIds) {
        if (text == null || text.isEmpty()) return "";
        if (tagIds.isEmpty()) return escapeXml(text);

        List<String> sortedKeys = new ArrayList<>(tagIds.keySet());
        sortedKeys.sort((a, b) -> Integer.compare(b.length(), a.length()));
        StringBuilder patSb = new StringBuilder();
        for (int i = 0; i < sortedKeys.size(); i++) {
            if (i > 0) patSb.append("|");
            patSb.append(Pattern.quote(sortedKeys.get(i)));
        }
        Pattern p = Pattern.compile(patSb.toString());
        Matcher m = p.matcher(text);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (m.find()) {
            out.append(escapeXml(text.substring(last, m.start())));
            String matched = m.group();
            int id = tagIds.get(matched);
            out.append("<ph id=\"").append(id).append("\">").append(escapeXml(matched)).append("</ph>");
            last = m.end();
        }
        out.append(escapeXml(text.substring(last)));
        return out.toString();
    }

    private static void validateXmlChars(String s, int segNum) throws ExportValidationException {
        if (s == null) return;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            boolean valid = (cp == 0x9 || cp == 0xA || cp == 0xD
                || (cp >= 0x20 && cp <= 0xD7FF)
                || (cp >= 0xE000 && cp <= 0xFFFD)
                || (cp >= 0x10000 && cp <= 0x10FFFF));
            if (!valid) {
                throw new ExportValidationException(
                    Messages.format("xliff.error.invalidXmlChar", segNum, String.format("U+%04X", cp)));
            }
            i += Character.charCount(cp);
        }
    }

    private static String escapeXml(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&apos;"); break;
                default: sb.append(c); break;
            }
        }
        return sb.toString();
    }

    private void writeRainbow(Path rnbPath, String srcLang, String tgtLang, boolean approvedOnly) throws IOException {
        if (rnbPath.getParent() != null) Files.createDirectories(rnbPath.getParent());
        String approved = approvedOnly ? "true" : "false";
        String content = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<rainbowProject version=\"4\">\n"
            + "    <fileSet id=\"1\">\n        <root useCustom=\"0\"></root>\n    </fileSet>\n"
            + "    <fileSet id=\"2\">\n        <root useCustom=\"0\"></root>\n    </fileSet>\n"
            + "    <fileSet id=\"3\">\n        <root useCustom=\"0\"></root>\n    </fileSet>\n"
            + "    <output>\n        <root use=\"0\"></root>\n        <subFolder use=\"0\"></subFolder>\n"
            + "        <extension use=\"1\" style=\"0\">.out</extension>\n"
            + "        <replace use=\"0\" oldText=\"\" newText=\"\"></replace>\n"
            + "        <prefix use=\"0\"></prefix>\n        <suffix use=\"0\"></suffix>\n    </output>\n"
            + "    <options sourceLanguage=\"" + escapeXml(srcLang) + "\" sourceEncoding=\"UTF-8\" targetLanguage=\""
            + escapeXml(tgtLang) + "\" targetEncoding=\"UTF-8\"></options>\n"
            + "    <parametersFolder useCustom=\"0\"></parametersFolder>\n"
            + "    <utilities xml:spaces=\"preserve\"><params id=\"currentProjectPipeline\">&lt;?xml version=\"1.0\" encoding=\"UTF-8\"?&gt;\n"
            + "&lt;rainbowPipeline version=\"1\"&gt;&lt;step class=\"net.sf.okapi.steps.common.RawDocumentToFilterEventsStep\"&gt;&lt;/step&gt;\n"
            + "&lt;step class=\"net.sf.okapi.steps.codesremoval.CodesRemovalStep\"&gt;#v1\n"
            + "stripSource.b=true\nstripTarget.b=true\nmode.i=0\nincludeNonTranslatable.b=true\nreplaceWithSpace.b=false&lt;/step&gt;\n"
            + "&lt;step class=\"net.sf.okapi.steps.formatconversion.FormatConversionStep\"&gt;#v1\n"
            + "singleOutput.b=false\nautoExtensions.b=true\ntargetStyle.i=0\noutputPath=\noutputFormat=tmx\n"
            + "useGenericCodes.b=false\nskipEntriesWithoutText.b=true\napprovedEntriesOnly.b=" + approved + "\n"
            + "overwriteSameSource.b=false&lt;/step&gt;\n"
            + "&lt;step class=\"net.sf.okapi.steps.common.FilterEventsToRawDocumentStep\"&gt;&lt;/step&gt;\n"
            + "&lt;/rainbowPipeline>\n"
            + "</params></utilities>\n"
            + "</rainbowProject>\n";
        Files.writeString(rnbPath, content, StandardCharsets.UTF_8);
    }

    private static final class Stats {
        int translated;
        int untranslated;
        int empty;
        int written;
        int ignored;
    }
}
