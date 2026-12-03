package org.truetranslation.omegat.tabularexport.export;

import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;
import org.truetranslation.omegat.tabularexport.model.ExportRow;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class XlsxExporter implements TabularExporter {
    @Override public String getId() { return "xlsx"; }
    @Override public String getLabel() { return "Excel Workbook (.xlsx)"; }
    @Override public String getExtension() { return "xlsx"; }
    @Override public Set<ExportLayout> getSupportedLayouts() {
        return EnumSet.of(ExportLayout.FLAT, ExportLayout.PER_FILE, ExportLayout.MULTI_SHEET);
    }

    @Override
    public void export(ExportContext ctx) throws IOException {
        if (ctx.getLayout() == ExportLayout.PER_FILE) {
            Files.createDirectories(ctx.getOutputPath());
            for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
                String safeName = entry.getKey().replaceAll("[/\\\\]", "_") + ".xlsx";
                try (Workbook wb = new XSSFWorkbook()) {
                    populateSheet(wb, wb.createSheet("Segments"), entry.getKey(), ctx, entry.getValue(), null, -1);
                    saveWorkbook(wb, ctx.getOutputPath().resolve(safeName));
                }
            }
            return;
        }

        try (Workbook wb = new XSSFWorkbook()) {
            if (ctx.getLayout() == ExportLayout.MULTI_SHEET) {
                writeMultiSheet(wb, ctx);
            } else {
                populateSheet(wb, wb.createSheet("Segments"), ctx.getProjectName(), ctx, ctx.getRows(), null, -1);
            }
            saveWorkbook(wb, ctx.getOutputPath());
        }
    }

    private void writeMultiSheet(Workbook wb, ExportContext ctx) {
        CreationHelper helper = wb.getCreationHelper();
        boolean includeMaster = ctx.getConfig().isMasterSheetEnabled();
        String masterName = Messages.plain("sheet.master");
        Sheet master = includeMaster ? wb.createSheet(masterName) : null;

        if (master != null) {
            CellStyle titleStyle = createBannerStyle(wb);
            CellStyle headerStyle = createHeaderStyle(wb);

            Row titleRow = master.createRow(0);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(ctx.getProjectName() + " (" + ctx.getSourceLang() + " > " + ctx.getTargetLang() + ")");
            titleCell.setCellStyle(titleStyle);
            master.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));

            Row colRow = master.createRow(1);
            Cell c0 = colRow.createCell(0);
            c0.setCellValue(Messages.format("sheet.projectFiles", ctx.getRowsByFile().size()));
            c0.setCellStyle(headerStyle);
            Cell c1 = colRow.createCell(1);
            c1.setCellValue(Messages.plain("sheet.sheetName"));
            c1.setCellStyle(headerStyle);
        }

        int sheetIdx = 1;
        for (Map.Entry<String, List<ExportRow>> entry : ctx.getRowsByFile().entrySet()) {
            String sheetName = Integer.toString(sheetIdx);
            int masterRowIdx = sheetIdx + 1;

            if (master != null) {
                Row r = master.createRow(masterRowIdx);
                Cell fileCell = r.createCell(0);
                fileCell.setCellValue(entry.getKey());
                Hyperlink toSheet = helper.createHyperlink(HyperlinkType.DOCUMENT);
                toSheet.setAddress("'" + sheetName + "'!A1");
                fileCell.setHyperlink(toSheet);
                r.createCell(1).setCellValue(sheetName);
            }

            Sheet fileSheet = wb.createSheet(sheetName);
            populateSheet(wb, fileSheet, entry.getKey(), ctx, entry.getValue(), includeMaster ? masterName : null, masterRowIdx + 1);
            sheetIdx++;
        }
        if (master != null) {
            master.setColumnWidth(0, 80 * 256);
            master.setColumnWidth(1, 16 * 256);
        }
    }

    private void populateSheet(
        Workbook wb, Sheet sheet, String bannerText, ExportContext ctx,
        List<ExportRow> rows, String masterSheetName, int masterRow1Based
    ) {
        ExportConfig cfg = ctx.getConfig();
        CellStyle bannerStyle = createBannerStyle(wb);
        CellStyle headerStyle = createHeaderStyle(wb);
        short dateFormatIdx = wb.createDataFormat().getFormat(cfg.getDateFormat());
        Map<String, CellStyle> styleCache = new HashMap<>();

        int colCount = Math.max(1, ctx.getColumns().size());
        Row bannerRow = sheet.createRow(0);
        Cell bannerCell = bannerRow.createCell(0);
        bannerCell.setCellValue(bannerText);
        bannerCell.setCellStyle(bannerStyle);
        if (colCount > 1) sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colCount - 1));
        if (masterSheetName != null) {
            Hyperlink back = wb.getCreationHelper().createHyperlink(HyperlinkType.DOCUMENT);
            back.setAddress("'" + masterSheetName + "'!A" + masterRow1Based);
            bannerCell.setHyperlink(back);
        }

        Row headerRow = sheet.createRow(1);
        for (int c = 0; c < ctx.getColumns().size(); c++) {
            Cell cell = headerRow.createCell(c);
            cell.setCellValue(ctx.getColumns().get(c).header);
            cell.setCellStyle(headerStyle);
        }

        int rIdx = 2;
        for (ExportRow row : rows) {
            Row excelRow = sheet.createRow(rIdx++);
            boolean para = cfg.isMarkParagraphStart() && row.isParagraphStart();
            boolean dup = cfg.isMarkNonUnique() && row.isDuplicate();
            boolean alt = cfg.isMarkAlternative() && row.isAlternative();
            boolean note = cfg.isMarkNotesComments() && (row.hasNote() || row.hasComment());
            String baseKey = (para ? "P" : "") + (dup ? "D" : "") + (alt ? "A" : "") + (note ? "N" : "");

            for (int c = 0; c < ctx.getColumns().size(); c++) {
                ExportField field = ctx.getColumns().get(c).field;
                Cell cell = excelRow.createCell(c);
                if (field.isNumeric()) {
                    Double num = row.getNumericValue(field);
                    if (num != null) cell.setCellValue(num);
                    else cell.setCellValue(row.get(field));
                    cell.setCellStyle(styleCache.computeIfAbsent(baseKey, k -> buildRowStyle(wb, para, dup, alt, note, (short) -1)));
                } else if (field.isDate()) {
                    long ts = row.getTimestamp(field);
                    if (ts > 0L) {
                        cell.setCellValue(new Date(ts));
                        cell.setCellStyle(styleCache.computeIfAbsent(baseKey + "|DT", k -> buildRowStyle(wb, para, dup, alt, note, dateFormatIdx)));
                    } else {
                        cell.setCellValue("");
                        cell.setCellStyle(styleCache.computeIfAbsent(baseKey, k -> buildRowStyle(wb, para, dup, alt, note, (short) -1)));
                    }
                } else {
                    cell.setCellValue(row.get(field));
                    cell.setCellStyle(styleCache.computeIfAbsent(baseKey, k -> buildRowStyle(wb, para, dup, alt, note, (short) -1)));
                }
            }
        }
        for (int c = 0; c < ctx.getColumns().size(); c++) {
            sheet.setColumnWidth(c, 28 * 256);
        }
    }

    private CellStyle buildRowStyle(Workbook wb, boolean para, boolean dup, boolean alt, boolean note, short dateFormatIdx) {
        CellStyle style = wb.createCellStyle();
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        if (dateFormatIdx >= 0) style.setDataFormat(dateFormatIdx);
        if (para) style.setBorderTop(BorderStyle.MEDIUM);
        if (alt) {
            Font f = wb.createFont();
            f.setBold(true);
            f.setItalic(true);
            style.setFont(f);
            style.setBorderLeft(BorderStyle.THICK);
        }
        if (note) {
            style.setFillForegroundColor(IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        } else if (dup) {
            style.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        return style;
    }

    private CellStyle createBannerStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 13);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_80_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private CellStyle createHeaderStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void saveWorkbook(Workbook wb, Path target) throws IOException {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        try (OutputStream out = Files.newOutputStream(target)) {
            wb.write(out);
        }
    }
}
