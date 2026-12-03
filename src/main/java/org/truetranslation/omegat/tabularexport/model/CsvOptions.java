package org.truetranslation.omegat.tabularexport.model;

import org.truetranslation.omegat.tabularexport.Messages;

public final class CsvOptions {
    public enum QuotePolicy {
        MINIMAL, ALL, NON_NUMERIC, NONE;
        @Override public String toString() { return Messages.plain("csv.quoteMode." + name()); }
    }

    public enum QuoteEscapeMode {
        DOUBLE, BACKSLASH;
        @Override public String toString() { return Messages.plain("csv.escape." + name()); }
    }

    public enum LineBreakMode {
        KEEP, ESCAPE_LF, SPACE;
        @Override public String toString() { return Messages.plain("csv.lineBreak." + name()); }
    }

    private String separator = ",";
    private char quoteChar = '"';
    private QuotePolicy quotePolicy = QuotePolicy.MINIMAL;
    private QuoteEscapeMode quoteEscapeMode = QuoteEscapeMode.DOUBLE;
    private LineBreakMode lineBreakMode = LineBreakMode.KEEP;

    public String getSeparator() { return separator; }
    public void setSeparator(String separator) { this.separator = (separator == null || separator.isEmpty()) ? "," : separator; }
    public char getQuoteChar() { return quoteChar; }
    public void setQuoteChar(char quoteChar) { this.quoteChar = quoteChar; }
    public QuotePolicy getQuotePolicy() { return quotePolicy; }
    public void setQuotePolicy(QuotePolicy quotePolicy) { this.quotePolicy = quotePolicy; }
    public QuoteEscapeMode getQuoteEscapeMode() { return quoteEscapeMode; }
    public void setQuoteEscapeMode(QuoteEscapeMode quoteEscapeMode) { this.quoteEscapeMode = quoteEscapeMode; }
    public LineBreakMode getLineBreakMode() { return lineBreakMode; }
    public void setLineBreakMode(LineBreakMode lineBreakMode) { this.lineBreakMode = lineBreakMode; }
}
