package org.truetranslation.omegat.tabularexport.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public final class ExportRow {
    private final int segmentNumber;
    private final String filePath;
    private final boolean paragraphStart;
    private final boolean duplicate;
    private final boolean alternative;
    private final boolean hasNote;
    private final boolean hasComment;
    private final long creationTimestamp;
    private final long changeTimestamp;
    private final Map<ExportField, String> values;

    public ExportRow(
        int segmentNumber, String filePath, boolean paragraphStart, boolean duplicate,
        boolean alternative, boolean hasNote, boolean hasComment,
        long creationTimestamp, long changeTimestamp, Map<ExportField, String> values
    ) {
        this.segmentNumber = segmentNumber;
        this.filePath = filePath;
        this.paragraphStart = paragraphStart;
        this.duplicate = duplicate;
        this.alternative = alternative;
        this.hasNote = hasNote;
        this.hasComment = hasComment;
        this.creationTimestamp = creationTimestamp;
        this.changeTimestamp = changeTimestamp;
        this.values = Collections.unmodifiableMap(new EnumMap<>(values));
    }

    public int getSegmentNumber() { return segmentNumber; }
    public String getFilePath() { return filePath; }
    public boolean isParagraphStart() { return paragraphStart; }
    public boolean isDuplicate() { return duplicate; }
    public boolean isAlternative() { return alternative; }
    public boolean hasNote() { return hasNote; }
    public boolean hasComment() { return hasComment; }
    public long getCreationTimestamp() { return creationTimestamp; }
    public long getChangeTimestamp() { return changeTimestamp; }

    public long getTimestamp(ExportField field) {
        if (field == ExportField.CREATION_DATE) return creationTimestamp;
        if (field == ExportField.CHANGE_DATE) return changeTimestamp;
        return 0L;
    }

    public Double getNumericValue(ExportField field) {
        if (!field.isNumeric()) return null;
        String v = values.get(field);
        if (v == null || v.isEmpty()) return null;
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String get(ExportField field) { return values.getOrDefault(field, ""); }
    public String get(String fieldKey) { return ExportField.fromKey(fieldKey).map(this::get).orElse(""); }
}
