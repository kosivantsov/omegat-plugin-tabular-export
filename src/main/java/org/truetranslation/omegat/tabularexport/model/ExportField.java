package org.truetranslation.omegat.tabularexport.model;

import org.truetranslation.omegat.tabularexport.Messages;

import java.util.Arrays;
import java.util.Optional;

public enum ExportField {
    SEG_NUM("seg_num", true, false),
    FILE_PATH("file_path", false, false),
    FILE_NAME("file_name", false, false),
    SOURCE("source", false, false),
    TARGET("target", false, false),
    STATUS("status", false, false),
    ALT_UNIQ("alt_uniq", false, false),
    IS_DUPLICATE("is_duplicate", false, false),
    IS_ALTERNATIVE("is_alternative", false, false),
    PARAGRAPH_START("paragraph_start", false, false),
    SEGMENT_ID("segment_id", false, false),
    CONTEXT_PREV("context_prev", false, false),
    CONTEXT_NEXT("context_next", false, false),
    KEY_PATH("key_path", false, false),
    NOTE("note", false, false),
    COMMENT("comment", false, false),
    CREATOR("creator", false, false),
    CREATION_DATE("creation_date", false, true),
    CHANGER("changer", false, false),
    CHANGE_DATE("change_date", false, true),
    LINKED("linked", false, false),
    ORIGIN("origin", false, false),
    SRC_CHARS("src_chars", true, false),
    TGT_CHARS("tgt_chars", true, false),
    SRC_WORDS("src_words", true, false),
    TGT_WORDS("tgt_words", true, false);

    private final String key;
    private final boolean numeric;
    private final boolean date;

    ExportField(String key, boolean numeric, boolean date) {
        this.key = key;
        this.numeric = numeric;
        this.date = date;
    }

    public String getKey() { return key; }
    public boolean isNumeric() { return numeric; }
    public boolean isDate() { return date; }
    public String getDisplayName() { return Messages.plain("field." + key); }

    public String getDefaultHeaderTemplate() {
        if (this == SOURCE) return "${srcLang}";
        if (this == TARGET) return "${tgtLang}";
        return getDisplayName();
    }

    public static Optional<ExportField> fromKey(String key) {
        return Arrays.stream(values())
            .filter(f -> f.key.equalsIgnoreCase(key.trim()))
            .findFirst();
    }
}
