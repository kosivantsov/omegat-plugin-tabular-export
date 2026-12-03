package org.truetranslation.omegat.tabularexport.export;

import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;
import org.truetranslation.omegat.tabularexport.model.TextOptions;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class PlainTextExporter implements TabularExporter {
    @Override public String getId() { return "txt"; }
    @Override public String getLabel() { return "Plain Text (.txt)"; }
    @Override public String getExtension() { return "txt"; }
    @Override public Set<ExportLayout> getSupportedLayouts() {
        return EnumSet.of(ExportLayout.FLAT, ExportLayout.PER_FILE);
    }

    @Override
    public void export(ExportContext ctx) throws IOException {
        if (ctx.getLayout() == ExportLayout.PER_FILE) {
            Files.createDirectories(ctx.getOutputPath());
            for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                String safeName = entry.getKey().replaceAll("[/\\\\]", "_") + ".txt";
                writeFile(ctx.getOutputPath().resolve(safeName), ctx, entry.getValue());
            }
        } else {
            writeFile(ctx.getOutputPath(), ctx, ctx.getRows());
        }
    }

    private void writeFile(Path target, ExportContext ctx, List<ExportRow> rows) throws IOException {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        TextOptions opts = ctx.getConfig().getTextOptions();
        boolean combine = opts.isCombineParagraphs();
        boolean headers = opts.isIncludeHeaders();
        Set<Integer> skippedTagOnly = ctx.getSkippedTagOnlySegments();

        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            boolean firstBlock = true;
            StringBuilder paragraphBuf = new StringBuilder();
            int prevSeg = -1;

            for (ExportRow row : rows) {
                String block = formatRow(ctx.getColumns(), row, headers);
                boolean gap = hasRealGap(prevSeg, row.getSegmentNumber(), skippedTagOnly);
                prevSeg = row.getSegmentNumber();
                if (combine) {
                    if ((row.isParagraphStart() || gap) && paragraphBuf.length() > 0) {
                        writeBlock(writer, paragraphBuf.toString(), firstBlock, opts);
                        firstBlock = false;
                        paragraphBuf.setLength(0);
                    }
                    if (paragraphBuf.length() > 0 && !block.isEmpty()) {
                        paragraphBuf.append(" ");
                    }
                    paragraphBuf.append(block);
                } else {
                    writeBlock(writer, block, firstBlock, opts);
                    firstBlock = false;
                }
            }
            if (combine && paragraphBuf.length() > 0) {
                writeBlock(writer, paragraphBuf.toString(), firstBlock, opts);
            }
        }
    }

    private static boolean hasRealGap(int prevSeg, int curSeg, Set<Integer> skippedTagOnly) {
        if (prevSeg < 0 || curSeg == prevSeg + 1) return false;
        if (curSeg < prevSeg) return true;
        for (int s = prevSeg + 1; s < curSeg; s++) {
            if (!skippedTagOnly.contains(s)) return true;
        }
        return false;
    }

    private String formatRow(List<ExportContext.ResolvedColumn> cols, ExportRow row, boolean includeHeaders) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cols.size(); i++) {
            ExportContext.ResolvedColumn col = cols.get(i);
            if (i > 0) sb.append(System.lineSeparator());
            if (includeHeaders) sb.append(col.header).append(": ");
            sb.append(row.get(col.field));
        }
        return sb.toString();
    }

    private void writeBlock(BufferedWriter writer, String block, boolean first, TextOptions opts) throws IOException {
        if (!first) {
            if (opts.getSeparatorMode() == TextOptions.SeparatorMode.EMPTY_LINE) {
                writer.newLine();
            } else if (opts.getSeparatorMode() == TextOptions.SeparatorMode.CUSTOM) {
                writer.write(opts.getCustomSeparator());
                writer.newLine();
            }
        }
        writer.write(block);
        writer.newLine();
    }
}
