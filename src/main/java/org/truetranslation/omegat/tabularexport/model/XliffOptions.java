package org.truetranslation.omegat.tabularexport.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class XliffOptions {
    public static final List<String> STANDARD_STATES = Collections.unmodifiableList(Arrays.asList(
        "final", "needs-adaptation", "needs-l10n", "needs-review-adaptation",
        "needs-review-l10n", "needs-review-translation", "needs-translation",
        "new", "signed-off", "translated"
    ));

    public static final List<String> STANDARD_STATE_QUALIFIERS = Collections.unmodifiableList(Arrays.asList(
        "exact-match", "fuzzy-match", "id-match", "leveraged-glossary",
        "leveraged-inherited", "leveraged-mt", "leveraged-repository", "leveraged-tm",
        "mt-suggestion", "rejected-grammar", "rejected-inaccurate", "rejected-length",
        "rejected-spelling", "tm-suggestion"
    ));

    private boolean lowercaseLangs = true;
    private boolean preserveSpace = true;
    private String commentNoteFrom = "omegat-comment";
    private String noteNoteFrom = "omegat-note";
    private boolean filenameMarkerUnit = true;
    private boolean rainbowEnabled = true;
    private boolean rainbowApprovedOnly = true;
    private String translatedState = "final";
    private String translatedStateQualifier = "x-translated-omegat";

    public boolean isLowercaseLangs() { return lowercaseLangs; }
    public void setLowercaseLangs(boolean lowercaseLangs) { this.lowercaseLangs = lowercaseLangs; }

    public boolean isPreserveSpace() { return preserveSpace; }
    public void setPreserveSpace(boolean preserveSpace) { this.preserveSpace = preserveSpace; }

    public String getCommentNoteFrom() { return commentNoteFrom; }
    public void setCommentNoteFrom(String commentNoteFrom) { this.commentNoteFrom = commentNoteFrom != null ? commentNoteFrom : "omegat-comment"; }

    public String getNoteNoteFrom() { return noteNoteFrom; }
    public void setNoteNoteFrom(String noteNoteFrom) { this.noteNoteFrom = noteNoteFrom != null ? noteNoteFrom : "omegat-note"; }

    public boolean isFilenameMarkerUnit() { return filenameMarkerUnit; }
    public void setFilenameMarkerUnit(boolean filenameMarkerUnit) { this.filenameMarkerUnit = filenameMarkerUnit; }

    public boolean isRainbowEnabled() { return rainbowEnabled; }
    public void setRainbowEnabled(boolean rainbowEnabled) { this.rainbowEnabled = rainbowEnabled; }

    public boolean isRainbowApprovedOnly() { return rainbowApprovedOnly; }
    public void setRainbowApprovedOnly(boolean rainbowApprovedOnly) { this.rainbowApprovedOnly = rainbowApprovedOnly; }

    public String getTranslatedState() { return translatedState; }
    public void setTranslatedState(String translatedState) {
        this.translatedState = normalizeCustomAttr(translatedState, STANDARD_STATES);
    }

    public String getTranslatedStateQualifier() { return translatedStateQualifier; }
    public void setTranslatedStateQualifier(String translatedStateQualifier) {
        this.translatedStateQualifier = normalizeCustomAttr(translatedStateQualifier, STANDARD_STATE_QUALIFIERS);
    }

    private static String normalizeCustomAttr(String value, List<String> standardValues) {
        if (value == null) return "";
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return "";
        if (standardValues.contains(trimmed) || trimmed.startsWith("x-")) {
            return trimmed;
        }
        return "x-" + trimmed;
    }
}
