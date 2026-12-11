package org.truetranslation.omegat.tabularexport.core;

import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;
import org.truetranslation.omegat.tabularexport.model.FallbackNotice;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private final String sourceLangFull;
    private final String targetLangFull;
    private final List<ResolvedColumn> columns;
    private final List<ExportRow> rows;
    private final Map<String, List<ExportRow>> rowsByFile;
    private final Set<Integer> skippedTagOnlySegments;
    private final Path outputPath;
    private final ExportLayout layout;
    private final ExportConfig config;
    private final List<FallbackNotice> extraNotices = new ArrayList<>();
    private String extraInfoHtml = "";

    public ExportContext(
        String projectName, String sourceLang, String targetLang,
        String sourceLangFull, String targetLangFull,
        List<ResolvedColumn> columns, List<ExportRow> rows,
        Map<String, List<ExportRow>> rowsByFile,
        Set<Integer> skippedTagOnlySegments,
        Path outputPath, ExportLayout layout, ExportConfig config
    ) {
        this.projectName = projectName;
        this.sourceLang = sourceLang;
        this.targetLang = targetLang;
        this.sourceLangFull = sourceLangFull;
        this.targetLangFull = targetLangFull;
        this.columns = Collections.unmodifiableList(columns);
        this.rows = Collections.unmodifiableList(rows);
        this.rowsByFile = Collections.unmodifiableMap(new LinkedHashMap<>(rowsByFile));
        this.skippedTagOnlySegments = skippedTagOnlySegments != null
            ? Collections.unmodifiableSet(new HashSet<>(skippedTagOnlySegments))
            : Collections.emptySet();
        this.outputPath = outputPath;
        this.layout = layout;
        this.config = config;
    }

    public String getProjectName() { return projectName; }
    public String getSourceLang() { return sourceLang; }
    public String getTargetLang() { return targetLang; }
    public String getSourceLangFull() { return sourceLangFull; }
    public String getTargetLangFull() { return targetLangFull; }
    public List<ResolvedColumn> getColumns() { return columns; }
    public List<ExportRow> getRows() { return rows; }
    public Map<String, List<ExportRow>> getRowsByFile() { return rowsByFile; }
    public Set<Integer> getSkippedTagOnlySegments() { return skippedTagOnlySegments; }
    public Path getOutputPath() { return outputPath; }
    public ExportLayout getLayout() { return layout; }
    public ExportConfig getConfig() { return config; }
    public void addNotice(FallbackNotice notice) { extraNotices.add(notice); }
    public List<FallbackNotice> getExtraNotices() { return Collections.unmodifiableList(extraNotices); }

    public String getCustomOption(String key, String defaultValue) {
        return config != null ? config.getCustomOption(key, defaultValue) : defaultValue;
    }

    public boolean getCustomBooleanOption(String key, boolean defaultValue) {
        String val = getCustomOption(key, Boolean.toString(defaultValue));
        return Boolean.parseBoolean(val);
    }

    public String getExtraInfoHtml() { return extraInfoHtml; }

    public void setExtraInfoHtml(String extraInfoHtml) {
        this.extraInfoHtml = extraInfoHtml != null ? extraInfoHtml : "";
    }
}
