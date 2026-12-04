package org.truetranslation.omegat.tabularexport.gui;

import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.config.ExportConfig;

import javax.swing.*;
import java.awt.*;

public class PreferencesDialog extends JDialog {
    private final JCheckBox keepOpenCheck;
    private final JCheckBox monitorProfileCheck;
    private final JComboBox<AdvancedModeItem> advancedModeCombo;

    public PreferencesDialog(Dialog owner) {
        super(owner, Messages.plain("prefs.title"), true);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        keepOpenCheck = UiUtils.checkBox(Messages.get("dialog.opt.keepOpen"));
        keepOpenCheck.setSelected(ExportConfig.loadKeepWindowOpen());
        keepOpenCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        monitorProfileCheck = UiUtils.checkBox(Messages.get("dialog.opt.monitorProfile"));
        monitorProfileCheck.setSelected(ExportConfig.loadMonitorProfileChanges());
        monitorProfileCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        advancedModeCombo = new JComboBox<>(new AdvancedModeItem[]{
            new AdvancedModeItem(ExportConfig.AdvancedOptionsMode.REMEMBER, Messages.plain("prefs.advMode.REMEMBER")),
            new AdvancedModeItem(ExportConfig.AdvancedOptionsMode.ALWAYS_SHOW, Messages.plain("prefs.advMode.ALWAYS_SHOW")),
            new AdvancedModeItem(ExportConfig.AdvancedOptionsMode.ALWAYS_HIDE, Messages.plain("prefs.advMode.ALWAYS_HIDE"))
        });
        ExportConfig.AdvancedOptionsMode currentMode = ExportConfig.loadAdvancedOptionsMode();
        for (int i = 0; i < advancedModeCombo.getItemCount(); i++) {
            if (advancedModeCombo.getItemAt(i).mode == currentMode) {
                advancedModeCombo.setSelectedIndex(i);
                break;
            }
        }

        JPanel advRow = new JPanel(new BorderLayout(8, 0));
        advRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel advLabel = new JLabel();
        UiUtils.apply(advLabel, Messages.get("prefs.label.advancedMode"), advancedModeCombo);
        advRow.add(advLabel, BorderLayout.WEST);
        advRow.add(advancedModeCombo, BorderLayout.CENTER);

        form.add(keepOpenCheck);
        form.add(Box.createVerticalStrut(6));
        form.add(monitorProfileCheck);
        form.add(Box.createVerticalStrut(10));
        form.add(advRow);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton okBtn = UiUtils.button(Messages.get("prefs.button.ok"));
        JButton cancelBtn = UiUtils.button(Messages.get("dialog.button.cancel"));
        okBtn.addActionListener(e -> saveAndClose());
        cancelBtn.addActionListener(e -> dispose());
        buttons.add(okBtn);
        buttons.add(cancelBtn);

        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        UiUtils.installEscapeClose(this);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void saveAndClose() {
        try {
            ExportConfig.saveKeepWindowOpen(keepOpenCheck.isSelected());
            ExportConfig.saveMonitorProfileChanges(monitorProfileCheck.isSelected());
            AdvancedModeItem item = (AdvancedModeItem) advancedModeCombo.getSelectedItem();
            if (item != null) {
                ExportConfig.saveAdvancedOptionsMode(item.mode);
            }
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, Messages.format("msg.configSaveError", ex.getMessage()),
                Messages.plain("dialog.title"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private static final class AdvancedModeItem {
        final ExportConfig.AdvancedOptionsMode mode;
        final String label;

        AdvancedModeItem(ExportConfig.AdvancedOptionsMode mode, String label) {
            this.mode = mode;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
