package org.truetranslation.omegat.tabularexport.model;

public final class FallbackNotice {
    private final String code;
    private final String message;

    public FallbackNotice(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
    @Override public String toString() { return message; }
}
