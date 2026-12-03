package org.truetranslation.omegat.tabularexport.model;

import org.truetranslation.omegat.tabularexport.Messages;

public enum TagMode {
    VERBATIM,
    STRIPPED,
    PLACEHOLDER;

    public String getLabel() { return Messages.plain("tagMode." + name()); }
    @Override public String toString() { return getLabel(); }
}
