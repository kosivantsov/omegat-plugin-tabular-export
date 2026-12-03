package org.truetranslation.omegat.tabularexport.model;

import org.truetranslation.omegat.tabularexport.Messages;

public enum ExportLayout {
    FLAT,
    PER_FILE,
    MULTI_SHEET;

    public String getLabel() { return Messages.plain("layout." + name()); }
    @Override public String toString() { return getLabel(); }
}
