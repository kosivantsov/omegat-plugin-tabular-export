package org.truetranslation.omegat.tabularexport.export;

import java.util.Collections;
import java.util.List;

public final class ExporterOption {
    public enum Type {
        BOOLEAN,
        CHOICE,
        STRING
    }

    private final String key;
    private final Type type;
    private final String label;
    private final String defaultValue;
    private final List<String> choices;
    private final String visibleWhenKey;
    private final List<String> visibleWhenValues;

    public ExporterOption(String key, Type type, String label, String defaultValue, List<String> choices) {
        this(key, type, label, defaultValue, choices, null, null);
    }

    public ExporterOption(String key, Type type, String label, String defaultValue, List<String> choices,
                          String visibleWhenKey, List<String> visibleWhenValues) {
        this.key = key;
        this.type = type;
        this.label = label;
        this.defaultValue = defaultValue != null ? defaultValue : "";
        this.choices = choices != null ? Collections.unmodifiableList(choices) : Collections.emptyList();
        this.visibleWhenKey = visibleWhenKey;
        this.visibleWhenValues = visibleWhenValues != null
            ? Collections.unmodifiableList(visibleWhenValues)
            : Collections.emptyList();
    }

    public String getKey() { return key; }
    public Type getType() { return type; }
    public String getLabel() { return label; }
    public String getDefaultValue() { return defaultValue; }
    public List<String> getChoices() { return choices; }
    public String getVisibleWhenKey() { return visibleWhenKey; }
    public List<String> getVisibleWhenValues() { return visibleWhenValues; }
}
