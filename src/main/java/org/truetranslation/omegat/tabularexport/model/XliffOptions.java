package org.truetranslation.omegat.tabularexport.model;

public class XliffOptions {
    private boolean lowercaseLangs = true;
    private boolean preserveSpace = true;
    private String commentNoteFrom = "omegat-comment";
    private String noteNoteFrom = "omegat-note";
    private boolean filenameMarkerUnit = true;
    private boolean rainbowEnabled = true;
    private boolean rainbowApprovedOnly = true;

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
}
