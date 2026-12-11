package org.truetranslation.omegat.tabularexport.core;

import org.omegat.core.data.IProject;
import org.omegat.core.data.ProjectProperties;
import org.omegat.gui.editor.IEditorFilter;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.export.*;
import org.truetranslation.omegat.tabularexport.model.ColumnSpec;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;
import org.truetranslation.omegat.tabularexport.model.ExportScope;
import org.truetranslation.omegat.tabularexport.model.FallbackNotice;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class ExportService {
    private static final int MAX_RANGE_LABEL = 60;

    public static final class ExportResult {
        public final int exportedSegments;
        public final int translatedCount;
        public final int untranslatedCount;
        public final int emptyCount;
        public final int skippedTagOnlyCount;
        public final Path outputPath;
        public final List<FallbackNotice> fallbacks;
        public final String extraInfoHtml;

        public ExportResult(
            int exportedSegments, int translatedCount, int untranslatedCount,
            int emptyCount, int skippedTagOnlyCount,
            Path outputPath, List<FallbackNotice> fallbacks,
            String extraInfoHtml
        ) {
            this.exportedSegments = exportedSegments;
            this.translatedCount = translatedCount;
            this.untranslatedCount = untranslatedCount;
            this.emptyCount = emptyCount;
            this.skippedTagOnlyCount = skippedTagOnlyCount;
            this.outputPath = outputPath;
            this.fallbacks = fallbacks;
            this.extraInfoHtml = extraInfoHtml;
        }
    }

    public Map<String, TabularExporter> getAvailableExporters(Path projectRoot) {
        Map<String, TabularExporter> map = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        register(map, CsvTsvExporter.csv());
        register(map, CsvTsvExporter.tsv());
        register(map, new XlsxExporter());
        register(map, new OdsExporter());
        register(map, new PlainTextExporter());
        register(map, new XliffExporter());
        for (TabularExporter custom : GroovyExporterLoader.loadAll(projectRoot)) {
            register(map, custom);
        }
        return map;
    }

    private void register(Map<String, TabularExporter> map, TabularExporter exporter) {
        map.put(exporter.getId().toLowerCase(), exporter);
    }

    public ExportResult runExport(IProject project, ExportConfig config, String currentFile, IEditorFilter activeFilter, boolean strict) throws IOException {
        ProjectProperties props = project.getProjectProperties();
        Path projectRoot = Paths.get(props.getProjectRoot());
        String projectName = projectRoot.getFileName().toString();
        String srcLang = props.getSourceLanguage().getLanguage();
        String tgtLang = props.getTargetLanguage().getLanguage();
        String srcLangFull = props.getSourceLanguage().toString();
        String tgtLangFull = props.getTargetLanguage().toString();

        List<ColumnSpec> enabledSpecs = config.getEnabledColumnSpecs();

        List<FallbackNotice> fallbacks = new ArrayList<>();
        Map<String, TabularExporter> exporters = getAvailableExporters(projectRoot);
        TabularExporter exporter = exporters.get(config.getFormat().toLowerCase());
        if (exporter == null) {
            exporter = exporters.get("tsv");
            fallbacks.add(new FallbackNotice("EXPORTER_MISSING",
                Messages.format("fallback.exporterMissing", config.getFormat(), exporter.getId())));
        }

        boolean requiresColumns = exporter.getSupportedFields() == null || !exporter.getSupportedFields().isEmpty();
        if (requiresColumns && enabledSpecs.isEmpty()) {
            throw new ExportValidationException(Messages.plain("msg.noColumnsSelected"));
        }

        ExportLayout effectiveLayout = config.getLayout();
        if (!exporter.getSupportedLayouts().contains(effectiveLayout)) {
            ExportLayout fallbackLayout = exporter.getSupportedLayouts().contains(ExportLayout.PER_FILE)
                ? ExportLayout.PER_FILE
                : ExportLayout.FLAT;
            fallbacks.add(new FallbackNotice("LAYOUT_DOWNGRADED",
                Messages.format("fallback.layoutDowngraded", exporter.getLabel(), fallbackLayout.getLabel())));
            effectiveLayout = fallbackLayout;
        }

        SegmentExtractor.ExtractionResult extracted =
            new SegmentExtractor().extract(project, config, currentFile, activeFilter, effectiveLayout);
        fallbacks.addAll(extracted.fallbacks);

        List<Integer> exported = extracted.exportedSorted;
        int width = Integer.toString(Math.max(1, extracted.totalSegments)).length();
        String rangeStr = RangeParser.format(exported, 0);
        String rangeLz = RangeParser.format(exported, width);
        if (config.getScope() == ExportScope.RANGE && rangeStr.length() > MAX_RANGE_LABEL && !exported.isEmpty()) {
            int first = exported.get(0);
            int last = exported.get(exported.size() - 1);
            rangeStr = first + "-" + last + "+";
            rangeLz = RangeParser.pad(first, width) + "-" + RangeParser.pad(last, width) + "+";
            fallbacks.add(new FallbackNotice("RANGE_TRUNCATED", Messages.format("fallback.rangeTruncated", rangeStr)));
        }

        Map<String, TemplateVariables.VariableInfo> vars = TemplateVariables.build(props, true, rangeStr, rangeLz);

        List<ExportContext.ResolvedColumn> resolvedCols = new ArrayList<>();
        for (ColumnSpec spec : enabledSpecs) {
            String resolvedHeader = TemplateVariables.resolve(spec.getHeaderTemplate(), vars);
            resolvedCols.add(new ExportContext.ResolvedColumn(spec.getField(), resolvedHeader));
        }

        String template = config.getFilenameTemplate();
        String resolvedName = TemplateVariables.resolve(template, vars).trim();
        String baseName = FilenameUtils.sanitize(resolvedName);
        if (resolvedName.isEmpty() || baseName.isEmpty()) {
            throw new ExportValidationException(Messages.format("msg.emptyFilename", template));
        }
        if (!baseName.equals(resolvedName)) {
            fallbacks.add(new FallbackNotice("FILENAME_NORMALIZED",
                Messages.format("fallback.filenameNormalized", resolvedName, baseName)));
        }

        if (strict && !fallbacks.isEmpty()) {
            throw new IOException(Messages.format("cli.strictAbort", fallbacks.get(0).getMessage()));
        }

        Path outBase = Paths.get(config.getOutputDir());
        if (!outBase.isAbsolute()) outBase = projectRoot.resolve(outBase);

        Path outputPath = (effectiveLayout == ExportLayout.PER_FILE)
            ? outBase.resolve(baseName)
            : outBase.resolve(baseName + "." + exporter.getExtension());

        ExportContext ctx = new ExportContext(
            projectName, srcLang, tgtLang, srcLangFull, tgtLangFull,
            resolvedCols, extracted.rows, extracted.rowsByFile,
            extracted.skippedTagOnlySegments, outputPath, effectiveLayout, config
        );
        exporter.export(ctx);
        fallbacks.addAll(ctx.getExtraNotices());

        int translated = 0;
        int untranslated = 0;
        int empty = 0;
        for (ExportRow r : extracted.rows) {
            if (r.getTranslationState() == ExportRow.TranslationState.UNTRANSLATED) untranslated++;
            else if (r.getTranslationState() == ExportRow.TranslationState.EMPTY) { translated++; empty++; }
            else translated++;
        }

        return new ExportResult(
            extracted.rows.size(), translated, untranslated, empty,
            extracted.skippedTagOnlySegments.size(), outputPath, fallbacks,
            ctx.getExtraInfoHtml()
        );
    }
}
