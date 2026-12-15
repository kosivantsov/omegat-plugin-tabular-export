package org.truetranslation.omegat.tabularexport.gui;

import org.omegat.core.Core;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.Mnemonic;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.core.ExportService;
import org.truetranslation.omegat.tabularexport.core.ExportValidationException;
import org.truetranslation.omegat.tabularexport.export.ExporterOption;
//~ import org.truetranslation.omegat.tabularexport.export.ExporterRegistry; 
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

public class TabularExportDialog extends JDialog {
    private static final int ROW_HEIGHT = 28;

    private final Path projectRoot;
    private ExportConfig config;
    private final ExportService service = new ExportService();
    private final Map<String, TabularExporter> exporters;
    private int labelColWidth = 220;

    private JComboBox<String> formatCombo;
    private JComboBox<ExportLayout> layoutCombo;
    private JComboBox<ExportScope> scopeCombo;
    private JPanel rangeRowPanel;
    private JTextField rangeField;
    private JToggleButton advancedToggleBtn;
    private JPanel advancedPanel;

    private JPanel onlyFilteredRowPanel;
    private JCheckBox onlyFilteredCheck;
    private JCheckBox skipTagOnlyCheck;
    private JPanel tagModeRowPanel;
    private JComboBox<TagMode> tagModeCombo;
    private JPanel placeholderRowPanel;
    private JTextField placeholderField;
    private JCheckBox untranslatedSubCheck;
    private JTextField untranslatedSubField;
    private JButton insertSourceBtn;
    private JCheckBox emptySubCheck;
    private JTextField emptySubField;
    private JTextField outputDirField;
    private JTextField filenameField;

    private JPanel topContainer;
    private JPanel csvOptionsPanel;
    private JPanel txtOptionsPanel;
    private JPanel sheetOptionsPanel;
    private JPanel xliffOptionsPanel;
    private JPanel customOptionsPanel;
    private final Map<String, JComponent> customOptionControls = new LinkedHashMap<>();
    private JPanel colPanel;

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

    private JCheckBox xliffLowercaseCheck;
    private JCheckBox xliffPreserveSpaceCheck;
    private JTextField xliffCommentNoteField;
    private JTextField xliffNoteNoteField;
    private JCheckBox xliffFilenameMarkerCheck;
    private JCheckBox xliffRainbowCheck;
    private JCheckBox xliffRainbowApprovedCheck;
    private JComboBox<String> xliffStateCombo;
    private JPanel xliffStateCustomRow;
    private JTextField xliffStateCustomField;
    private JComboBox<String> xliffStateQualCombo;
    private JPanel xliffStateQualCustomRow;
    private JTextField xliffStateQualCustomField;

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
        UiUtils.installEscapeClose(this);
        setResizable(true);
        setMinimumSize(new Dimension(820, 180));
        pack();
        setLocationRelativeTo(owner);
    }

    private void initUi() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));

        JPanel basicForm = new JPanel();
        basicForm.setLayout(new BoxLayout(basicForm, BoxLayout.Y_AXIS));

        formatCombo = new JComboBox<>(exporters.keySet().toArray(new String[0]));
        layoutCombo = new JComboBox<>(ExportLayout.values());
        scopeCombo = new JComboBox<>(ExportScope.values());
        rangeField = new JTextField();
        rangeField.setToolTipText(Messages.plain("dialog.tooltip.range"));
        onlyFilteredCheck = UiUtils.checkBox(Messages.get("dialog.label.onlyFiltered"));
        skipTagOnlyCheck = UiUtils.checkBox(Messages.get("dialog.label.skipTagOnly"));
        tagModeCombo = new JComboBox<>(TagMode.values());
        placeholderField = new JTextField();
        untranslatedSubCheck = UiUtils.checkBox(Messages.get("dialog.label.untranslatedSub.active"));
        untranslatedSubField = new JTextField();
        untranslatedSubField.setToolTipText(Messages.plain("dialog.tooltip.subToken"));
        insertSourceBtn = new JButton("Insert ${source}");
        insertSourceBtn.addActionListener(e -> {
            untranslatedSubField.setText("${source}");
            markDirty();
        });
        emptySubCheck = UiUtils.checkBox(Messages.get("dialog.label.emptySub.active"));
        emptySubField = new JTextField();
        emptySubField.setToolTipText(Messages.plain("dialog.tooltip.subToken"));
        outputDirField = new JTextField();
        filenameField = new JTextField();

        labelColWidth = Math.max(220, Math.max(
            untranslatedSubCheck.getPreferredSize().width + 8,
            Math.max(emptySubCheck.getPreferredSize().width + 8, skipTagOnlyCheck.getPreferredSize().width + 8)
        ));

        JButton defFormatBtn = makeDefaultBtn("default.format", "dialog.label.format", "dialog.button.setDefault.format",
            () -> (String) formatCombo.getSelectedItem());
        JButton defLayoutBtn = makeDefaultBtn("default.layout", "dialog.label.layout", "dialog.button.setDefault.layout",
            () -> ((ExportLayout) layoutCombo.getSelectedItem()).name());
        JButton defScopeBtn = makeDefaultBtn("default.scope", "dialog.label.scope", "dialog.button.setDefault.scope",
            () -> ((ExportScope) scopeCombo.getSelectedItem()).name());

        JButton browseBtn = UiUtils.button(Messages.get("dialog.button.browse"));
        browseBtn.addActionListener(e -> browseOutputDir());

        basicForm.add(labeledRow("dialog.label.format", formatCombo, withRightButton(formatCombo, defFormatBtn)));
        basicForm.add(labeledRow("dialog.label.layout", layoutCombo, withRightButton(layoutCombo, defLayoutBtn)));
        basicForm.add(labeledRow("dialog.label.scope", scopeCombo, withRightButton(scopeCombo, defScopeBtn)));
        rangeRowPanel = labeledRow("dialog.label.range", rangeField, rangeField);
        basicForm.add(rangeRowPanel);

        onlyFilteredRowPanel = labeledRow(null, null, onlyFilteredCheck);
        basicForm.add(onlyFilteredRowPanel);

        //~ advancedToggleBtn = new JToggleButton();
        //~ advancedToggleBtn.setSelected(true);
        //~ UiUtils.apply(advancedToggleBtn, Messages.get("dialog.button.hideAdvanced"));
        //~ advancedToggleBtn.addActionListener(e -> updateDynamicControls());
        advancedToggleBtn = new JToggleButton();
        advancedToggleBtn.setSelected(ExportConfig.resolveInitialShowAdvanced());
        applyButtonText(advancedToggleBtn, Messages.get(
            advancedToggleBtn.isSelected() ? "dialog.button.hideAdvanced" : "dialog.button.showAdvanced"));
        advancedToggleBtn.addActionListener(e -> {
            saveShowAdvancedPreference();
            updateDynamicControls();
        });
        JPanel toggleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        toggleRow.add(advancedToggleBtn);
        toggleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 8));
        basicForm.add(toggleRow);

        advancedPanel = new JPanel();
        advancedPanel.setLayout(new BoxLayout(advancedPanel, BoxLayout.Y_AXIS));

        JPanel advForm = new JPanel();
        advForm.setLayout(new BoxLayout(advForm, BoxLayout.Y_AXIS));
        tagModeRowPanel = labeledRow("dialog.label.tagMode", tagModeCombo, tagModeCombo);
        advForm.add(tagModeRowPanel);
        placeholderRowPanel = labeledRow("dialog.label.tagPlaceholder", placeholderField, placeholderField);
        advForm.add(placeholderRowPanel);
        advForm.add(checkWithFieldRow(skipTagOnlyCheck, new JPanel()));
        advForm.add(checkWithFieldRow(untranslatedSubCheck, withRightButton(untranslatedSubField, insertSourceBtn)));
        advForm.add(checkWithFieldRow(emptySubCheck, emptySubField));
        advForm.add(labeledRow("dialog.label.outputDir", outputDirField, withRightButton(outputDirField, browseBtn)));
        advForm.add(labeledRow("dialog.label.filenameTemplate", filenameField, filenameField));

        csvOptionsPanel = buildCsvOptionsPanel();
        txtOptionsPanel = buildTxtOptionsPanel();
        sheetOptionsPanel = buildSheetOptionsPanel();
        xliffOptionsPanel = buildXliffOptionsPanel();
        customOptionsPanel = new JPanel();
        customOptionsPanel.setLayout(new BoxLayout(customOptionsPanel, BoxLayout.Y_AXIS));

        advancedPanel.add(advForm);
        advancedPanel.add(Box.createVerticalStrut(6));
        advancedPanel.add(csvOptionsPanel);
        advancedPanel.add(txtOptionsPanel);
        advancedPanel.add(sheetOptionsPanel);
        advancedPanel.add(xliffOptionsPanel);
        advancedPanel.add(customOptionsPanel);

        topContainer.add(basicForm);
        topContainer.add(advancedPanel);

        columnTableModel = new ColumnTableModel(config.getColumnSpecs(), this::markDirty);
        columnTable = new JTable(columnTableModel);
        columnTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        columnTable.getColumnModel().getColumn(0).setPreferredWidth(200);
        columnTable.getColumnModel().getColumn(1).setPreferredWidth(340);
        columnTable.getColumnModel().getColumn(2).setPreferredWidth(70);

        JScrollPane tableScroll = new JScrollPane(columnTable);
        tableScroll.setPreferredSize(new Dimension(780, 240));
        tableScroll.setMinimumSize(new Dimension(500, 160));

        colPanel = new JPanel(new BorderLayout(5, 5));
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

        //~ JPanel bottomBar = new JPanel(new BorderLayout());
        //~ JPanel leftBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        //~ JButton varsBtn = UiUtils.button(Messages.get("dialog.button.variables"));
        //~ varsBtn.addActionListener(e -> showVariablesDialog());
        //~ JButton prefsBtn = UiUtils.button(Messages.get("dialog.button.preferences"));
        //~ prefsBtn.addActionListener(e -> new PreferencesDialog(this).setVisible(true));
        //~ leftBar.add(varsBtn);
        //~ leftBar.add(prefsBtn);
        JPanel bottomBar = new JPanel();
        bottomBar.setLayout(new BoxLayout(bottomBar, BoxLayout.X_AXIS));
        JPanel leftBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton varsBtn = UiUtils.button(Messages.get("dialog.button.variables"));
        varsBtn.addActionListener(e -> showVariablesDialog());
        JButton prefsBtn = UiUtils.button(Messages.get("dialog.button.preferences"));
        prefsBtn.addActionListener(e -> new PreferencesDialog(this).setVisible(true));
        leftBar.add(varsBtn);
        leftBar.add(prefsBtn);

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

        //~ bottomBar.add(leftBar, BorderLayout.WEST);
        //~ bottomBar.add(rightBar, BorderLayout.EAST);
        bottomBar.add(leftBar);
        bottomBar.add(Box.createHorizontalGlue());
        bottomBar.add(rightBar);

        root.add(topContainer, BorderLayout.NORTH);
        root.add(colPanel, BorderLayout.CENTER);
        root.add(bottomBar, BorderLayout.SOUTH);
        setContentPane(root);

        attachListeners();
    }

    private JPanel labeledRow(String labelKey, Component labelFor, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        JLabel lbl = new JLabel();
        if (labelKey != null) UiUtils.apply(lbl, Messages.get(labelKey), labelFor);
        lbl.setPreferredSize(new Dimension(labelColWidth, ROW_HEIGHT));
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, ROW_HEIGHT));
        row.add(lbl, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
        return row;
    }

    private JPanel checkWithFieldRow(JCheckBox check, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        check.setPreferredSize(new Dimension(labelColWidth, ROW_HEIGHT));
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, ROW_HEIGHT));
        row.add(check, BorderLayout.WEST);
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

    private void saveShowAdvancedPreference() {
        try {
            ExportConfig.saveShowAdvancedOptions(advancedToggleBtn.isSelected());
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

    private JPanel buildXliffOptionsPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createTitledBorder(Messages.plain("dialog.section.xliffOptions")));

        xliffLowercaseCheck = UiUtils.checkBox(Messages.get("xliff.opt.lowercaseLangs"));
        xliffPreserveSpaceCheck = UiUtils.checkBox(Messages.get("xliff.opt.preserveSpace"));
        xliffCommentNoteField = new JTextField("omegat-comment");
        xliffNoteNoteField = new JTextField("omegat-note");
        xliffFilenameMarkerCheck = UiUtils.checkBox(Messages.get("xliff.opt.filenameMarker"));
        xliffRainbowCheck = UiUtils.checkBox(Messages.get("xliff.opt.rainbow"));
        xliffRainbowApprovedCheck = UiUtils.checkBox(Messages.get("xliff.opt.rainbowApproved"));

        JPanel topChecks = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        topChecks.add(xliffLowercaseCheck);
        topChecks.add(xliffPreserveSpaceCheck);
        topChecks.add(xliffFilenameMarkerCheck);
        topChecks.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
        p.add(topChecks);

        p.add(labeledRow("xliff.label.commentNoteFrom", xliffCommentNoteField, xliffCommentNoteField));
        p.add(labeledRow("xliff.label.noteNoteFrom", xliffNoteNoteField, xliffNoteNoteField));

        xliffStateCombo = buildXliffAttrCombo(XliffOptions.STANDARD_STATES);
        xliffStateCustomField = new JTextField();
        xliffStateCustomRow = labeledRow(null, null, withXPrefix(xliffStateCustomField));

        xliffStateQualCombo = buildXliffAttrCombo(XliffOptions.STANDARD_STATE_QUALIFIERS);
        xliffStateQualCustomField = new JTextField();
        xliffStateQualCustomRow = labeledRow(null, null, withXPrefix(xliffStateQualCustomField));

        p.add(labeledRow("xliff.label.translatedState", xliffStateCombo, xliffStateCombo));
        p.add(xliffStateCustomRow);
        p.add(labeledRow("xliff.label.translatedStateQualifier", xliffStateQualCombo, xliffStateQualCombo));
        p.add(xliffStateQualCustomRow);

        JPanel rnbChecks = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        rnbChecks.add(xliffRainbowCheck);
        rnbChecks.add(xliffRainbowApprovedCheck);
        rnbChecks.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
        p.add(rnbChecks);
        return p;
    }


    private static JComboBox<String> buildXliffAttrCombo(List<String> standardValues) {
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        model.addElement(Messages.plain("xliff.state.none"));
        for (String v : standardValues) {
            model.addElement(v);
        }
        model.addElement(Messages.plain("xliff.state.custom"));
        return new JComboBox<>(model);
    }

    private static JPanel withXPrefix(JTextField field) {
        JPanel p = new JPanel(new BorderLayout(4, 0));
        JLabel prefix = new JLabel("x-");
        prefix.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, ROW_HEIGHT));
        p.add(prefix, BorderLayout.WEST);
        p.add(field, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT));
        return p;
    }

    private static void applyXliffAttrToUi(String value, List<String> standardValues,
                                           JComboBox<String> combo, JTextField customField) {
        if (value == null || value.isEmpty()) {
            combo.setSelectedIndex(0);
            customField.setText("");
        } else if (standardValues.contains(value)) {
            combo.setSelectedItem(value);
            customField.setText("");
        } else {
            combo.setSelectedIndex(combo.getItemCount() - 1);
            customField.setText(value.startsWith("x-") ? value.substring(2) : value);
        }
    }

    private static String readXliffAttrFromUi(JComboBox<String> combo, JTextField customField) {
        int idx = combo.getSelectedIndex();
        if (idx <= 0) return "";
        if (idx == combo.getItemCount() - 1) return customField.getText().trim();
        return (String) combo.getSelectedItem();
    }

    private static void applyButtonText(AbstractButton btn, String raw) {
        Mnemonic m = Mnemonic.parse(raw);
        btn.setText(m.text);
        if (m.hasKey()) {
            btn.setMnemonic(Character.toUpperCase(m.key));
            btn.setDisplayedMnemonicIndex(m.index);
        }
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
        untranslatedSubField.getDocument().addDocumentListener(dl);
        emptySubField.getDocument().addDocumentListener(dl);
        outputDirField.getDocument().addDocumentListener(dl);
        filenameField.getDocument().addDocumentListener(dl);
        csvSepField.getDocument().addDocumentListener(dl);
        csvQuoteField.getDocument().addDocumentListener(dl);
        txtCustomSepField.getDocument().addDocumentListener(dl);
        xliffCommentNoteField.getDocument().addDocumentListener(dl);
        xliffNoteNoteField.getDocument().addDocumentListener(dl);
        xliffStateCustomField.getDocument().addDocumentListener(dl);
        xliffStateQualCustomField.getDocument().addDocumentListener(dl);

        onlyFilteredCheck.addActionListener(e -> markDirty());
        skipTagOnlyCheck.addActionListener(e -> markDirty());
        untranslatedSubCheck.addActionListener(e -> { updateDynamicControls(); markDirty(); });
        emptySubCheck.addActionListener(e -> { updateDynamicControls(); markDirty(); });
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
        xliffLowercaseCheck.addActionListener(e -> markDirty());
        xliffPreserveSpaceCheck.addActionListener(e -> markDirty());
        xliffFilenameMarkerCheck.addActionListener(e -> markDirty());
        xliffRainbowCheck.addActionListener(e -> { updateDynamicControls(); markDirty(); });
        xliffRainbowApprovedCheck.addActionListener(e -> markDirty());
        xliffStateCombo.addActionListener(e -> { updateDynamicControls(); markDirty(); });
        xliffStateQualCombo.addActionListener(e -> { updateDynamicControls(); markDirty(); });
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

        if (dirty && ExportConfig.loadMonitorProfileChanges()) {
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

    private void saveDefaults(Path target, String msgKey) {
        try {
            config.saveProfileTo(target);
            dirty = false;
            JOptionPane.showMessageDialog(this, Messages.format(msgKey, config.getProfileKey(), target),
                Messages.plain("dialog.title"), JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            showError(Messages.format("msg.configSaveError", ex.getMessage()));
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
            skipTagOnlyCheck.setSelected(config.isSkipTagOnly());
            tagModeCombo.setSelectedItem(config.getTagMode());
            placeholderField.setText(config.getTagPlaceholder());
            untranslatedSubCheck.setSelected(config.isUntranslatedSubEnabled());
            untranslatedSubField.setText(config.getUntranslatedSubText());
            emptySubCheck.setSelected(config.isEmptySubEnabled());
            emptySubField.setText(config.getEmptySubText());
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

            XliffOptions xlf = config.getXliffOptions();
            xliffLowercaseCheck.setSelected(xlf.isLowercaseLangs());
            xliffPreserveSpaceCheck.setSelected(xlf.isPreserveSpace());
            xliffCommentNoteField.setText(xlf.getCommentNoteFrom());
            xliffNoteNoteField.setText(xlf.getNoteNoteFrom());
            xliffFilenameMarkerCheck.setSelected(xlf.isFilenameMarkerUnit());
            xliffRainbowCheck.setSelected(xlf.isRainbowEnabled());
            xliffRainbowApprovedCheck.setSelected(xlf.isRainbowApprovedOnly());
            applyXliffAttrToUi(xlf.getTranslatedState(), XliffOptions.STANDARD_STATES, xliffStateCombo, xliffStateCustomField);
            applyXliffAttrToUi(xlf.getTranslatedStateQualifier(), XliffOptions.STANDARD_STATE_QUALIFIERS, xliffStateQualCombo, xliffStateQualCustomField);

            columnTableModel.setSpecs(config.getColumnSpecs());
            updateDynamicControls();
            dirty = false;
        } finally {
            updatingUi = false;
        }
    }

    private void syncNonProfileFieldsFromUi() {
        config.setRange(rangeField.getText().trim());
        config.setOnlyFiltered(onlyFilteredCheck.isSelected());
        config.setSkipTagOnly(skipTagOnlyCheck.isSelected());
        config.setTagMode((TagMode) tagModeCombo.getSelectedItem());
        config.setTagPlaceholder(placeholderField.getText());
        config.setUntranslatedSubEnabled(untranslatedSubCheck.isSelected());
        config.setUntranslatedSubText(untranslatedSubField.getText());
        config.setEmptySubEnabled(emptySubCheck.isSelected());
        config.setEmptySubText(emptySubField.getText());
        config.setOutputDir(outputDirField.getText().trim());
        config.setFilenameTemplate(filenameField.getText().trim());

        CsvOptions csv = config.getCsvOptions();
        String sep = csvSepField.getText();
        csv.setSeparator("\\t".equals(sep) ? "\t" : sep);
        if (!csvQuoteField.getText().isEmpty()) csv.setQuoteChar(csvQuoteField.getText().charAt(0));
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

        XliffOptions xlf = config.getXliffOptions();
        xlf.setLowercaseLangs(xliffLowercaseCheck.isSelected());
        xlf.setPreserveSpace(xliffPreserveSpaceCheck.isSelected());
        xlf.setCommentNoteFrom(xliffCommentNoteField.getText().trim());
        xlf.setNoteNoteFrom(xliffNoteNoteField.getText().trim());
        xlf.setFilenameMarkerUnit(xliffFilenameMarkerCheck.isSelected());
        xlf.setRainbowEnabled(xliffRainbowCheck.isSelected());
        xlf.setRainbowApprovedOnly(xliffRainbowApprovedCheck.isSelected());
        xlf.setTranslatedState(readXliffAttrFromUi(xliffStateCombo, xliffStateCustomField));
        xlf.setTranslatedStateQualifier(readXliffAttrFromUi(xliffStateQualCombo, xliffStateQualCustomField));

        config.setColumnSpecs(columnTableModel.getSpecs());
    }

    private void syncAllFromUi() {
        config.setFormat((String) formatCombo.getSelectedItem());
        config.setLayout((ExportLayout) layoutCombo.getSelectedItem());
        config.setScope((ExportScope) scopeCombo.getSelectedItem());
        syncNonProfileFieldsFromUi();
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
        boolean isXliff = "xliff".equalsIgnoreCase(fmt);
        boolean showAdv = advancedToggleBtn.isSelected();

        UiUtils.apply(advancedToggleBtn,
            Messages.get(showAdv ? "dialog.button.hideAdvanced" : "dialog.button.showAdvanced"));

        rangeRowPanel.setVisible(scopeCombo.getSelectedItem() == ExportScope.RANGE);
        advancedPanel.setVisible(showAdv);
        colPanel.setVisible(showAdv && !isXliff);
        TabularExporter activeExporter = fmt != null ? exporters.get(fmt.toLowerCase()) : null;
        boolean showHeaders = activeExporter == null || activeExporter.supportsColumnHeaders();
        javax.swing.table.TableColumn headerCol = columnTable.getColumnModel().getColumn(1);
        if (showHeaders) {
            headerCol.setMinWidth(15);
            headerCol.setMaxWidth(Integer.MAX_VALUE);
            headerCol.setPreferredWidth(180);
        } else {
            headerCol.setMinWidth(0);
            headerCol.setMaxWidth(0);
            headerCol.setPreferredWidth(0);
        }

        csvOptionsPanel.setVisible(isCsv);
        txtOptionsPanel.setVisible(isTxt);
        sheetOptionsPanel.setVisible(isSheet);
        xliffOptionsPanel.setVisible(isXliff);

        TabularExporter activeExp = fmt != null ? exporters.get(fmt.toLowerCase()) : null;
        columnTableModel.setSupportedFields(activeExp != null ? activeExp.getSupportedFields() : null);
        rebuildCustomOptionsPanel(activeExp);

        tagModeRowPanel.setVisible(!isXliff);
        placeholderRowPanel.setVisible(!isXliff && tagModeCombo.getSelectedItem() == TagMode.PLACEHOLDER);

        boolean showSubs = activeExp == null || activeExp.supportsTargetSubstitutions();
        boolean uSub = untranslatedSubCheck.isSelected();
        UiUtils.apply(untranslatedSubCheck,
            Messages.get(uSub ? "dialog.label.untranslatedSub.active" : "dialog.label.untranslatedSub"));
        untranslatedSubCheck.setVisible(showSubs);
        untranslatedSubField.setVisible(showSubs && uSub);
        insertSourceBtn.setVisible(showSubs && uSub);

        boolean eSub = emptySubCheck.isSelected();
        UiUtils.apply(emptySubCheck,
            Messages.get(eSub ? "dialog.label.emptySub.active" : "dialog.label.emptySub"));
        emptySubCheck.setVisible(showSubs);
        emptySubField.setVisible(showSubs && eSub);

        txtCustomSepRow.setVisible(txtSepModeCombo.getSelectedItem() == TextOptions.SeparatorMode.CUSTOM);

        var filter = Core.getEditor() != null ? Core.getEditor().getFilter() : null;
        boolean hasFilter = filter != null
            && !filter.getClass().getName().startsWith("org.omegat.gui.editor.EditorSettings")
            && (activeExp == null || activeExp.supportsEditorFilter());
        onlyFilteredRowPanel.setVisible(hasFilter);
        if (!hasFilter) onlyFilteredCheck.setSelected(false);

        boolean hasFields = activeExp == null
            || activeExp.getSupportedFields() == null
            || !activeExp.getSupportedFields().isEmpty();
        colPanel.setVisible(showAdv && !isXliff && hasFields);

        sheetMasterCheck.setVisible(layoutCombo.getSelectedItem() == ExportLayout.MULTI_SHEET);
        xliffFilenameMarkerCheck.setVisible(layoutCombo.getSelectedItem() == ExportLayout.FLAT);
        xliffRainbowApprovedCheck.setVisible(xliffRainbowCheck.isSelected());
        xliffStateCustomRow.setVisible(xliffStateCombo.getSelectedIndex() == xliffStateCombo.getItemCount() - 1);
        xliffStateQualCustomRow.setVisible(xliffStateQualCombo.getSelectedIndex() == xliffStateQualCombo.getItemCount() - 1);

        topContainer.revalidate();
        topContainer.repaint();
        pack();
        setMinimumSize(getPreferredSize());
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
            varsDialog.setVisible(true);
        } else {
            varsDialog.refresh(curScope, rangeField.getText());
            varsDialog.toFront();
        }
    }

    private void moveSelected(int delta) {
        int row = columnTable.getSelectedRow();
        if (row < 0) return;
        int next = row + delta;
        if (next < 0 || next >= columnTableModel.getRowCount()) return;
        columnTableModel.swap(row, next);
        columnTable.setRowSelectionInterval(next, next);
        markDirty();
    }

    private void runExport() {
        syncAllFromUi();
        try {
            String curFile = Core.getEditor() != null ? Core.getEditor().getCurrentFile() : null;
            var filter = Core.getEditor() != null ? Core.getEditor().getFilter() : null;
            ExportService.ExportResult result = service.runExport(Core.getProject(), config, curFile, filter, false);

            StringBuilder msg = new StringBuilder("<html><body style='margin:0;'>");
            msg.append(Messages.format("msg.exportSuccessHtml",
                result.exportedSegments, escapeHtml(result.outputPath.toString())));
            msg.append("<br><br>");
            msg.append(Messages.format("msg.exportStatsHtml",
                result.translatedCount, result.untranslatedCount,
                result.emptyCount, result.skippedTagOnlyCount));
            if (result.extraInfoHtml != null && !result.extraInfoHtml.isEmpty()) {
                msg.append(result.extraInfoHtml);
            }
            if (!result.fallbacks.isEmpty()) {
                msg.append("<br><br><b>").append(escapeHtml(Messages.plain("msg.fallbackHeader"))).append("</b>");
                for (FallbackNotice n : result.fallbacks) {
                    msg.append("<br>• ").append(escapeHtml(n.getMessage()));
                }
            }
            msg.append("</body></html>");

            boolean canOpenFile = Files.isRegularFile(result.outputPath);
            String[] buttons = canOpenFile
                ? new String[]{Messages.get("exportDone.openFile"), Messages.get("exportDone.openFolder"), Messages.get("exportDone.close")}
                : new String[]{Messages.get("exportDone.openFolder"), Messages.get("exportDone.close")};
            int defIdx = buttons.length - 1;
            int choice = ChoiceDialog.show(
                this,
                result.fallbacks.isEmpty() ? Messages.plain("dialog.title") : Messages.plain("msg.fallbackTitle"),
                msg.toString(),
                JOptionPane.INFORMATION_MESSAGE,
                buttons,
                defIdx
            );
            if (canOpenFile && choice == 0) {
                openDesktop(result.outputPath.toFile());
            } else if ((canOpenFile && choice == 1) || (!canOpenFile && choice == 0)) {
                File folder = Files.isDirectory(result.outputPath) ? result.outputPath.toFile() : result.outputPath.getParent().toFile();
                openDesktop(folder);
            }
            if (!ExportConfig.loadKeepWindowOpen()) dispose();
        } catch (ExportValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), Messages.plain("msg.invalidInputTitle"), JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            showError(Messages.format("msg.exportError", ex.getMessage()));
        }
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void openDesktop(File target) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(target);
        } catch (Exception ex) {
            showError(Messages.format("exportDone.openError", target.getAbsolutePath(), ex.getMessage()));
        }
    }

    private void rebuildCustomOptionsPanel(TabularExporter exporter) {
        customOptionsPanel.removeAll();
        customOptionControls.clear();
        List<ExporterOption> opts = exporter != null ? exporter.getCustomOptions() : Collections.emptyList();
        if (opts == null || opts.isEmpty()) {
            customOptionsPanel.setVisible(false);
            customOptionsPanel.revalidate();
            return;
        }
        customOptionsPanel.setBorder(BorderFactory.createTitledBorder(exporter.getLabel()));
        Map<String, JComponent> rowPanels = new LinkedHashMap<>();
        for (ExporterOption opt : opts) {
            String val = config.getCustomOption(opt.getKey(), opt.getDefaultValue());
            config.setCustomOption(opt.getKey(), val);
            JPanel row;
            if (opt.getType() == ExporterOption.Type.BOOLEAN) {
                JCheckBox cb = new JCheckBox(opt.getLabel(), Boolean.parseBoolean(val));
                cb.addActionListener(e -> {
                    config.setCustomOption(opt.getKey(), Boolean.toString(cb.isSelected()));
                    markDirty();
                    updateCustomOptionsVisibility(opts, rowPanels);
                });
                row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
                row.add(cb);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
                customOptionControls.put(opt.getKey(), cb);
            } else if (opt.getType() == ExporterOption.Type.CHOICE) {
                JComboBox<String> combo = new JComboBox<>(opt.getChoices().toArray(new String[0]));
                combo.setSelectedItem(val);
                combo.addActionListener(e -> {
                    Object sel = combo.getSelectedItem();
                    config.setCustomOption(opt.getKey(), sel != null ? sel.toString() : "");
                    markDirty();
                    updateCustomOptionsVisibility(opts, rowPanels);
                });
                row = labeledSimpleRow(opt.getLabel(), combo);
                customOptionControls.put(opt.getKey(), combo);
            } else {
                JTextField tf = new JTextField(val);
                tf.getDocument().addDocumentListener(new DocumentListener() {
                    private void ch() {
                        config.setCustomOption(opt.getKey(), tf.getText());
                        markDirty();
                        updateCustomOptionsVisibility(opts, rowPanels);
                    }
                    @Override public void insertUpdate(DocumentEvent e) { ch(); }
                    @Override public void removeUpdate(DocumentEvent e) { ch(); }
                    @Override public void changedUpdate(DocumentEvent e) { ch(); }
                });
                row = labeledSimpleRow(opt.getLabel(), tf);
                customOptionControls.put(opt.getKey(), tf);
            }
            customOptionsPanel.add(row);
            rowPanels.put(opt.getKey(), row);
        }
        customOptionsPanel.setVisible(true);
        updateCustomOptionsVisibility(opts, rowPanels);
    }

    private void updateCustomOptionsVisibility(List<ExporterOption> opts, Map<String, JComponent> rowPanels) {
        for (ExporterOption opt : opts) {
            JComponent row = rowPanels.get(opt.getKey());
            if (row == null) continue;
            String depKey = opt.getVisibleWhenKey();
            if (depKey == null || opt.getVisibleWhenValues().isEmpty()) {
                row.setVisible(true);
                continue;
            }
            String depDefault = "";
            for (ExporterOption o : opts) {
                if (depKey.equals(o.getKey())) { depDefault = o.getDefaultValue(); break; }
            }
            row.setVisible(opt.getVisibleWhenValues().contains(config.getCustomOption(depKey, depDefault)));
        }
        customOptionsPanel.revalidate();
        customOptionsPanel.repaint();
        Window w = SwingUtilities.getWindowAncestor(customOptionsPanel);
        if (w != null) w.pack();
    }

    private JPanel labeledSimpleRow(String labelText, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        JLabel lbl = new JLabel(labelText);
        lbl.setLabelFor(field);
        lbl.setPreferredSize(new Dimension(labelColWidth, ROW_HEIGHT));
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, ROW_HEIGHT));
        row.add(lbl, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT + 4));
        return row;
    }

    private static final class ColumnTableModel extends AbstractTableModel {
        private final String[] cols = {
            Messages.plain("dialog.table.col.field"),
            Messages.plain("dialog.table.col.header"),
            Messages.plain("dialog.table.col.enabled")
        };
        private List<ColumnSpec> specs;
        private List<ColumnSpec> visibleSpecs;
        private Set<ExportField> supportedFields;
        private final Runnable onChange;

        ColumnTableModel(List<ColumnSpec> specs, Runnable onChange) {
            this.specs = new ArrayList<>(specs);
            this.onChange = onChange;
            rebuildVisible();
        }

        void setSpecs(List<ColumnSpec> specs) {
            this.specs = new ArrayList<>(specs);
            rebuildVisible();
            fireTableDataChanged();
        }

        void setSupportedFields(Set<ExportField> supportedFields) {
            if (Objects.equals(this.supportedFields, supportedFields)) return;
            this.supportedFields = supportedFields;
            rebuildVisible();
            fireTableDataChanged();
        }

        private void rebuildVisible() {
            if (supportedFields == null) {
                visibleSpecs = specs;
            } else {
                visibleSpecs = new ArrayList<>();
                for (ColumnSpec s : specs) {
                    if (supportedFields.contains(s.getField())) {
                        visibleSpecs.add(s);
                    }
                }
            }
        }

        List<ColumnSpec> getSpecs() { return specs; }

        void setAllEnabled(boolean enabled) {
            for (ColumnSpec s : visibleSpecs) s.setEnabled(enabled);
            fireTableDataChanged();
        }

        void swap(int row, int target) {
            if (row < 0 || row >= visibleSpecs.size() || target < 0 || target >= visibleSpecs.size()) return;
            ColumnSpec a = visibleSpecs.get(row);
            ColumnSpec b = visibleSpecs.get(target);
            int ia = specs.indexOf(a);
            int ib = specs.indexOf(b);
            if (ia >= 0 && ib >= 0) {
                Collections.swap(specs, ia, ib);
            }
            rebuildVisible();
            fireTableDataChanged();
        }

        void move(int row, int delta) {
            int target = row + delta;
            if (target < 0 || target >= visibleSpecs.size()) return;
            ColumnSpec a = visibleSpecs.get(row);
            ColumnSpec b = visibleSpecs.get(target);
            int ia = specs.indexOf(a);
            int ib = specs.indexOf(b);
            if (ia >= 0 && ib >= 0) {
                Collections.swap(specs, ia, ib);
            }
            rebuildVisible();
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return visibleSpecs.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int col) { return cols[col]; }
        @Override public Class<?> getColumnClass(int col) { return col == 2 ? Boolean.class : String.class; }
        @Override public boolean isCellEditable(int row, int col) { return col == 1 || col == 2; }

        @Override
        public Object getValueAt(int row, int col) {
            ColumnSpec s = visibleSpecs.get(row);
            if (col == 0) return s.getField().getDisplayName();
            if (col == 1) return s.getHeaderTemplate();
            return s.isEnabled();
        }

        @Override
        public void setValueAt(Object aValue, int row, int col) {
            ColumnSpec s = visibleSpecs.get(row);
            if (col == 1) s.setHeaderTemplate(Objects.toString(aValue, ""));
            else if (col == 2) s.setEnabled(Boolean.TRUE.equals(aValue));
            fireTableCellUpdated(row, col);
            onChange.run();
        }
    }
}
