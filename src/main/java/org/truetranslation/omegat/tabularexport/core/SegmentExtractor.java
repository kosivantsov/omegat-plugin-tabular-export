package org.truetranslation.omegat.tabularexport.core;

import org.omegat.core.data.IProject;
import org.omegat.core.data.ProtectedPart;
import org.omegat.core.data.SourceTextEntry;
import org.omegat.core.data.TMXEntry;
import org.omegat.gui.editor.IEditorFilter;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;
import org.truetranslation.omegat.tabularexport.model.ExportScope;
import org.truetranslation.omegat.tabularexport.model.FallbackNotice;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

public class SegmentExtractor {

    public static final class ExtractionResult {
        public final List<ExportRow> rows;
        public final Map<String, List<ExportRow>> rowsByFile;
        public final List<FallbackNotice> fallbacks;
        public final List<Integer> exportedSorted;
        public final Set<Integer> skippedTagOnlySegments;
        public final int totalSegments;

        public ExtractionResult(List<ExportRow> rows, Map<String, List<ExportRow>> rowsByFile,
                                List<FallbackNotice> fallbacks, List<Integer> exportedSorted,
                                Set<Integer> skippedTagOnlySegments, int totalSegments) {
            this.rows = rows;
            this.rowsByFile = rowsByFile;
            this.fallbacks = fallbacks;
            this.exportedSorted = exportedSorted;
            this.skippedTagOnlySegments = skippedTagOnlySegments;
            this.totalSegments = totalSegments;
        }
    }

    public ExtractionResult extract(IProject project, ExportConfig config, String currentFile,
                                    IEditorFilter activeFilter, ExportLayout effectiveLayout) throws IOException {
        List<FallbackNotice> fallbacks = new ArrayList<>();
        int totalSegments = project.getAllEntries().size();
        String fullRange = totalSegments > 0 ? ("1-" + totalSegments) : "0";

        ExportScope scope = config.getScope();
        LinkedHashSet<Integer> wanted = null;

        if (scope == ExportScope.CURRENT_FILE && (currentFile == null || currentFile.isEmpty())) {
            fallbacks.add(new FallbackNotice("NO_CURRENT_FILE", Messages.format("fallback.noCurrentFile")));
            scope = ExportScope.WHOLE_PROJECT;
        } else if (scope == ExportScope.RANGE) {
            if (RangeParser.isBlank(config.getRange())) {
                fallbacks.add(new FallbackNotice("RANGE_EMPTY", Messages.format("fallback.rangeEmpty", fullRange)));
                scope = ExportScope.WHOLE_PROJECT;
            } else {
                String shown = config.getRange().trim();
                List<int[]> items = RangeParser.parse(shown);
                wanted = RangeParser.resolve(items, totalSegments, shown, fallbacks);
            }
        }

        boolean useFilter = config.isOnlyFiltered();
        if (useFilter && activeFilter == null) {
            fallbacks.add(new FallbackNotice("NO_FILTER", Messages.format("fallback.noFilter")));
            useFilter = false;
        }

        boolean typedOrder = scope == ExportScope.RANGE && effectiveLayout == ExportLayout.FLAT;
        Map<Integer, ExportRow> bySeg = typedOrder ? new HashMap<>() : null;

        SimpleDateFormat dateFmt = new SimpleDateFormat(config.getDateFormat());
        List<ExportRow> allRows = new ArrayList<>();
        Map<String, List<ExportRow>> byFile = new LinkedHashMap<>();
        Set<Integer> skippedTagOnly = new HashSet<>();

        for (IProject.FileInfo fi : project.getProjectFiles()) {
            String filePath = fi.filePath;
            if (scope == ExportScope.CURRENT_FILE && !filePath.equals(currentFile)) {
                continue;
            }
            for (SourceTextEntry ste : fi.entries) {
                int segNum = ste.entryNum();
                if (scope == ExportScope.RANGE && !wanted.contains(segNum)) {
                    continue;
                }
                if (useFilter && !activeFilter.allowed(ste)) {
                    continue;
                }
                if (config.isSkipTagOnly() && isTagOnly(ste)) {
                    skippedTagOnly.add(segNum);
                    continue;
                }
                ExportRow row = buildRow(project, ste, filePath, config, dateFmt);
                allRows.add(row);
                byFile.computeIfAbsent(filePath, k -> new ArrayList<>()).add(row);
                if (typedOrder) bySeg.put(segNum, row);
            }
        }

        if (!skippedTagOnly.isEmpty()) {
            fallbacks.add(new FallbackNotice("SKIPPED_TAG_ONLY",
                Messages.format("fallback.skippedTagOnly", skippedTagOnly.size())));
        }

        List<ExportRow> finalRows = allRows;
        if (typedOrder) {
            finalRows = new ArrayList<>();
            for (Integer n : wanted) {
                ExportRow r = bySeg.get(n);
                if (r != null) finalRows.add(r);
            }
        }

        List<Integer> sorted = allRows.stream().map(ExportRow::getSegmentNumber).sorted().collect(Collectors.toList());
        return new ExtractionResult(finalRows, byFile, fallbacks, sorted, skippedTagOnly, totalSegments);
    }

    private static boolean isTagOnly(SourceTextEntry ste) {
        String rawSrc = ste.getSrcText();
        StringBuilder allTags = new StringBuilder();
        for (ProtectedPart pp : ste.getProtectedParts()) {
            allTags.append(pp.getTextInSourceSegment());
        }
        return rawSrc.equals(allTags.toString());
    }

    private ExportRow buildRow(IProject project, SourceTextEntry ste, String filePath, ExportConfig config, SimpleDateFormat dateFmt) {
        TMXEntry tmx = project.getTranslationInfo(ste);
        String rawSrc = ste.getSrcText();
        String rawTgt = (tmx != null) ? tmx.translation : null;

        boolean isEmptyTrans = (rawTgt != null && rawTgt.isEmpty());
        boolean isUntranslated = (rawTgt == null);
        ExportRow.TranslationState state = isUntranslated
            ? ExportRow.TranslationState.UNTRANSLATED
            : (isEmptyTrans ? ExportRow.TranslationState.EMPTY : ExportRow.TranslationState.TRANSLATED);

        List<String> protectedParts = new ArrayList<>();
        for (ProtectedPart pp : ste.getProtectedParts()) {
            protectedParts.add(pp.getTextInSourceSegment());
        }

        String src = TagProcessor.process(rawSrc, config.getTagMode(), config.getTagPlaceholder());
        String realTgt = (isUntranslated || isEmptyTrans)
            ? ""
            : TagProcessor.process(rawTgt, config.getTagMode(), config.getTagPlaceholder());

        String tgt;
        String effectiveRawTgt;
        if (isUntranslated) {
            tgt = config.isUntranslatedSubEnabled()
                ? config.getUntranslatedSubText().replace("${source}", src)
                : "";
            effectiveRawTgt = config.isUntranslatedSubEnabled()
                ? config.getUntranslatedSubText().replace("${source}", rawSrc)
                : "";
        } else if (isEmptyTrans) {
            tgt = config.isEmptySubEnabled()
                ? config.getEmptySubText().replace("${source}", src)
                : "";
            effectiveRawTgt = config.isEmptySubEnabled()
                ? config.getEmptySubText().replace("${source}", rawSrc)
                : "";
        } else {
            tgt = realTgt;
            effectiveRawTgt = rawTgt;
        }

        String status = isUntranslated
            ? Messages.plain("status.untranslated")
            : (isEmptyTrans ? Messages.plain("status.empty") : Messages.plain("status.translated"));

        String dup = ste.getDuplicate().name();
        boolean isDup = !"NONE".equals(dup);
        boolean isAlt = tmx != null && !tmx.defaultTranslation && !isUntranslated;

        StringBuilder altUniq = new StringBuilder();
        if (isUntranslated) altUniq.append("NT ");
        else if (isEmptyTrans) altUniq.append("E ");
        if ("FIRST".equals(dup)) altUniq.append("1 ");
        else if ("NEXT".equals(dup)) altUniq.append("+ ");
        if (isAlt) altUniq.append("a");

        long creationTs = (tmx != null && tmx.creationDate > 0) ? tmx.creationDate : 0L;
        long changeTs = (tmx != null && tmx.changeDate > 0) ? tmx.changeDate : 0L;

        Map<ExportField, String> vals = new EnumMap<>(ExportField.class);
        vals.put(ExportField.SEG_NUM, Integer.toString(ste.entryNum()));
        vals.put(ExportField.FILE_PATH, filePath);
        vals.put(ExportField.FILE_NAME, Paths.get(filePath).getFileName().toString());
        vals.put(ExportField.SOURCE, src);
        vals.put(ExportField.TARGET, tgt);
        vals.put(ExportField.STATUS, status);
        vals.put(ExportField.ALT_UNIQ, altUniq.toString().trim());
        vals.put(ExportField.IS_DUPLICATE, dup);
        vals.put(ExportField.IS_ALTERNATIVE, Boolean.toString(isAlt));
        vals.put(ExportField.PARAGRAPH_START, Boolean.toString(ste.isParagraphStart()));
        vals.put(ExportField.SEGMENT_ID, ste.getKey().id != null ? ste.getKey().id : "");
        vals.put(ExportField.CONTEXT_PREV, ste.getKey().prev != null ? ste.getKey().prev : "");
        vals.put(ExportField.CONTEXT_NEXT, ste.getKey().next != null ? ste.getKey().next : "");
        vals.put(ExportField.KEY_PATH, ste.getKey().path != null ? ste.getKey().path : "");
        vals.put(ExportField.NOTE, (tmx != null && tmx.note != null) ? tmx.note : "");
        vals.put(ExportField.COMMENT, ste.getComment() != null ? ste.getComment() : "");
        vals.put(ExportField.CREATOR, (tmx != null && tmx.creator != null) ? tmx.creator : "");
        vals.put(ExportField.CREATION_DATE, creationTs > 0 ? dateFmt.format(new Date(creationTs)) : "");
        vals.put(ExportField.CHANGER, (tmx != null && tmx.changer != null) ? tmx.changer : "");
        vals.put(ExportField.CHANGE_DATE, changeTs > 0 ? dateFmt.format(new Date(changeTs)) : "");
        vals.put(ExportField.LINKED, (tmx != null && tmx.linked != null) ? tmx.linked.name() : "");
        vals.put(ExportField.ORIGIN, extractOriginSafely(tmx));
        vals.put(ExportField.SRC_CHARS, Integer.toString(src.length()));
        vals.put(ExportField.TGT_CHARS, Integer.toString(realTgt.length()));
        vals.put(ExportField.SRC_WORDS, Integer.toString(countWords(src)));
        vals.put(ExportField.TGT_WORDS, Integer.toString(countWords(realTgt)));

        return new ExportRow(
            ste.entryNum(), filePath, ste.isParagraphStart(), isDup, isAlt,
            tmx != null && tmx.note != null && !tmx.note.isEmpty(),
            ste.getComment() != null && !ste.getComment().isEmpty(),
            creationTs, changeTs, state, rawSrc, rawTgt, effectiveRawTgt, protectedParts, vals
        );
    }

    private static String extractOriginSafely(TMXEntry tmx) {
        if (tmx == null) return "";
        try {
            Method m = tmx.getClass().getMethod("getOrigin");
            Object val = m.invoke(tmx);
            if (val != null) return val.toString();
        } catch (Exception ignored) {
        }
        try {
            Field f = tmx.getClass().getField("origin");
            Object val = f.get(tmx);
            if (val != null) return val.toString();
        } catch (Exception ignored) {
        }
        return "";
    }

    private static int countWords(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return s.trim().split("\\s+").length;
    }
}
