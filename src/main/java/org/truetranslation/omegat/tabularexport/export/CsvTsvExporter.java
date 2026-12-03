package org.truetranslation.omegat.tabularexport.export;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.QuoteMode;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.CsvOptions;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class CsvTsvExporter implements TabularExporter {
    private final String id;
    private final String label;
    private final String extension;

    public static CsvTsvExporter csv() { return new CsvTsvExporter("csv", "CSV (.csv)", "csv"); }
    public static CsvTsvExporter tsv() { return new CsvTsvExporter("tsv", "TSV (.tsv)", "tsv"); }

    private CsvTsvExporter(String id, String label, String extension) {
        this.id = id;
        this.label = label;
        this.extension = extension;
    }

    @Override public String getId() { return id; }
    @Override public String getLabel() { return label; }
    @Override public String getExtension() { return extension; }
    @Override public Set<ExportLayout> getSupportedLayouts() {
        return EnumSet.of(ExportLayout.FLAT, ExportLayout.PER_FILE);
    }

    @Override
    public void export(ExportContext ctx) throws IOException {
        if (ctx.getLayout() == ExportLayout.PER_FILE) {
            Files.createDirectories(ctx.getOutputPath());
            for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                String safeName = entry.getKey().replaceAll("[/\\\\]", "_") + "." + extension;
                writeFile(ctx.getOutputPath().resolve(safeName), ctx, entry.getValue());
            }
        } else {
            writeFile(ctx.getOutputPath(), ctx, ctx.getRows());
        }
    }

    private CSVFormat buildFormat(CsvOptions opts) {
        CSVFormat.Builder b = CSVFormat.DEFAULT.builder().setDelimiter(opts.getSeparator());
        if (opts.getQuotePolicy() == CsvOptions.QuotePolicy.NONE) {
            b.setQuote(null);
            b.setQuoteMode(QuoteMode.NONE);
            b.setEscape('\\');
        } else {
            b.setQuote(opts.getQuoteChar());
            b.setQuoteMode(QuoteMode.valueOf(opts.getQuotePolicy().name()));
            if (opts.getQuoteEscapeMode() == CsvOptions.QuoteEscapeMode.BACKSLASH) {
                b.setEscape('\\');
            }
        }
        return b.build();
    }

    private String sanitizeLineBreaks(String text, CsvOptions.LineBreakMode mode) {
        if (text == null || mode == CsvOptions.LineBreakMode.KEEP) return text == null ? "" : text;
        if (mode == CsvOptions.LineBreakMode.ESCAPE_LF) {
            return text.replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
        }
        return text.replace("\r\n", " ").replace("\n", " ").replace("\r", " ");
    }

    private void writeFile(Path target, ExportContext ctx, List<ExportRow> rows) throws IOException {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        CsvOptions opts = ctx.getConfig().getCsvOptions();
        CSVFormat format = buildFormat(opts);
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, format)) {
            List<String> headers = new ArrayList<>();
            for (ExportContext.ResolvedColumn col : ctx.getColumns()) {
                headers.add(sanitizeLineBreaks(col.header, opts.getLineBreakMode()));
            }
            printer.printRecord(headers);
            for (ExportRow row : rows) {
                List<String> vals = new ArrayList<>();
                for (ExportContext.ResolvedColumn col : ctx.getColumns()) {
                    vals.add(sanitizeLineBreaks(row.get(col.field), opts.getLineBreakMode()));
                }
                printer.printRecord(vals);
            }
        }
    }
}
