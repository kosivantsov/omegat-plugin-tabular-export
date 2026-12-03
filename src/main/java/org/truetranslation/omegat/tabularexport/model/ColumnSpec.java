package org.truetranslation.omegat.tabularexport.model;

public final class ColumnSpec {
    private final ExportField field;
    private String headerTemplate;
    private boolean enabled;

    public ColumnSpec(ExportField field, String headerTemplate, boolean enabled) {
        this.field = field;
        this.headerTemplate = (headerTemplate == null || headerTemplate.isEmpty())
            ? field.getDefaultHeaderTemplate()
            : headerTemplate;
        this.enabled = enabled;
    }

    public ExportField getField() { return field; }
    public String getHeaderTemplate() { return headerTemplate; }
    public void setHeaderTemplate(String headerTemplate) { this.headerTemplate = headerTemplate; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
