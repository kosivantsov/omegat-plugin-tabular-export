package org.truetranslation.omegat.tabularexport.model;

import org.truetranslation.omegat.tabularexport.Messages;

public final class TextOptions {
    public enum SeparatorMode {
        EMPTY_LINE, NONE, CUSTOM;
        @Override public String toString() { return Messages.plain("txt.sep." + name()); }
    }

    private SeparatorMode separatorMode = SeparatorMode.EMPTY_LINE;
    private String customSeparator = "---";
    private boolean includeHeaders = false;
    private boolean combineParagraphs = true;

    public SeparatorMode getSeparatorMode() { return separatorMode; }
    public void setSeparatorMode(SeparatorMode separatorMode) { this.separatorMode = separatorMode; }
    public String getCustomSeparator() { return customSeparator; }
    public void setCustomSeparator(String customSeparator) { this.customSeparator = customSeparator != null ? customSeparator : ""; }
    public boolean isIncludeHeaders() { return includeHeaders; }
    public void setIncludeHeaders(boolean includeHeaders) { this.includeHeaders = includeHeaders; }
    public boolean isCombineParagraphs() { return combineParagraphs; }
    public void setCombineParagraphs(boolean combineParagraphs) { this.combineParagraphs = combineParagraphs; }
}
