package org.truetranslation.omegat.tabularexport.config;

import org.truetranslation.omegat.tabularexport.export.TabularExporter;
import org.truetranslation.omegat.tabularexport.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

public class ExportConfig {
    public enum AdvancedOptionsMode {
        REMEMBER, ALWAYS_SHOW, ALWAYS_HIDE
    }

    public static final String CONFIG_FILENAME = "tabular-export.properties";
    public static final String UI_KEEP_OPEN = "ui.keepWindowOpen";
    public static final String UI_SHOW_ADVANCED = "ui.showAdvancedOptions";
    public static final String UI_MONITOR_PROFILE = "ui.monitorProfileChanges";
    public static final String UI_ADVANCED_MODE = "ui.advancedOptionsMode";

    private static final Set<ExportField> DEFAULT_ENABLED = EnumSet.of(
        ExportField.SEG_NUM,
        ExportField.SOURCE,
        ExportField.TARGET,
        ExportField.ALT_UNIQ,
        ExportField.SEGMENT_ID,
        ExportField.CREATOR,
        ExportField.CREATION_DATE,
        ExportField.CHANGER,
        ExportField.CHANGE_DATE,
        ExportField.NOTE,
        ExportField.COMMENT
    );

    private static final Set<ExportField> DEFAULT_TXT_ENABLED = EnumSet.of(ExportField.TARGET);

    private String format = "xlsx";
    private ExportLayout layout = ExportLayout.MULTI_SHEET;
    private String outputDir = "output";
    private String filenameTemplate = "${projectName} (${srcLang} - ${tgtLang})";
    private ExportScope scope = ExportScope.WHOLE_PROJECT;
    private String range = "";
    private boolean onlyFiltered = false;
    private boolean skipTagOnly = false;
    private TagMode tagMode = TagMode.VERBATIM;
    private String tagPlaceholder = "[tag]";
    private boolean untranslatedSubEnabled = false;
    private String untranslatedSubText = "";
    private boolean emptySubEnabled = true;
    private String emptySubText = "<EMPTY>";
    private String dateFormat = "yyyy-MM-dd HH:mm";
    private List<ColumnSpec> columnSpecs = createDefaultColumnSpecs(DEFAULT_ENABLED);
    private boolean masterSheetEnabled = true;
    private boolean markNonUnique = true;
    private boolean markAlternative = true;
    private boolean markParagraphStart = true;
    private boolean markNotesComments = true;
    private final CsvOptions csvOptions = new CsvOptions();
    private final TextOptions textOptions = new TextOptions();
    private final XliffOptions xliffOptions = new XliffOptions();
    private final Map<String, String> customOptions = new LinkedHashMap<>();

    private static List<ColumnSpec> createDefaultColumnSpecs(Set<ExportField> enabled) {
        List<ColumnSpec> list = new ArrayList<>();
        for (ExportField f : ExportField.values()) {
            list.add(new ColumnSpec(f, f.getDefaultHeaderTemplate(), enabled.contains(f)));
        }
        return list;
    }

    public static Path getGlobalConfigPath() {
        return Paths.get(System.getProperty("user.home"), ".omegat", CONFIG_FILENAME);
    }

    public static Path getProjectConfigPath(Path projectRoot) {
        return projectRoot.resolve("omegat").resolve(CONFIG_FILENAME);
    }

    public String getProfileKey() {
        return format.toLowerCase() + ":" + layout.name() + ":" + scope.name();
    }

    public static String profilePrefix(String format, ExportLayout layout, ExportScope scope) {
        return "profile." + format.toLowerCase() + "." + layout.name() + "." + scope.name() + ".";
    }

    public static ExportConfig loadEffective(Path projectRoot, Map<String, TabularExporter> exporters) {
        Properties global = readProperties(getGlobalConfigPath());
        Properties project = projectRoot != null ? readProperties(getProjectConfigPath(projectRoot)) : new Properties();

        String fmt = firstNonBlank(project.getProperty("default.format"), global.getProperty("default.format"), "xlsx").toLowerCase();
        ExportLayout lay = parseEnum(ExportLayout.class,
            firstNonBlank(project.getProperty("default.layout"), global.getProperty("default.layout"), null),
            ExportLayout.MULTI_SHEET);
        ExportScope scp = parseEnum(ExportScope.class,
            firstNonBlank(project.getProperty("default.scope"), global.getProperty("default.scope"), null),
            ExportScope.WHOLE_PROJECT);

        if (exporters != null && !exporters.isEmpty()) {
            if (!exporters.containsKey(fmt)) {
                fmt = exporters.containsKey("xlsx") ? "xlsx" : exporters.keySet().iterator().next();
            }
            Set<ExportLayout> supported = exporters.get(fmt).getSupportedLayouts();
            if (!supported.contains(lay) && !supported.isEmpty()) {
                lay = supported.iterator().next();
            }
        }
        return loadForProfile(projectRoot, fmt, lay, scp);
    }

    public static ExportConfig loadForProfile(Path projectRoot, String format, ExportLayout layout, ExportScope scope) {
        ExportConfig cfg = new ExportConfig();
        cfg.setFormat(format);
        cfg.setLayout(layout);
        cfg.setScope(scope);

        if ("tsv".equalsIgnoreCase(format)) {
            cfg.getCsvOptions().setSeparator("\t");
        } else if ("txt".equalsIgnoreCase(format)) {
            cfg.setColumnSpecs(createDefaultColumnSpecs(DEFAULT_TXT_ENABLED));
            cfg.getTextOptions().setIncludeHeaders(false);
            cfg.getTextOptions().setCombineParagraphs(true);
            cfg.getTextOptions().setSeparatorMode(TextOptions.SeparatorMode.EMPTY_LINE);
        } else if ("xliff".equalsIgnoreCase(format)) {
            cfg.setSkipTagOnly(true);
            cfg.setEmptySubEnabled(false);
        }

        Properties global = readProperties(getGlobalConfigPath());
        Properties project = projectRoot != null ? readProperties(getProjectConfigPath(projectRoot)) : new Properties();
        String pref = profilePrefix(format, layout, scope);
        cfg.applyProperties(global, pref);
        cfg.applyProperties(project, pref);
        return cfg;
    }

    public static void saveStartupDefault(Path path, String key, String value) throws IOException {
        Properties p = readProperties(path);
        p.setProperty(key, value);
        writeProperties(path, p);
    }

    public static boolean loadKeepWindowOpen() {
        return Boolean.parseBoolean(readProperties(getGlobalConfigPath()).getProperty(UI_KEEP_OPEN, "false").trim());
    }

    public static void saveKeepWindowOpen(boolean value) throws IOException {
        saveStartupDefault(getGlobalConfigPath(), UI_KEEP_OPEN, Boolean.toString(value));
    }

    public static boolean loadShowAdvancedOptions() {
        return Boolean.parseBoolean(readProperties(getGlobalConfigPath()).getProperty(UI_SHOW_ADVANCED, "false").trim());
    }

    public static void saveShowAdvancedOptions(boolean value) throws IOException {
        saveStartupDefault(getGlobalConfigPath(), UI_SHOW_ADVANCED, Boolean.toString(value));
    }

    public static boolean loadMonitorProfileChanges() {
        return Boolean.parseBoolean(readProperties(getGlobalConfigPath()).getProperty(UI_MONITOR_PROFILE, "true").trim());
    }

    public static void saveMonitorProfileChanges(boolean value) throws IOException {
        saveStartupDefault(getGlobalConfigPath(), UI_MONITOR_PROFILE, Boolean.toString(value));
    }

    public static AdvancedOptionsMode loadAdvancedOptionsMode() {
        return parseEnum(AdvancedOptionsMode.class,
            readProperties(getGlobalConfigPath()).getProperty(UI_ADVANCED_MODE),
            AdvancedOptionsMode.REMEMBER);
    }

    public static void saveAdvancedOptionsMode(AdvancedOptionsMode mode) throws IOException {
        saveStartupDefault(getGlobalConfigPath(), UI_ADVANCED_MODE, mode.name());
    }

    public static boolean resolveInitialShowAdvanced() {
        AdvancedOptionsMode mode = loadAdvancedOptionsMode();
        if (mode == AdvancedOptionsMode.ALWAYS_SHOW) return true;
        if (mode == AdvancedOptionsMode.ALWAYS_HIDE) return false;
        return loadShowAdvancedOptions();
    }

    public static void removeProfile(Path path, String format, ExportLayout layout, ExportScope scope) throws IOException {
        if (path == null || !Files.isRegularFile(path)) return;
        Properties p = readProperties(path);
        String pref = profilePrefix(format, layout, scope);
        List<String> toRemove = new ArrayList<>();
        for (String name : p.stringPropertyNames()) {
            if (name.startsWith(pref)) toRemove.add(name);
        }
        for (String k : toRemove) p.remove(k);
        writeProperties(path, p);
    }

    public static void removeAllDefaults(Path path) throws IOException {
        if (path == null || !Files.isRegularFile(path)) return;
        Properties p = readProperties(path);
        Properties kept = new Properties();
        for (String name : p.stringPropertyNames()) {
            if (name.startsWith("ui.")) kept.setProperty(name, p.getProperty(name));
        }
        if (kept.isEmpty()) {
            Files.delete(path);
        } else {
            writeProperties(path, kept);
        }
    }

    private static Properties readProperties(Path path) {
        Properties props = new Properties();
        if (path != null && Files.isRegularFile(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }
        return props;
    }

    private static void writeProperties(Path path, Properties p) throws IOException {
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        try (OutputStream out = Files.newOutputStream(path)) {
            p.store(out, "Export OmegaT project configuration");
        }
    }

    private static String firstNonBlank(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> cls, String val, E fallback) {
        if (val == null || val.trim().isEmpty()) return fallback;
        try { return Enum.valueOf(cls, val.trim().toUpperCase()); } catch (IllegalArgumentException e) { return fallback; }
    }

    public void applyPropertiesFile(Path path) {
        applyProperties(readProperties(path), "");
    }

    public void applyProperties(Properties p, String prefix) {
        if (p.containsKey(prefix + "output.dir")) outputDir = p.getProperty(prefix + "output.dir").trim();
        if (p.containsKey(prefix + "output.filename.template")) filenameTemplate = p.getProperty(prefix + "output.filename.template").trim();
        if (p.containsKey(prefix + "scope.range")) range = p.getProperty(prefix + "scope.range").trim();
        if (p.containsKey(prefix + "filter.onlyFiltered")) onlyFiltered = Boolean.parseBoolean(p.getProperty(prefix + "filter.onlyFiltered").trim());
        if (p.containsKey(prefix + "skip.tagOnly")) skipTagOnly = Boolean.parseBoolean(p.getProperty(prefix + "skip.tagOnly").trim());
        if (p.containsKey(prefix + "tags.mode")) tagMode = parseEnum(TagMode.class, p.getProperty(prefix + "tags.mode"), tagMode);
        if (p.containsKey(prefix + "tags.placeholder")) tagPlaceholder = p.getProperty(prefix + "tags.placeholder");
        if (p.containsKey(prefix + "untranslated.sub.enabled")) untranslatedSubEnabled = Boolean.parseBoolean(p.getProperty(prefix + "untranslated.sub.enabled").trim());
        if (p.containsKey(prefix + "untranslated.sub.text")) untranslatedSubText = p.getProperty(prefix + "untranslated.sub.text");
        if (p.containsKey(prefix + "empty.sub.enabled")) emptySubEnabled = Boolean.parseBoolean(p.getProperty(prefix + "empty.sub.enabled").trim());
        if (p.containsKey(prefix + "empty.sub.text")) {
            emptySubText = p.getProperty(prefix + "empty.sub.text");
        } else if (p.containsKey(prefix + "empty.translation.marker")) {
            emptySubText = p.getProperty(prefix + "empty.translation.marker");
        }
        if (p.containsKey(prefix + "date.format")) dateFormat = p.getProperty(prefix + "date.format").trim();

        if (p.containsKey(prefix + "columns") || p.containsKey(prefix + "columns.order")) {
            Set<ExportField> enabledSet = new LinkedHashSet<>();
            if (p.containsKey(prefix + "columns")) {
                Arrays.stream(p.getProperty(prefix + "columns").split(","))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(ExportField::fromKey).filter(Optional::isPresent).map(Optional::get)
                    .forEach(enabledSet::add);
            }
            List<ExportField> ordered = new ArrayList<>();
            String orderProp = p.getProperty(prefix + "columns.order", p.getProperty(prefix + "columns", ""));
            Arrays.stream(orderProp.split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .map(ExportField::fromKey).filter(Optional::isPresent).map(Optional::get)
                .forEach(f -> { if (!ordered.contains(f)) ordered.add(f); });
            for (ExportField f : ExportField.values()) {
                if (!ordered.contains(f)) ordered.add(f);
            }
            List<ColumnSpec> rebuilt = new ArrayList<>();
            for (ExportField f : ordered) {
                String hdr = p.getProperty(prefix + "column.header." + f.getKey(), f.getDefaultHeaderTemplate());
                boolean en = p.containsKey(prefix + "columns") ? enabledSet.contains(f) : DEFAULT_ENABLED.contains(f);
                rebuilt.add(new ColumnSpec(f, hdr, en));
            }
            columnSpecs = rebuilt;
        } else {
            for (ColumnSpec spec : columnSpecs) {
                String hKey = prefix + "column.header." + spec.getField().getKey();
                if (p.containsKey(hKey)) spec.setHeaderTemplate(p.getProperty(hKey));
            }
        }

        if (p.containsKey(prefix + "sheet.master.enabled")) masterSheetEnabled = Boolean.parseBoolean(p.getProperty(prefix + "sheet.master.enabled").trim());
        if (p.containsKey(prefix + "sheet.mark.nonUnique")) markNonUnique = Boolean.parseBoolean(p.getProperty(prefix + "sheet.mark.nonUnique").trim());
        if (p.containsKey(prefix + "sheet.mark.alternative")) markAlternative = Boolean.parseBoolean(p.getProperty(prefix + "sheet.mark.alternative").trim());
        if (p.containsKey(prefix + "sheet.mark.paragraphStart")) markParagraphStart = Boolean.parseBoolean(p.getProperty(prefix + "sheet.mark.paragraphStart").trim());
        if (p.containsKey(prefix + "sheet.mark.notesComments")) markNotesComments = Boolean.parseBoolean(p.getProperty(prefix + "sheet.mark.notesComments").trim());

        if (p.containsKey(prefix + "csv.separator")) csvOptions.setSeparator(unescapeSep(p.getProperty(prefix + "csv.separator")));
        if (p.containsKey(prefix + "csv.quoteChar")) {
            String q = p.getProperty(prefix + "csv.quoteChar");
            if (!q.isEmpty()) csvOptions.setQuoteChar(q.charAt(0));
        }
        if (p.containsKey(prefix + "csv.quotePolicy")) csvOptions.setQuotePolicy(parseEnum(CsvOptions.QuotePolicy.class, p.getProperty(prefix + "csv.quotePolicy"), csvOptions.getQuotePolicy()));
        if (p.containsKey(prefix + "csv.quoteEscape")) csvOptions.setQuoteEscapeMode(parseEnum(CsvOptions.QuoteEscapeMode.class, p.getProperty(prefix + "csv.quoteEscape"), csvOptions.getQuoteEscapeMode()));
        if (p.containsKey(prefix + "csv.lineBreaks")) csvOptions.setLineBreakMode(parseEnum(CsvOptions.LineBreakMode.class, p.getProperty(prefix + "csv.lineBreaks"), csvOptions.getLineBreakMode()));

        if (p.containsKey(prefix + "txt.separatorMode")) textOptions.setSeparatorMode(parseEnum(TextOptions.SeparatorMode.class, p.getProperty(prefix + "txt.separatorMode"), textOptions.getSeparatorMode()));
        if (p.containsKey(prefix + "txt.customSeparator")) textOptions.setCustomSeparator(p.getProperty(prefix + "txt.customSeparator"));
        if (p.containsKey(prefix + "txt.includeHeaders")) textOptions.setIncludeHeaders(Boolean.parseBoolean(p.getProperty(prefix + "txt.includeHeaders").trim()));
        if (p.containsKey(prefix + "txt.combineParagraphs")) textOptions.setCombineParagraphs(Boolean.parseBoolean(p.getProperty(prefix + "txt.combineParagraphs").trim()));

        if (p.containsKey(prefix + "xliff.lowercaseLangs")) xliffOptions.setLowercaseLangs(Boolean.parseBoolean(p.getProperty(prefix + "xliff.lowercaseLangs").trim()));
        if (p.containsKey(prefix + "xliff.preserveSpace")) xliffOptions.setPreserveSpace(Boolean.parseBoolean(p.getProperty(prefix + "xliff.preserveSpace").trim()));
        if (p.containsKey(prefix + "xliff.commentNoteFrom")) xliffOptions.setCommentNoteFrom(p.getProperty(prefix + "xliff.commentNoteFrom").trim());
        if (p.containsKey(prefix + "xliff.noteNoteFrom")) xliffOptions.setNoteNoteFrom(p.getProperty(prefix + "xliff.noteNoteFrom").trim());
        if (p.containsKey(prefix + "xliff.filenameMarkerUnit")) xliffOptions.setFilenameMarkerUnit(Boolean.parseBoolean(p.getProperty(prefix + "xliff.filenameMarkerUnit").trim()));
        if (p.containsKey(prefix + "xliff.rainbowEnabled")) xliffOptions.setRainbowEnabled(Boolean.parseBoolean(p.getProperty(prefix + "xliff.rainbowEnabled").trim()));
        if (p.containsKey(prefix + "xliff.rainbowApprovedOnly")) xliffOptions.setRainbowApprovedOnly(Boolean.parseBoolean(p.getProperty(prefix + "xliff.rainbowApprovedOnly").trim()));
        if (p.containsKey(prefix + "xliff.translatedState")) xliffOptions.setTranslatedState(p.getProperty(prefix + "xliff.translatedState"));
        if (p.containsKey(prefix + "xliff.translatedStateQualifier")) xliffOptions.setTranslatedStateQualifier(p.getProperty(prefix + "xliff.translatedStateQualifier"));

        String customPrefix = prefix + "custom.";
        for (String name : p.stringPropertyNames()) {
            if (name.startsWith(customPrefix)) {
                customOptions.put(name.substring(customPrefix.length()), p.getProperty(name));
            }
        }
    }

    public void saveProfileTo(Path path) throws IOException {
        Properties p = readProperties(path);
        String pref = profilePrefix(format, layout, scope);
        p.setProperty(pref + "output.dir", outputDir);
        p.setProperty(pref + "output.filename.template", filenameTemplate);
        p.setProperty(pref + "scope.range", range);
        p.setProperty(pref + "filter.onlyFiltered", Boolean.toString(onlyFiltered));
        p.setProperty(pref + "skip.tagOnly", Boolean.toString(skipTagOnly));
        p.setProperty(pref + "tags.mode", tagMode.name());
        p.setProperty(pref + "tags.placeholder", tagPlaceholder);
        p.setProperty(pref + "untranslated.sub.enabled", Boolean.toString(untranslatedSubEnabled));
        p.setProperty(pref + "untranslated.sub.text", untranslatedSubText);
        p.setProperty(pref + "empty.sub.enabled", Boolean.toString(emptySubEnabled));
        p.setProperty(pref + "empty.sub.text", emptySubText);
        p.setProperty(pref + "date.format", dateFormat);
        p.setProperty(pref + "columns", columnSpecs.stream().filter(ColumnSpec::isEnabled).map(c -> c.getField().getKey()).collect(Collectors.joining(",")));
        p.setProperty(pref + "columns.order", columnSpecs.stream().map(c -> c.getField().getKey()).collect(Collectors.joining(",")));
        for (ColumnSpec spec : columnSpecs) {
            p.setProperty(pref + "column.header." + spec.getField().getKey(), spec.getHeaderTemplate());
        }
        p.setProperty(pref + "sheet.master.enabled", Boolean.toString(masterSheetEnabled));
        p.setProperty(pref + "sheet.mark.nonUnique", Boolean.toString(markNonUnique));
        p.setProperty(pref + "sheet.mark.alternative", Boolean.toString(markAlternative));
        p.setProperty(pref + "sheet.mark.paragraphStart", Boolean.toString(markParagraphStart));
        p.setProperty(pref + "sheet.mark.notesComments", Boolean.toString(markNotesComments));
        p.setProperty(pref + "csv.separator", escapeSep(csvOptions.getSeparator()));
        p.setProperty(pref + "csv.quoteChar", Character.toString(csvOptions.getQuoteChar()));
        p.setProperty(pref + "csv.quotePolicy", csvOptions.getQuotePolicy().name());
        p.setProperty(pref + "csv.quoteEscape", csvOptions.getQuoteEscapeMode().name());
        p.setProperty(pref + "csv.lineBreaks", csvOptions.getLineBreakMode().name());
        p.setProperty(pref + "txt.separatorMode", textOptions.getSeparatorMode().name());
        p.setProperty(pref + "txt.customSeparator", textOptions.getCustomSeparator());
        p.setProperty(pref + "txt.includeHeaders", Boolean.toString(textOptions.isIncludeHeaders()));
        p.setProperty(pref + "txt.combineParagraphs", Boolean.toString(textOptions.isCombineParagraphs()));
        p.setProperty(pref + "xliff.lowercaseLangs", Boolean.toString(xliffOptions.isLowercaseLangs()));
        p.setProperty(pref + "xliff.preserveSpace", Boolean.toString(xliffOptions.isPreserveSpace()));
        p.setProperty(pref + "xliff.commentNoteFrom", xliffOptions.getCommentNoteFrom());
        p.setProperty(pref + "xliff.noteNoteFrom", xliffOptions.getNoteNoteFrom());
        p.setProperty(pref + "xliff.filenameMarkerUnit", Boolean.toString(xliffOptions.isFilenameMarkerUnit()));
        p.setProperty(pref + "xliff.rainbowEnabled", Boolean.toString(xliffOptions.isRainbowEnabled()));
        p.setProperty(pref + "xliff.rainbowApprovedOnly", Boolean.toString(xliffOptions.isRainbowApprovedOnly()));
        p.setProperty(pref + "xliff.translatedState", xliffOptions.getTranslatedState());
        p.setProperty(pref + "xliff.translatedStateQualifier", xliffOptions.getTranslatedStateQualifier());
        for (Map.Entry<String, String> entry : customOptions.entrySet()) {
            p.setProperty(pref + "custom." + entry.getKey(), entry.getValue());
        }
        writeProperties(path, p);
    }

    private static String escapeSep(String sep) { return "\t".equals(sep) ? "\\t" : sep; }
    private static String unescapeSep(String sep) { return "\\t".equals(sep) ? "\t" : sep; }

    public List<ColumnSpec> getEnabledColumnSpecs() {
        return columnSpecs.stream().filter(ColumnSpec::isEnabled).collect(Collectors.toList());
    }

    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }
    public ExportLayout getLayout() { return layout; }
    public void setLayout(ExportLayout layout) { this.layout = layout; }
    public String getOutputDir() { return outputDir; }
    public void setOutputDir(String outputDir) { this.outputDir = outputDir; }
    public String getFilenameTemplate() { return filenameTemplate; }
    public void setFilenameTemplate(String filenameTemplate) { this.filenameTemplate = filenameTemplate; }
    public ExportScope getScope() { return scope; }
    public void setScope(ExportScope scope) { this.scope = scope; }
    public String getRange() { return range; }
    public void setRange(String range) { this.range = range; }
    public boolean isOnlyFiltered() { return onlyFiltered; }
    public void setOnlyFiltered(boolean onlyFiltered) { this.onlyFiltered = onlyFiltered; }
    public boolean isSkipTagOnly() { return skipTagOnly; }
    public void setSkipTagOnly(boolean skipTagOnly) { this.skipTagOnly = skipTagOnly; }
    public TagMode getTagMode() { return tagMode; }
    public void setTagMode(TagMode tagMode) { this.tagMode = tagMode; }
    public String getTagPlaceholder() { return tagPlaceholder; }
    public void setTagPlaceholder(String tagPlaceholder) { this.tagPlaceholder = tagPlaceholder; }
    public boolean isUntranslatedSubEnabled() { return untranslatedSubEnabled; }
    public void setUntranslatedSubEnabled(boolean untranslatedSubEnabled) { this.untranslatedSubEnabled = untranslatedSubEnabled; }
    public String getUntranslatedSubText() { return untranslatedSubText; }
    public void setUntranslatedSubText(String untranslatedSubText) { this.untranslatedSubText = untranslatedSubText != null ? untranslatedSubText : ""; }
    public boolean isEmptySubEnabled() { return emptySubEnabled; }
    public void setEmptySubEnabled(boolean emptySubEnabled) { this.emptySubEnabled = emptySubEnabled; }
    public String getEmptySubText() { return emptySubText; }
    public void setEmptySubText(String emptySubText) { this.emptySubText = emptySubText != null ? emptySubText : ""; }
    public String getDateFormat() { return dateFormat; }
    public void setDateFormat(String dateFormat) { this.dateFormat = dateFormat; }
    public List<ColumnSpec> getColumnSpecs() { return columnSpecs; }
    public void setColumnSpecs(List<ColumnSpec> columnSpecs) { this.columnSpecs = new ArrayList<>(columnSpecs); }
    public boolean isMasterSheetEnabled() { return masterSheetEnabled; }
    public void setMasterSheetEnabled(boolean masterSheetEnabled) { this.masterSheetEnabled = masterSheetEnabled; }
    public boolean isMarkNonUnique() { return markNonUnique; }
    public void setMarkNonUnique(boolean markNonUnique) { this.markNonUnique = markNonUnique; }
    public boolean isMarkAlternative() { return markAlternative; }
    public void setMarkAlternative(boolean markAlternative) { this.markAlternative = markAlternative; }
    public boolean isMarkParagraphStart() { return markParagraphStart; }
    public void setMarkParagraphStart(boolean markParagraphStart) { this.markParagraphStart = markParagraphStart; }
    public boolean isMarkNotesComments() { return markNotesComments; }
    public void setMarkNotesComments(boolean markNotesComments) { this.markNotesComments = markNotesComments; }
    public CsvOptions getCsvOptions() { return csvOptions; }
    public TextOptions getTextOptions() { return textOptions; }
    public XliffOptions getXliffOptions() { return xliffOptions; }

    public String getCustomOption(String key, String defaultValue) {
        return customOptions.getOrDefault(key, defaultValue);
    }

    public void setCustomOption(String key, String value) {
        if (value == null) {
            customOptions.remove(key);
        } else {
            customOptions.put(key, value);
        }
    }

    public Map<String, String> getCustomOptions() {
        return Collections.unmodifiableMap(customOptions);
    }
}
