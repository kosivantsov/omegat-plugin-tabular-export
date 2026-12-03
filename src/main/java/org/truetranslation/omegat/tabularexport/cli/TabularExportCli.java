package org.truetranslation.omegat.tabularexport.cli;

import org.omegat.core.Core;
import org.omegat.core.data.ProjectProperties;
import org.omegat.core.data.RealProject;
import org.omegat.filters2.master.PluginUtils;
import org.omegat.filters2.master.FilterMaster;
import org.omegat.util.Preferences;
import org.omegat.util.ProjectFileStorage;
import org.omegat.util.RuntimePreferences;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.core.ExportService;
import org.truetranslation.omegat.tabularexport.core.ExportValidationException;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportScope;
import org.truetranslation.omegat.tabularexport.model.FallbackNotice;
import org.truetranslation.omegat.tabularexport.model.TagMode;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.Callable;

@Command(name = "omegat-tabular-export", mixinStandardHelpOptions = true, version = "0.7.0")
public class TabularExportCli implements Callable<Integer> {

    @Parameters(index = "0", description = "Path to the OmegaT project directory")
    private Path projectDir;

    @Option(names = {"-c", "--config"}, description = "Optional override .properties config file")
    private Path configFile;

    @Option(names = {"-f", "--format"}, description = "Output format ID (csv, tsv, xlsx, ods, txt, or custom Groovy ID)")
    private String format;

    @Option(names = {"-l", "--layout"}, description = "Layout: FLAT, PER_FILE, MULTI_SHEET")
    private ExportLayout layout;

    @Option(names = {"-s", "--scope"}, description = "Scope: WHOLE_PROJECT, CURRENT_FILE, RANGE")
    private ExportScope scope;

    @Option(names = {"--file"}, description = "Relative source file path when scope=CURRENT_FILE")
    private String file;

    @Option(names = {"--range"}, description = "Segment ranges when scope=RANGE, e.g. \"2-15, 17, 75-110\"")
    private String range;

    @Option(names = {"--tags"}, description = "Tag mode: VERBATIM, STRIPPED, PLACEHOLDER")
    private TagMode tagMode;

    @Option(names = {"-o", "--output-dir"}, description = "Output directory")
    private String outputDir;

    @Option(names = {"--strict"}, description = "Fail with non-zero exit code if any fallback is triggered")
    private boolean strict;

    @Option(names = {"--config-dir"}, description = "OmegaT configuration directory")
    private Path configDir;

    @Override
    public Integer call() throws Exception {
        if (!Files.isDirectory(projectDir)) {
            System.err.println(Messages.format("cli.error.projectNotFound", projectDir));
            return 2;
        }

        ExportService service = new ExportService();
        ExportConfig config = ExportConfig.loadEffective(projectDir, service.getAvailableExporters(projectDir));
        if (format != null || layout != null || scope != null) {
            String effFmt = format != null ? format : config.getFormat();
            ExportLayout effLay = layout != null ? layout : config.getLayout();
            ExportScope effScp = scope != null ? scope : config.getScope();
            config = ExportConfig.loadForProfile(projectDir, effFmt, effLay, effScp);
        }
        if (configFile != null) config.applyPropertiesFile(configFile);
        if (range != null) config.setRange(range);
        if (tagMode != null) config.setTagMode(tagMode);
        if (outputDir != null) config.setOutputDir(outputDir);

        if (configDir != null) {
            RuntimePreferences.setConfigDir(configDir.toAbsolutePath().toString());
        }
        Preferences.init();
        PluginUtils.loadPlugins(Collections.emptyMap());
        FilterMaster.setFilterClasses(PluginUtils.getFilterClasses());
        Core.initializeConsole(Collections.emptyMap());
        ProjectProperties props = ProjectFileStorage.loadProjectProperties(projectDir.toFile());

        boolean hasProjectFilters = props.getProjectFilters() != null;
        boolean hasProjectSrx = props.getProjectSRX() != null;

        if (props.getProjectFilters() == null) {
            gen.core.filters.Filters filters = Preferences.getFilters();
            if (filters == null) {
                filters = org.omegat.filters2.master.FilterMaster.createDefaultFiltersConfig();
            }
            props.setProjectFilters(filters);
        }
        if (props.getProjectSRX() == null) {
            org.omegat.core.segmentation.SRX srx = Preferences.getSRX();
            if (srx == null) {
                srx = org.omegat.core.segmentation.SRX.getDefault();
            }
            props.setProjectSRX(srx);
        }
        RealProject project = new RealProject(props);
        Core.setProject(project);
        project.loadProject(true);

        try {
            ExportService.ExportResult result = service.runExport(Core.getProject(), config, file, null, strict);
            for (FallbackNotice notice : result.fallbacks) {
                System.err.println(Messages.format("cli.fallbackPrefix", notice.getMessage()));
            }
            System.out.println(Messages.format("msg.exportSuccess", result.exportedSegments, result.outputPath));
            return 0;
        } catch (ExportValidationException e) {
            System.err.println(e.getMessage());
            return 2;
        } finally {
            if (Core.getProject() != null && Core.getProject().isProjectLoaded()) {
                Core.getProject().closeProject();
            }
        }
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new TabularExportCli()).execute(args);
        System.exit(exitCode);
    }
}
