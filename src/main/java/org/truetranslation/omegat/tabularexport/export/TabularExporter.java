package org.truetranslation.omegat.tabularexport.export;

import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public interface TabularExporter {
    String getId();
    String getLabel();
    String getExtension();
    Set<ExportLayout> getSupportedLayouts();
    void export(ExportContext ctx) throws IOException;

    default Set<ExportField> getSupportedFields() {
        return null;
    }

    default List<ExporterOption> getCustomOptions() {
        return Collections.emptyList();
    }
    default boolean supportsColumnHeaders() {
        return true;
    }

    default boolean supportsEditorFilter() {
        return true;
    }

    default boolean supportsTargetSubstitutions() {
        return true;
    }
}
