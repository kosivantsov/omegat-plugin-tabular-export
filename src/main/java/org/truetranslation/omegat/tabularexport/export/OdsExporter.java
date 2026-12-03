package org.truetranslation.omegat.tabularexport.export;

import org.odftoolkit.odfdom.doc.OdfSpreadsheetDocument;
import org.odftoolkit.odfdom.doc.table.OdfTable;
import org.odftoolkit.odfdom.doc.table.OdfTableCell;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class OdsExporter implements TabularExporter {
    @Override public String getId() { return "ods"; }
    @Override public String getLabel() { return "OpenDocument Spreadsheet (.ods)"; }
    @Override public String getExtension() { return "ods"; }
    @Override public Set<ExportLayout> getSupportedLayouts() {
        return EnumSet.of(ExportLayout.FLAT, ExportLayout.PER_FILE, ExportLayout.MULTI_SHEET);
    }

    @Override
    public void export(ExportContext ctx) throws IOException {
        try {
            if (ctx.getLayout() == ExportLayout.PER_FILE) {
                Files.createDirectories(ctx.getOutputPath());
                for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                    String safeName = entry.getKey().replaceAll("[/\\\\]", "_") + ".ods";
                    try (OdfSpreadsheetDocument doc = OdfSpreadsheetDocument.newSpreadsheetDocument()) {
                        OdfTable table = doc.getTableList().get(0);
                        table.setTableName("Segments");
                        populateTable(table, ctx, entry.getValue());
                        saveDoc(doc, ctx.getOutputPath().resolve(safeName));
                    }
                }
                return;
            }

            try (OdfSpreadsheetDocument doc = OdfSpreadsheetDocument.newSpreadsheetDocument()) {
                if (ctx.getLayout() == ExportLayout.MULTI_SHEET) {
                    boolean includeMaster = ctx.getConfig().isMasterSheetEnabled();
                    int idx = 1;
                    if (includeMaster) {
                        OdfTable master = doc.getTableList().get(0);
                        master.setTableName(Messages.plain("sheet.master"));
                        master.getCellByPosition(0, 0).setStringValue(
                            ctx.getProjectName() + " (" + ctx.getSourceLang() + " > " + ctx.getTargetLang() + ")");
                        master.getCellByPosition(0, 1).setStringValue(
                            Messages.format("sheet.projectFiles", ctx.getRowsByFile().size()));
                        master.getCellByPosition(1, 1).setStringValue(Messages.plain("sheet.sheetName"));

                        for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                            String sheetName = Integer.toString(idx);
                            master.getCellByPosition(0, idx + 1).setStringValue(entry.getKey());
                            master.getCellByPosition(1, idx + 1).setStringValue(sheetName);
                            OdfTable t = OdfTable.newTable(doc);
                            t.setTableName(sheetName);
                            populateTable(t, ctx, entry.getValue());
                            idx++;
                        }
                    } else {
                        for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                            OdfTable t = (idx == 1) ? doc.getTableList().get(0) : OdfTable.newTable(doc);
                            t.setTableName(Integer.toString(idx));
                            populateTable(t, ctx, entry.getValue());
                            idx++;
                        }
                    }
                } else {
                    OdfTable table = doc.getTableList().get(0);
                    table.setTableName("Segments");
                    populateTable(table, ctx, ctx.getRows());
                }
                saveDoc(doc, ctx.getOutputPath());
            }
        } catch (Exception e) {
            throw new IOException("Failed to write ODS document", e);
        }
    }

    private void populateTable(OdfTable table, ExportContext ctx, List<ExportRow> rows) {
        List<ExportContext.ResolvedColumn> cols = ctx.getColumns();
        for (int c = 0; c < cols.size(); c++) {
            table.getCellByPosition(c, 0).setStringValue(cols.get(c).header);
        }
        int rIdx = 1;
        for (ExportRow row : rows) {
            for (int c = 0; c < cols.size(); c++) {
                ExportField field = cols.get(c).field;
                OdfTableCell cell = table.getCellByPosition(c, rIdx);
                if (field.isNumeric()) {
                    Double num = row.getNumericValue(field);
                    if (num != null) cell.setDoubleValue(num);
                    else cell.setStringValue(row.get(field));
                } else if (field.isDate()) {
                    long ts = row.getTimestamp(field);
                    if (ts > 0L) {
                        Calendar cal = Calendar.getInstance();
                        cal.setTimeInMillis(ts);
                        cell.setDateValue(cal);
                    } else {
                        cell.setStringValue("");
                    }
                } else {
                    cell.setStringValue(row.get(field));
                }
            }
            rIdx++;
        }
    }

    private void saveDoc(OdfSpreadsheetDocument doc, Path target) throws Exception {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        doc.save(target.toFile());
    }
}
