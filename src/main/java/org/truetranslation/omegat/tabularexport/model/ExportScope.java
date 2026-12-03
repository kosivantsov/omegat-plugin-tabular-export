package org.truetranslation.omegat.tabularexport.model;

import org.truetranslation.omegat.tabularexport.Messages;

public enum ExportScope {
    WHOLE_PROJECT,
    CURRENT_FILE,
    RANGE;

    public String getLabel() { return Messages.plain("scope." + name()); }
    @Override public String toString() { return getLabel(); }
}
