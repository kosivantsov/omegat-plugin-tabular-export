package org.truetranslation.omegat.tabularexport.gui;

import org.omegat.core.Core;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.core.ExportService;
import org.truetranslation.omegat.tabularexport.core.ExportValidationException;
import org.truetranslation.omegat.tabularexport.export.TabularExporter;
import org.truetranslation.omegat.tabularexport.model.*;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class TabularExportDialog extends JDialog {
    private static final int ROW_HEIGHT = 28;

    private final Path projectRoot;
    private ExportConfig config;
    private final ExportService service = new ExportService();
    private final Map<String, TabularExporter> exporters;

    private JComboBox<String> formatCombo;
    private JComboBox<ExportLayout> layoutCombo;
    private JComboBox<ExportScope> scopeCombo;
    private JPanel rangeRowPanel;
    private JTextField rangeField;
    private JPanel onlyFilteredRowPanel;
    private JCheckBox onlyFilteredCheck;
    private JComboBox<TagMode> tagModeCombo;
    private JPanel placeholderRowPanel;
    private JTextField placeholderField;
    private JTextField outputDirField;
    private JTextField filenameField;
    private JCheckBox keepOpenCheck;

    private JPanel topContainer;
    private JPanel csvOptionsPanel;
    private JPanel txtOptionsPanel;
    private JPanel sheetOptionsPanel;

    private JTextField csvSepField;
    private JTextField csvQuoteField;
    private JComboBox<CsvOptions.QuotePolicy> csvQuotePolicyCombo;
    private JComboBox<CsvOptions.QuoteEscapeMode> csvEscapeCombo;
    private JComboBox<CsvOptions.LineBreakMode> csvLineBreakCombo;

    private JComboBox<TextOptions.SeparatorMode> txtSepModeCombo;
    private JPanel txtCustomSepRow;
    private JTextField txtCustomSepField;
    private JCheckBox txtIncludeHeadersCheck;
    private JCheckBox txtCombineParaCheck;

    private JCheckBox sheetMasterCheck;
    private JCheckBox sheetParaCheck;
    private JCheckBox sheetDupCheck;
    private JCheckBox sheetAltCheck;
    private JCheckBox sheetNotesCheck;

    private ColumnTableModel columnTableModel;
    private JTable columnTable;
    private VariablesReferenceDialog varsDialog;

    private boolean updatingUi = false;
    private boolean dirty = false;

    public TabularExportDialog(Frame owner) {
        super(owner, Messages.plain("dialog.title"), true);
        this.projectRoot = Paths.get(Core.getProject().getProjectProperties().getProjectRoot());
        this.exporters = service.getAvailableExporters(projectRoot);
        this.config = ExportConfig.loadEffective(projectRoot, exporters);
        initUi();
        applyConfigToUi();
        keepOpenCheck.setSelected(ExportConfig.loadKeepWindowOpen());
        keepOpenCheck.addActionListener(e -> saveKeepOpenPreference());
        UiUtils.installEscapeClose(this);
        setResizable(true);
        setSize(860, 820);
        setLocationRelativeTo(owner);
    }

    private void initUi() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        formatCombo = new JComboBox<>(exporters.keySet().toArray(new String[0]));
        layoutCombo = new JComboBox<>(ExportLayout.values());
        scopeCombo = new JComboBox<>(ExportScope.values());
        rangeField = new JTextField();
        rangeField.setToolTipText(Messages.plain("dialog.tooltip.range"));
        onlyFilteredCheck = UiUtils.checkBox(Messages.get("dialog.label.onlyFiltered"));
        tagModeCombo = new JComboBox<>(TagMode.values());
        placeholderField = new JTextField();
        outputDirField = new JTextField();
        filenameField = new JTextField();

        JButton defFormatBtn = makeDefaultBtn("default.format", "dialog.label.format", "dialog.button.setDefault.format",
            () -> (String) formatCombo.getSelectedItem());
        JButton defLayoutBtn = makeDefaultBtn("default.layout", "dialog.label.layout", "dialog.button.setDefault.layout",
            () -> ((ExportLayout) layoutCombo.getSelectedItem()).name());
        JButton defScopeBtn = makeDefaultBtn("default.scope", "dialog.label.scope", "dialog.button.setDefault.scope",
            () -> ((ExportScope) scopeCombo.getSelectedItem()).name());

        JButton browseBtn = UiUtils.button(Messages.get("dialog.button.browse"));
        browseBtn.addActionListener(e -> browseOutputDir());

        form.add(labeledRow("dialog.label.format", formatCombo, withRightButton(formatCombo, defFormatBtn)));
        form.add(labeledRow("dialog.label.layout", layoutCombo, withRightButton(layoutCombo, defLayoutBtn)));
        form.add(labeledRow("dialog.label.scope", scopeCombo, withRightButton(scopeCombo, defScopeBtn)));
        rangeRowPanel = labeledRow("dialog.label.range", rangeField, rangeField);
        form.add(rangeRowPanel);
        onlyFilteredRowPanel = labeledRow(null, null, onlyFilteredCheck);
        form.add(onlyFilteredRowPanel);
        form.add(labeledRow("dialog.label.tagMode", tagModeCombo, tagModeCombo));
        placeholderRowPanel = labeledRow("dialog.label.tagPlaceholder", placeholderField, placeholderField);
        form.add(placeholderRowPanel);
        form.add(labeledRow("dialog.label.outputDir", outputDirField, withRightButton(outputDirField, browseBtn)));
        form.add(labeledRow("dialog.label.filenameTemplate", filenameField, filenameField));

        csvOptionsPanel = buildCsvOptionsPanel();
        txtOptionsPanel = buildTxtOptionsPanel();
        sheetOptionsPanel = buildSheetOptionsPanel();

        topContainer.add(form);
        topContainer.add(Box.createVerticalStrut(6));
        topContainer.add(csvOptionsPanel);
        topContainer.add(txtOptionsPanel);
        topContainer.add(sheetOptionsPanel);

        columnTableModel = new ColumnTableModel(config.getColumnSpecs(), this::markDirty);
        columnTable = new JTable(columnTableModel);
        columnTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        columnTable.getColumnModel().getColumn(0).setPreferredWidth(200);
        columnTable.getColumnModel().getColumn(1).setPreferredWidth(340);
        columnTable.getColumnModel().getColumn(2).setPreferredWidth(70);

        JScrollPane tableScroll = new JScrollPane(columnTable);
        tableScroll.setPreferredSize(new Dimension(780, 260));
        tableScroll.setMinimumSize(new Dimension(500, 180));

        JPanel colPanel = new JPanel(new BorderLayout(5, 5));
        colPanel.setBorder(BorderFactory.createTitledBorder(Messages.plain("dialog.section.columns")));
        colPanel.add(tableScroll, BorderLayout.CENTER);

        JPanel colButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton upBtn = UiUtils.button(Messages.get("dialog.button.up"));
        upBtn.addActionListener(e -> moveSelected(-1));
        JButton downBtn = UiUtils.button(Messages.get("dialog.button.down"));
        downBtn.addActionListener(e -> moveSelected(1));
        JButton allBtn = UiUtils.button(Messages.get("dialog.button.selectAll"));
        allBtn.addActionListener(e -> { columnTableModel.setAllEnabled(true); markDirty(); });
        JButton noneBtn = UiUtils.button(Messages.get("dialog.button.selectNone"));
        noneBtn.addActionListener(e -> { columnTableModel.setAllEnabled(false); markDirty(); });
        colButtons.add(upBtn);
        colButtons.add(downBtn);
        colButtons.add(allBtn);
        colButtons.add(noneBtn);
        colPanel.add(colButtons, BorderLayout.SOUTH);

        JPanel bottomBar = new JPanel(new BorderLayout());
        JPanel leftBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton varsBtn = UiUtils.button(Messages.get("dialog.button.variables"));
        varsBtn.addActionListener(e -> showVariablesDialog());
        keepOpenCheck = UiUtils.checkBox(Messages.get("dialog.opt.keepOpen"));
        leftBar.add(varsBtn);
        leftBar.add(keepOpenCheck);

        JPanel rightBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton saveProfileBtn = UiUtils.button(Messages.get("dialog.button.saveProfile"));
        saveProfileBtn.addActionListener(e -> saveProfilePrompt());
        JButton removeDefaultsBtn = UiUtils.button(Messages.get("dialog.button.removeDefaults"));
        removeDefaultsBtn.addActionListener(e -> removeDefaults());
        JButton exportBtn = UiUtils.button(Messages.get("dialog.button.export"));
        exportBtn.addActionListener(e -> runExport());
        JButton cancelBtn = UiUtils.button(Messages.get("dialog.button.cancel"));
        cancelBtn.addActionListener(e -> dispose());
        rightBar.add(saveProfileBtn);
        rightBar.add(removeDefaultsBtn);
        rightBar.add(exportBtn);
        rightBar.add(cancelBtn);

        bottomBar.add(leftBar, BorderLayout.WEST);
        bottomBar.add(rightBar, BorderLayout.EAST);

        root.add(topContainer, BorderLayout.NORTH);
        root.add(colPanel, BorderLayout.CENTER);
        root.add(bottomBar, BorderLayout.SOUTH);
        setContentPane(root);

        attachListeners();
    }

    /** A label (with mnemonic taken from the bundle key) next to a field. A null key gives an empty label. */
    private JPanel labeledRow(String labelKey, Component labelFor, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        JLabel lbl = new JLabel();
        if (labelKey != null) UiUtils.apply(lbl, Messages.get(labelKey), labelFor);
        lbl.setPreferredSize(new Dimension(200, ROW_HEIGHT));
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, ROW_HEIGHT));
        row.add(lbl, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
        return row;
    }

    private JPanel withRightButton(JComponent main, JButton btn) {
        JPanel p = new JPanel(new BorderLayout(4, 0));
        main.setPreferredSize(new Dimension(main.getPreferredSize().width, ROW_HEIGHT));
        btn.setPreferredSize(new Dimension(btn.getPreferredSize().width, ROW_HEIGHT));
        p.add(main, BorderLayout.CENTER);
        p.add(btn, BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT));
        return p;
    }

    private JButton makeDefaultBtn(String propKey, String fieldLabelKey, String buttonKey, java.util.function.Supplier<String> valueSupplier) {
        JButton btn = UiUtils.button(Messages.get(buttonKey));
        btn.setToolTipText(Messages.plain("dialog.button.setDefault.tooltip"));
        btn.addActionListener(e -> {
            String val = valueSupplier.get();
            if (val == null) return;
            String fieldLabel = Messages.plain(fieldLabelKey).replace(":", "");
            int choice = ChoiceDialog.show(
                this,
                Messages.plain("startupDefault.title"),
                Messages.format("startupDefault.message", val, fieldLabel),
                JOptionPane.QUESTION_MESSAGE,
                new String[]{
                    Messages.get("startupDefault.global"),
                    Messages.get("startupDefault.project"),
                    Messages.get("startupDefault.cancel")
                },
                0
            );
            if (choice != 0 && choice != 1) return;
            Path target = (choice == 0) ? ExportConfig.getGlobalConfigPath() : ExportConfig.getProjectConfigPath(projectRoot);
            String scopeLabel = Messages.plain(choice == 0 ? "startupDefault.global" : "startupDefault.project");
            try {
                ExportConfig.saveStartupDefault(target, propKey, val);
                JOptionPane.showMessageDialog(this, Messages.format("msg.startupDefaultSaved", fieldLabel, val, scopeLabel),
                    Messages.plain("dialog.title"), JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                showError(Messages.format("msg.configSaveError", ex.getMessage()));
            }
        });
        return btn;
    }

    private void saveKeepOpenPreference() {
        try {
            ExportConfig.saveKeepWindowOpen(keepOpenCheck.isSelected());
        } catch (Exception ex) {
            showError(Messages.format("msg.configSaveError", ex.getMessage()));
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.plain("dialog.title"), JOptionPane.ERROR_MESSAGE);
    }

    private JPanel buildCsvOptionsPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createTitledBorder(Messages.plain("dialog.section.csvOptions")));
        csvSepField = new JTextField(",");
        csvQuoteField = new JTextField("\"");
        csvQuotePolicyCombo = new JComboBox<>(CsvOptions.QuotePolicy.values());
        csvEscapeCombo = new JComboBox<>(CsvOptions.QuoteEscapeMode.values());
        csvLineBreakCombo = new JComboBox<>(CsvOptions.LineBreakMode.values());

        p.add(labeledRow("csv.label.separator", csvSepField, csvSepField));
        p.add(labeledRow("csv.label.quoteChar", csvQuoteField, csvQuoteField));
        p.add(labeledRow("csv.label.quoteMode", csvQuotePolicyCombo, csvQuotePolicyCombo));
        p.add(labeledRow("csv.label.quoteEscape", csvEscapeCombo, csvEscapeCombo));
        p.add(labeledRow("csv.label.lineBreaks", csvLineBreakCombo, csvLineBreakCombo));
        return p;
    }

    private JPanel buildTxtOptionsPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createTitledBorder(Messages.plain("dialog.section.txtOptions")));
        txtSepModeCombo = new JComboBox<>(TextOptions.SeparatorMode.values());
        txtCustomSepField = new JTextField("---");
        txtIncludeHeadersCheck = UiUtils.checkBox(Messages.get("txt.opt.includeHeaders"));
        txtCombineParaCheck = UiUtils.checkBox(Messages.get("txt.opt.combineParagraphs"));

        p.add(labeledRow("txt.label.separatorMode", txtSepModeCombo, txtSepModeCombo));
        txtCustomSepRow = labeledRow("txt.label.customSeparator", txtCustomSepField, txtCustomSepField);
        p.add(txtCustomSepRow);

        JPanel checks = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        checks.add(txtIncludeHeadersCheck);
        checks.add(txtCombineParaCheck);
        checks.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
        p.add(checks);
        return p;
    }

    private JPanel buildSheetOptionsPanel() {
        JPanel p = new JPanel(new GridLayout(0, 2, 8, 4));
        p.setBorder(BorderFactory.createTitledBorder(Messages.plain("dialog.section.sheetOptions")));
        sheetMasterCheck = UiUtils.checkBox(Messages.get("sheet.opt.master"));
        sheetParaCheck = UiUtils.checkBox(Messages.get("sheet.opt.paragraphStart"));
        sheetDupCheck = UiUtils.checkBox(Messages.get("sheet.opt.nonUnique"));
        sheetAltCheck = UiUtils.checkBox(Messages.get("sheet.opt.alternative"));
        sheetNotesCheck = UiUtils.checkBox(Messages.get("sheet.opt.notesComments"));
        p.add(sheetMasterCheck);
        p.add(sheetParaCheck);
        p.add(sheetDupCheck);
        p.add(sheetAltCheck);
        p.add(sheetNotesCheck);
        return p;
    }

    private void attachListeners() {
        formatCombo.addActionListener(e -> onProfileSelectorChanged());
        layoutCombo.addActionListener(e -> onProfileSelectorChanged());
        scopeCombo.addActionListener(e -> onProfileSelectorChanged());

        DocumentListener dl = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { markDirty(); refreshVarsDialogIfOpen(); }
            @Override public void removeUpdate(DocumentEvent e) { markDirty(); refreshVarsDialogIfOpen(); }
            @Override public void changedUpdate(DocumentEvent e) { markDirty(); refreshVarsDialogIfOpen(); }
        };
        rangeField.getDocument().addDocumentListener(dl);
        placeholderField.getDocument().addDocumentListener(dl);
        outputDirField.getDocument().addDocumentListener(dl);
        filenameField.getDocument().addDocumentListener(dl);
        csvSepField.getDocument().addDocumentListener(dl);
        csvQuoteField.getDocument().addDocumentListener(dl);
        txtCustomSepField.getDocument().addDocumentListener(dl);

        onlyFilteredCheck.addActionListener(e -> markDirty());
        tagModeCombo.addActionListener(e -> { updateDynamicControls(); markDirty(); });
        csvQuotePolicyCombo.addActionListener(e -> markDirty());
        csvEscapeCombo.addActionListener(e -> markDirty());
        csvLineBreakCombo.addActionListener(e -> markDirty());
        txtSepModeCombo.addActionListener(e -> { updateDynamicControls(); markDirty(); });
        txtIncludeHeadersCheck.addActionListener(e -> markDirty());
        txtCombineParaCheck.addActionListener(e -> markDirty());
        sheetMasterCheck.addActionListener(e -> markDirty());
        sheetParaCheck.addActionListener(e -> markDirty());
        sheetDupCheck.addActionListener(e -> markDirty());
        sheetAltCheck.addActionListener(e -> markDirty());
        sheetNotesCheck.addActionListener(e -> markDirty());
    }

    private void markDirty() {
        if (!updatingUi) dirty = true;
    }

    private void refreshVarsDialogIfOpen() {
        if (varsDialog != null && varsDialog.isDisplayable()) {
            varsDialog.refresh((ExportScope) scopeCombo.getSelectedItem(), rangeField.getText());
        }
    }

    private void onProfileSelectorChanged() {
        if (updatingUi) return;
        String newFormat = (String) formatCombo.getSelectedItem();
        ExportLayout newLayout = (ExportLayout) layoutCombo.getSelectedItem();
        ExportScope newScope = (ExportScope) scopeCombo.getSelectedItem();
        if (newFormat == null || newLayout == null || newScope == null) return;

        TabularExporter exp = exporters.get(newFormat.toLowerCase());
        if (exp != null && !exp.getSupportedLayouts().contains(newLayout)) {
            newLayout = exp.getSupportedLayouts().iterator().next();
        }

        String oldKey = config.getProfileKey();
        String newKey = newFormat.toLowerCase() + ":" + newLayout.name() + ":" + newScope.name();
        if (oldKey.equals(newKey)) {
            updateDynamicControls();
            refreshVarsDialogIfOpen();
            return;
        }

        if (dirty) {
            int choice = ChoiceDialog.show(
                this,
                Messages.plain("profile.unsaved.title"),
                Messages.format("profile.unsaved.message", oldKey, newKey),
                JOptionPane.QUESTION_MESSAGE,
                new String[]{
                    Messages.get("profile.unsaved.saveGlobal"),
                    Messages.get("profile.unsaved.saveProject"),
                    Messages.get("profile.unsaved.discard"),
                    Messages.get("profile.unsaved.keep")
                },
                2
            );
            if (choice == 0) {
                saveCurrentProfileQuietly(ExportConfig.getGlobalConfigPath());
            } else if (choice == 1) {
                saveCurrentProfileQuietly(ExportConfig.getProjectConfigPath(projectRoot));
            } else if (choice == 3 || choice < 0) {
                config.setFormat(newFormat);
                config.setLayout(newLayout);
                config.setScope(newScope);
                updatingUi = true;
                rebuildLayoutCombo(newFormat, newLayout);
                updatingUi = false;
                updateDynamicControls();
                refreshVarsDialogIfOpen();
                return;
            }
        }

        config = ExportConfig.loadForProfile(projectRoot, newFormat, newLayout, newScope);
        applyConfigToUi();
        refreshVarsDialogIfOpen();
    }

    private void saveCurrentProfileQuietly(Path target) {
        syncNonProfileFieldsFromUi();
        try {
            config.saveProfileTo(target);
        } catch (Exception ex) {
            showError(Messages.format("msg.configSaveError", ex.getMessage()));
        }
    }

    private void saveProfilePrompt() {
        syncAllFromUi();
        int choice = ChoiceDialog.show(
            this,
            Messages.plain("saveProfile.title"),
            Messages.format("saveProfile.message", config.getProfileKey()),
            JOptionPane.QUESTION_MESSAGE,
            new String[]{
                Messages.get("saveProfile.global"),
                Messages.get("saveProfile.project"),
                Messages.get("saveProfile.cancel")
            },
            0
        );
        if (choice == 0) {
            saveDefaults(ExportConfig.getGlobalConfigPath(), "msg.configSavedGlobal");
        } else if (choice == 1) {
            saveDefaults(ExportConfig.getProjectConfigPath(projectRoot), "msg.configSavedProject");
        }
    }

    private void removeDefaults() {
        syncAllFromUi();
        RemoveDefaultsDialog dlg = new RemoveDefaultsDialog(this, config.getProfileKey());
        dlg.setVisible(true);
        RemoveDefaultsDialog.Action act = dlg.getSelectedAction();
        if (act == RemoveDefaultsDialog.Action.NONE) return;

        try {
            Path globalPath = ExportConfig.getGlobalConfigPath();
            Path projectPath = ExportConfig.getProjectConfigPath(projectRoot);
            if (act == RemoveDefaultsDialog.Action.GLOBAL_PROFILE || act == RemoveDefaultsDialog.Action.BOTH_PROFILE) {
                ExportConfig.removeProfile(globalPath, config.getFormat(), config.getLayout(), config.getScope());
            }
            if (act == RemoveDefaultsDialog.Action.PROJECT_PROFILE || act == RemoveDefaultsDialog.Action.BOTH_PROFILE) {
                ExportConfig.removeProfile(projectPath, config.getFormat(), config.getLayout(), config.getScope());
            }
            if (act == RemoveDefaultsDialog.Action.GLOBAL_ALL || act == RemoveDefaultsDialog.Action.BOTH_ALL) {
                ExportConfig.removeAllDefaults(globalPath);
            }
            if (act == RemoveDefaultsDialog.Action.PROJECT_ALL || act == RemoveDefaultsDialog.Action.BOTH_ALL) {
                ExportConfig.removeAllDefaults(projectPath);
            }
            config = ExportConfig.loadForProfile(projectRoot, config.getFormat(), config.getLayout(), config.getScope());
            applyConfigToUi();
            JOptionPane.showMessageDialog(this, Messages.plain("remove.done"),
                Messages.plain("remove.title"), JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            showError(Messages.format("msg.configSaveError", ex.getMessage()));
        }
    }

    private void applyConfigToUi() {
        updatingUi = true;
        try {
            formatCombo.setSelectedItem(config.getFormat());
            rebuildLayoutCombo(config.getFormat(), config.getLayout());
            scopeCombo.setSelectedItem(config.getScope());
            rangeField.setText(config.getRange());
            onlyFilteredCheck.setSelected(config.isOnlyFiltered());
            tagModeCombo.setSelectedItem(config.getTagMode());
            placeholderField.setText(config.getTagPlaceholder());
            outputDirField.setText(config.getOutputDir());
            filenameField.setText(config.getFilenameTemplate());

            CsvOptions csv = config.getCsvOptions();
            csvSepField.setText("\t".equals(csv.getSeparator()) ? "\\t" : csv.getSeparator());
            csvQuoteField.setText(Character.toString(csv.getQuoteChar()));
            csvQuotePolicyCombo.setSelectedItem(csv.getQuotePolicy());
            csvEscapeCombo.setSelectedItem(csv.getQuoteEscapeMode());
            csvLineBreakCombo.setSelectedItem(csv.getLineBreakMode());

            TextOptions txt = config.getTextOptions();
            txtSepModeCombo.setSelectedItem(txt.getSeparatorMode());
            txtCustomSepField.setText(txt.getCustomSeparator());
            txtIncludeHeadersCheck.setSelected(txt.isIncludeHeaders());
            txtCombineParaCheck.setSelected(txt.isCombineParagraphs());

            sheetMasterCheck.setSelected(config.isMasterSheetEnabled());
            sheetParaCheck.setSelected(config.isMarkParagraphStart());
            sheetDupCheck.setSelected(config.isMarkNonUnique());
            sheetAltCheck.setSelected(config.isMarkAlternative());
            sheetNotesCheck.setSelected(config.isMarkNotesComments());

            columnTableModel.setSpecs(config.getColumnSpecs());
            updateDynamicControls();
            dirty = false;
        } finally {
            updatingUi = false;
        }
    }

    private void rebuildLayoutCombo(String formatId, ExportLayout desired) {
        TabularExporter exp = exporters.get(formatId != null ? formatId.toLowerCase() : "");
        Set<ExportLayout> supported = exp != null ? exp.getSupportedLayouts() : EnumSet.allOf(ExportLayout.class);
        layoutCombo.removeAllItems();
        for (ExportLayout l : supported) layoutCombo.addItem(l);
        if (supported.contains(desired)) layoutCombo.setSelectedItem(desired);
        else if (!supported.isEmpty()) layoutCombo.setSelectedItem(supported.iterator().next());
    }

    private void updateDynamicControls() {
        String fmt = (String) formatCombo.getSelectedItem();
        boolean isCsv = "csv".equalsIgnoreCase(fmt) || "tsv".equalsIgnoreCase(fmt);
        boolean isTxt = "txt".equalsIgnoreCase(fmt);
        boolean isSheet = "xlsx".equalsIgnoreCase(fmt) || "ods".equalsIgnoreCase(fmt);

        csvOptionsPanel.setVisible(isCsv);
        txtOptionsPanel.setVisible(isTxt);
        sheetOptionsPanel.setVisible(isSheet);

        rangeRowPanel.setVisible(scopeCombo.getSelectedItem() == ExportScope.RANGE);
        placeholderRowPanel.setVisible(tagModeCombo.getSelectedItem() == TagMode.PLACEHOLDER);
        txtCustomSepRow.setVisible(txtSepModeCombo.getSelectedItem() == TextOptions.SeparatorMode.CUSTOM);

        boolean hasFilter = Core.getEditor() != null && Core.getEditor().getFilter() != null;
        onlyFilteredRowPanel.setVisible(hasFilter);
        if (!hasFilter) onlyFilteredCheck.setSelected(false);

        sheetMasterCheck.setVisible(layoutCombo.getSelectedItem() == ExportLayout.MULTI_SHEET);

        topContainer.revalidate();
        topContainer.repaint();
    }

    private void browseOutputDir() {
        Path start = Paths.get(outputDirField.getText().trim());
        if (!start.isAbsolute()) start = projectRoot.resolve(start);
        if (!Files.isDirectory(start)) start = projectRoot;
        JFileChooser chooser = new JFileChooser(start.toFile());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            outputDirField.setText(chooser.getSelectedFile().getAbsolutePath());
            markDirty();
        }
    }

    private void showVariablesDialog() {
        ExportScope curScope = (ExportScope) scopeCombo.getSelectedItem();
        if (varsDialog == null || !varsDialog.isDisplayable()) {
            varsDialog = new VariablesReferenceDialog(this, Core.getProject().getProjectProperties(), curScope, rangeField.getText());
        } else {
            varsDialog.refresh(curScope, rangeField.getText());
        }
        varsDialog.setVisible(true);
        varsDialog.toFront();
    }

    private void moveSelected(int delta) {
        stopEditing();
        int idx = columnTable.getSelectedRow();
        int target = idx + delta;
        if (idx < 0 || target < 0 || target >= columnTableModel.getRowCount()) return;
        columnTableModel.moveRow(idx, target);
        columnTable.setRowSelectionInterval(target, target);
        markDirty();
    }

    private void stopEditing() {
        if (columnTable.isEditing()) columnTable.getCellEditor().stopCellEditing();
    }

    private void syncNonProfileFieldsFromUi() {
        stopEditing();
        config.setRange(rangeField.getText().trim());
        config.setOnlyFiltered(onlyFilteredCheck.isSelected());
        config.setTagMode((TagMode) tagModeCombo.getSelectedItem());
        config.setTagPlaceholder(placeholderField.getText());
        config.setOutputDir(outputDirField.getText().trim());
        config.setFilenameTemplate(filenameField.getText().trim());
        config.setColumnSpecs(columnTableModel.getSpecs());

        CsvOptions csv = config.getCsvOptions();
        String sep = csvSepField.getText();
        csv.setSeparator("\\t".equals(sep) ? "\t" : sep);
        String q = csvQuoteField.getText();
        if (!q.isEmpty()) csv.setQuoteChar(q.charAt(0));
        csv.setQuotePolicy((CsvOptions.QuotePolicy) csvQuotePolicyCombo.getSelectedItem());
        csv.setQuoteEscapeMode((CsvOptions.QuoteEscapeMode) csvEscapeCombo.getSelectedItem());
        csv.setLineBreakMode((CsvOptions.LineBreakMode) csvLineBreakCombo.getSelectedItem());

        TextOptions txt = config.getTextOptions();
        txt.setSeparatorMode((TextOptions.SeparatorMode) txtSepModeCombo.getSelectedItem());
        txt.setCustomSeparator(txtCustomSepField.getText());
        txt.setIncludeHeaders(txtIncludeHeadersCheck.isSelected());
        txt.setCombineParagraphs(txtCombineParaCheck.isSelected());

        config.setMasterSheetEnabled(sheetMasterCheck.isSelected());
        config.setMarkParagraphStart(sheetParaCheck.isSelected());
        config.setMarkNonUnique(sheetDupCheck.isSelected());
        config.setMarkAlternative(sheetAltCheck.isSelected());
        config.setMarkNotesComments(sheetNotesCheck.isSelected());
    }

    private void syncAllFromUi() {
        config.setFormat((String) formatCombo.getSelectedItem());
        config.setLayout((ExportLayout) layoutCombo.getSelectedItem());
        config.setScope((ExportScope) scopeCombo.getSelectedItem());
        syncNonProfileFieldsFromUi();
    }

    private void saveDefaults(Path target, String msgKey) {
        syncAllFromUi();
        try {
            config.saveProfileTo(target);
            dirty = false;
            JOptionPane.showMessageDialog(this, Messages.format(msgKey, config.getProfileKey(), target),
                Messages.plain("dialog.title"), JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            showError(Messages.format("msg.configSaveError", ex.getMessage()));
        }
    }

    private void runExport() {
        syncAllFromUi();
        try {
            String currentFile = Core.getEditor() != null ? Core.getEditor().getCurrentFile() : null;
            ExportService.ExportResult result = service.runExport(
                Core.getProject(), config, currentFile,
                Core.getEditor() != null ? Core.getEditor().getFilter() : null,
                false
            );
            String title = result.fallbacks.isEmpty() ? Messages.plain("dialog.title") : Messages.plain("msg.fallbackTitle");
            int msgType = result.fallbacks.isEmpty() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE;
            StringBuilder body = new StringBuilder();
            if (!result.fallbacks.isEmpty()) {
                String details = result.fallbacks.stream().map(FallbackNotice::getMessage).collect(Collectors.joining("\n- ", "- ", ""));
                body.append(Messages.plain("msg.fallbackHeader")).append("\n").append(details).append("\n\n");
            }
            body.append(Messages.format("msg.exportSuccess", result.exportedSegments, result.outputPath));

            int choice = ChoiceDialog.show(this, title, body.toString(), msgType,
                new String[]{
                    Messages.get("exportDone.openFile"),
                    Messages.get("exportDone.openFolder"),
                    Messages.get("exportDone.close")
                }, 2);
            if (choice == 0) {
                openTarget(result.outputPath.toFile());
            } else if (choice == 1) {
                File folder = Files.isDirectory(result.outputPath) ? result.outputPath.toFile() : result.outputPath.getParent().toFile();
                openTarget(folder);
            }
            if (!keepOpenCheck.isSelected()) {
                dispose();
            }
        } catch (ExportValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), Messages.plain("msg.invalidInputTitle"), JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            showError(Messages.format("msg.exportError", ex.getMessage()));
        }
    }

    private void openTarget(File target) {
        try {
            UiUtils.openInDesktop(target);
        } catch (Exception ex) {
            showError(Messages.format("exportDone.openError", target, ex.getMessage()));
        }
    }

    @Override
    public void dispose() {
        if (varsDialog != null && varsDialog.isDisplayable()) varsDialog.dispose();
        super.dispose();
    }

    private static class ColumnTableModel extends AbstractTableModel {
        private final List<ColumnSpec> specs = new ArrayList<>();
        private final Runnable onChange;

        ColumnTableModel(List<ColumnSpec> initial, Runnable onChange) {
            this.onChange = onChange;
            setSpecs(initial);
        }

        void setSpecs(List<ColumnSpec> list) {
            specs.clear();
            for (ColumnSpec s : list) specs.add(new ColumnSpec(s.getField(), s.getHeaderTemplate(), s.isEnabled()));
            fireTableDataChanged();
        }

        List<ColumnSpec> getSpecs() { return specs; }

        void moveRow(int from, int to) {
            ColumnSpec moved = specs.remove(from);
            specs.add(to, moved);
            fireTableDataChanged();
        }

        void setAllEnabled(boolean enabled) {
            for (ColumnSpec s : specs) s.setEnabled(enabled);
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return specs.size(); }
        @Override public int getColumnCount() { return 3; }

        @Override
        public String getColumnName(int col) {
            if (col == 0) return Messages.plain("dialog.table.col.field");
            if (col == 1) return Messages.plain("dialog.table.col.header");
            return Messages.plain("dialog.table.col.enabled");
        }

        @Override public Class<?> getColumnClass(int col) { return col == 2 ? Boolean.class : String.class; }
        @Override public boolean isCellEditable(int row, int col) { return col == 1 || col == 2; }

        @Override
        public Object getValueAt(int row, int col) {
            ColumnSpec s = specs.get(row);
            if (col == 0) return s.getField().getDisplayName() + " (" + s.getField().getKey() + ")";
            if (col == 1) return s.getHeaderTemplate();
            return s.isEnabled();
        }

        @Override
        public void setValueAt(Object val, int row, int col) {
            ColumnSpec s = specs.get(row);
            if (col == 1) s.setHeaderTemplate(val != null ? val.toString() : "");
            else if (col == 2) s.setEnabled(Boolean.TRUE.equals(val));
            fireTableCellUpdated(row, col);
            onChange.run();
        }
    }
}
