package org.truetranslation.omegat.tabularexport.core;

import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ExportContext {
    public static final class ResolvedColumn {
        public final ExportField field;
        public final String header;

        public ResolvedColumn(ExportField field, String header) {
            this.field = field;
            this.header = header;
        }

        public String getId() { return field.getKey(); }
        public String getHeader() { return header; }
    }

    private final String projectName;
    private final String sourceLang;
    private final String targetLang;
    private final List<ResolvedColumn> columns;
    private final List<ExportRow> rows;
    private final Map<String, List<ExportRow>> rowsByFile;
    private final Path outputPath;
    private final ExportLayout layout;
    private final ExportConfig config;

    public ExportContext(
        String projectName, String sourceLang, String targetLang,
        List<ResolvedColumn> columns, List<ExportRow> rows,
        Map<String, List<ExportRow>> rowsByFile, Path outputPath,
        ExportLayout layout, ExportConfig config
    ) {
        this.projectName = projectName;
        this.sourceLang = sourceLang;
        this.targetLang = targetLang;
        this.columns = Collections.unmodifiableList(columns);
        this.rows = Collections.unmodifiableList(rows);
        this.rowsByFile = Collections.unmodifiableMap(new LinkedHashMap<>(rowsByFile));
        this.outputPath = outputPath;
        this.layout = layout;
        this.config = config;
    }

    public String getProjectName() { return projectName; }
    public String getSourceLang() { return sourceLang; }
    public String getTargetLang() { return targetLang; }
    public List<ResolvedColumn> getColumns() { return columns; }
    public List<ExportRow> getRows() { return rows; }
    public Map<String, List<ExportRow>> getRowsByFile() { return rowsByFile; }
    public Path getOutputPath() { return outputPath; }
    public ExportLayout getLayout() { return layout; }
    public ExportConfig getConfig() { return config; }
}
