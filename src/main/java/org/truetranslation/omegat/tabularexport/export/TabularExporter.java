package org.truetranslation.omegat.tabularexport.export;

import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;

import java.io.IOException;
import java.util.Set;

public interface TabularExporter {
    String getId();
    String getLabel();
    String getExtension();
    Set<ExportLayout> getSupportedLayouts();
    void export(ExportContext ctx) throws IOException;
}
