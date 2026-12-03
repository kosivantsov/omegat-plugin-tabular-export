package org.truetranslation.omegat.tabularexport.export;

import org.odftoolkit.odfdom.doc.OdfSpreadsheetDocument;
import org.odftoolkit.odfdom.doc.table.OdfTable;
import org.odftoolkit.odfdom.doc.table.OdfTableCell;
import org.odftoolkit.odfdom.doc.table.OdfTableColumn;
import org.odftoolkit.odfdom.dom.OdfContentDom;
import org.odftoolkit.odfdom.dom.element.text.TextAElement;
import org.odftoolkit.odfdom.dom.element.text.TextPElement;
import org.odftoolkit.odfdom.dom.style.OdfStyleFamily;
import org.odftoolkit.odfdom.dom.style.props.OdfTableCellProperties;
import org.odftoolkit.odfdom.dom.style.props.OdfTextProperties;
import org.odftoolkit.odfdom.incubator.doc.number.OdfNumberDateStyle;
import org.odftoolkit.odfdom.incubator.doc.number.OdfNumberStyle;
import org.odftoolkit.odfdom.incubator.doc.office.OdfOfficeAutomaticStyles;
import org.odftoolkit.odfdom.incubator.doc.style.OdfStyle;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class OdsExporter implements TabularExporter {
    private static final String STYLE_BANNER = "teBanner";
    private static final String STYLE_HEADER = "teHeader";
    private static final String DATA_NUM = "teNumStyle";
    private static final String DATA_DATE = "teDateStyle";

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
                        StyleRegistry reg = new StyleRegistry(doc, ctx.getConfig().getDateFormat());
                        OdfTable table = doc.getTableList().get(0);
                        table.setTableName("Segments");
                        populateTable(table, reg, entry.getKey(), ctx, entry.getValue(), null, -1);
                        saveDoc(doc, ctx.getOutputPath().resolve(safeName));
                    }
                }
                return;
            }

            try (OdfSpreadsheetDocument doc = OdfSpreadsheetDocument.newSpreadsheetDocument()) {
                StyleRegistry reg = new StyleRegistry(doc, ctx.getConfig().getDateFormat());
                if (ctx.getLayout() == ExportLayout.MULTI_SHEET) {
                    writeMultiSheet(doc, reg, ctx);
                } else {
                    OdfTable table = doc.getTableList().get(0);
                    table.setTableName("Segments");
                    populateTable(table, reg, ctx.getProjectName(), ctx, ctx.getRows(), null, -1);
                }
                saveDoc(doc, ctx.getOutputPath());
            }
        } catch (Exception e) {
            throw new IOException("Failed to write ODS document", e);
        }
    }

    private void writeMultiSheet(OdfSpreadsheetDocument doc, StyleRegistry reg, ExportContext ctx) {
        boolean includeMaster = ctx.getConfig().isMasterSheetEnabled();
        String masterName = Messages.plain("sheet.master");
        OdfTable master = includeMaster ? doc.getTableList().get(0) : null;

        if (master != null) {
            master.setTableName(masterName);
            OdfTableCell titleCell = master.getCellByPosition(0, 0);
            titleCell.setStringValue(ctx.getProjectName() + " (" + ctx.getSourceLang() + " > " + ctx.getTargetLang() + ")");
            setCellStyle(titleCell, STYLE_BANNER);
            master.getCellRangeByPosition(0, 0, 1, 0).merge();

            OdfTableCell c0 = master.getCellByPosition(0, 1);
            c0.setStringValue(Messages.format("sheet.projectFiles", ctx.getRowsByFile().size()));
            setCellStyle(c0, STYLE_HEADER);

            OdfTableCell c1 = master.getCellByPosition(1, 1);
            c1.setStringValue(Messages.plain("sheet.sheetName"));
            setCellStyle(c1, STYLE_HEADER);
        }

        int sheetIdx = 1;
        for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
            String sheetName = Integer.toString(sheetIdx);
            int masterRowIdx = sheetIdx + 1;

            if (master != null) {
                OdfTableCell fileCell = master.getCellByPosition(0, masterRowIdx);
                setHyperlink(fileCell, entry.getKey(), "#'" + sheetName + "'.A1");
                master.getCellByPosition(1, masterRowIdx).setStringValue(sheetName);
            }

            OdfTable t = (!includeMaster && sheetIdx == 1) ? doc.getTableList().get(0) : OdfTable.newTable(doc);
            t.setTableName(sheetName);
            populateTable(t, reg, entry.getKey(), ctx, entry.getValue(), includeMaster ? masterName : null, masterRowIdx + 1);
            sheetIdx++;
        }

        if (master != null) {
            setColumnWidthMm(master, 0, 150L);
            setColumnWidthMm(master, 1, 32L);
        }
    }

    private void populateTable(
        OdfTable table, StyleRegistry reg, String bannerText, ExportContext ctx,
        List<ExportRow> rows, String masterSheetName, int masterRow1Based
    ) {
        ExportConfig cfg = ctx.getConfig();
        List<ExportContext.ResolvedColumn> cols = ctx.getColumns();
        int colCount = Math.max(1, cols.size());

        OdfTableCell bannerCell = table.getCellByPosition(0, 0);
        if (masterSheetName != null) {
            setHyperlink(bannerCell, bannerText, "#'" + masterSheetName + "'.A" + masterRow1Based);
        } else {
            bannerCell.setStringValue(bannerText);
        }
        setCellStyle(bannerCell, STYLE_BANNER);

        for (int c = 0; c < cols.size(); c++) {
            OdfTableCell hCell = table.getCellByPosition(c, 1);
            hCell.setStringValue(cols.get(c).header);
            setCellStyle(hCell, STYLE_HEADER);
        }

        int rIdx = 2;
        for (ExportRow row : rows) {
            SpreadsheetStyleHelper.RowStyleFlags flags = SpreadsheetStyleHelper.decide(cfg, row);
            for (int c = 0; c < cols.size(); c++) {
                ExportField field = cols.get(c).field;
                OdfTableCell cell = table.getCellByPosition(c, rIdx);
                if (field.isNumeric()) {
                    Double num = row.getNumericValue(field);
                    if (num != null) {
                        cell.setDoubleValue(num);
                        setCellStyle(cell, reg.getRowStyle(flags, DATA_NUM));
                    } else {
                        cell.setStringValue(row.get(field));
                        setCellStyle(cell, reg.getRowStyle(flags, null));
                    }
                } else if (field.isDate()) {
                    long ts = row.getTimestamp(field);
                    if (ts > 0L) {
                        Calendar cal = Calendar.getInstance();
                        cal.setTimeInMillis(ts);
                        cell.setDateValue(cal);
                        setCellStyle(cell, reg.getRowStyle(flags, DATA_DATE));
                    } else {
                        cell.setStringValue("");
                        setCellStyle(cell, reg.getRowStyle(flags, null));
                    }
                } else {
                    cell.setStringValue(row.get(field));
                    setCellStyle(cell, reg.getRowStyle(flags, null));
                }
            }
            rIdx++;
        }

        if (colCount > 1) {
            table.getCellRangeByPosition(0, 0, colCount - 1, 0).merge();
        }
        for (int c = 0; c < cols.size(); c++) {
            setColumnWidthMm(table, c, 55L);
        }
    }

    private static void setCellStyle(OdfTableCell cell, String styleName) {
        cell.getOdfElement().setStyleName(styleName);
    }

    private static void setColumnWidthMm(OdfTable table, int colIdx, long mm) {
        OdfTableColumn col = table.getColumnByIndex(colIdx);
        if (col != null) col.setWidth(mm);
    }

    private static void setHyperlink(OdfTableCell cell, String text, String href) {
        cell.setStringValue("");
        TextPElement p = (TextPElement) cell.getOdfElement().getFirstChild();
        if (p == null) {
            p = cell.getOdfElement().newTextPElement();
        } else {
            while (p.getFirstChild() != null) p.removeChild(p.getFirstChild());
        }
        TextAElement a = p.newTextAElement(href, "simple");
        a.setTextContent(text);
    }

    private void saveDoc(OdfSpreadsheetDocument doc, Path target) throws Exception {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        doc.save(target.toFile());
    }

    private static final class StyleRegistry {
        private final OdfOfficeAutomaticStyles styles;
        private final Map<String, String> cache = new HashMap<>();

        StyleRegistry(OdfSpreadsheetDocument doc, String dateFormat) throws Exception {
            OdfContentDom dom = doc.getContentDom();
            this.styles = dom.getOrCreateAutomaticStyles();

            OdfNumberStyle numStyle = new OdfNumberStyle(dom, "0", DATA_NUM);
            styles.appendChild(numStyle);

            OdfNumberDateStyle dateStyle = new OdfNumberDateStyle(dom, dateFormat, DATA_DATE, null);
            styles.appendChild(dateStyle);

            OdfStyle banner = styles.newStyle(OdfStyleFamily.TableCell);
            banner.setStyleNameAttribute(STYLE_BANNER);
            banner.setProperty(OdfTableCellProperties.BackgroundColor, "#333333");
            banner.setProperty(OdfTextProperties.Color, "#FFFFFF");
            banner.setProperty(OdfTextProperties.FontWeight, "bold");
            banner.setProperty(OdfTextProperties.FontSize, "13pt");

            OdfStyle header = styles.newStyle(OdfStyleFamily.TableCell);
            header.setStyleNameAttribute(STYLE_HEADER);
            header.setProperty(OdfTableCellProperties.BackgroundColor, "#C0C0C0");
            header.setProperty(OdfTextProperties.FontWeight, "bold");
        }

        String getRowStyle(SpreadsheetStyleHelper.RowStyleFlags flags, String dataStyleName) {
            String key = flags.styleKey() + (dataStyleName != null ? "|" + dataStyleName : "");
            return cache.computeIfAbsent(key, k -> {
                String name = "teRow_" + key.replace("|", "_");
                OdfStyle style = styles.newStyle(OdfStyleFamily.TableCell);
                style.setStyleNameAttribute(name);
                style.setProperty(OdfTableCellProperties.WrapOption, "wrap");
                style.setProperty(OdfTableCellProperties.VerticalAlign, "middle");
                if (dataStyleName != null) {
                    style.setStyleDataStyleNameAttribute(dataStyleName);
                }
                if (flags.paragraphStart) {
                    style.setProperty(OdfTableCellProperties.BorderTop, "1.5pt solid #000000");
                }
                if (flags.alternative) {
                    style.setProperty(OdfTextProperties.FontWeight, "bold");
                    style.setProperty(OdfTextProperties.FontStyle, "italic");
                    style.setProperty(OdfTableCellProperties.BorderLeft, "2.5pt solid #000000");
                }
                if (flags.notesComments) {
                    style.setProperty(OdfTableCellProperties.BackgroundColor, "#99CCFF");
                } else if (flags.nonUnique) {
                    style.setProperty(OdfTableCellProperties.BackgroundColor, "#FFFFCC");
                }
                return name;
            });
        }
    }
}
