package org.truetranslation.omegat.tabularexport.gui;

import org.omegat.core.Core;
import org.omegat.core.data.ProjectProperties;
import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.core.RangeParser;
import org.truetranslation.omegat.tabularexport.core.TemplateVariables;
import org.truetranslation.omegat.tabularexport.model.ExportScope;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;

public class VariablesReferenceDialog extends JDialog {
    private final ProjectProperties props;
    private final DefaultTableModel model;
    private final JTable table;

    public VariablesReferenceDialog(Window owner, ProjectProperties props, ExportScope scope, String range) {
        super(owner, Messages.plain("vars.title"), ModalityType.MODELESS);
        this.props = props;

        model = new DefaultTableModel(
            new Object[]{ Messages.plain("vars.col.name"), Messages.plain("vars.col.desc"), Messages.plain("vars.col.preview") }, 0
        ) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) copySelectedVariable();
            }
        });

        refresh(scope, range);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton copyBtn = UiUtils.button(Messages.get("vars.button.copy"));
        copyBtn.addActionListener(e -> copySelectedVariable());
        JButton closeBtn = UiUtils.button(Messages.get("vars.button.close"));
        closeBtn.addActionListener(e -> dispose());
        buttons.add(copyBtn);
        buttons.add(closeBtn);

        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);

        UiUtils.installEscapeClose(this);
        setSize(660, 360);
        setLocationRelativeTo(owner);
    }

    public void refresh(ExportScope scope, String rangeText) {
        model.setRowCount(0);
        int total = Core.getProject() != null ? Core.getProject().getAllEntries().size() : 0;
        String[] preview = RangeParser.preview(rangeText, total);
        Map<String, TemplateVariables.VariableInfo> vars =
            TemplateVariables.build(props, scope == ExportScope.RANGE, preview[0], preview[1]);
        for (TemplateVariables.VariableInfo info : vars.values()) {
            model.addRow(new Object[]{ info.token, info.description, info.value });
        }
    }

    private void copySelectedVariable() {
        int row = table.getSelectedRow();
        if (row >= 0) {
            String token = table.getValueAt(row, 0).toString();
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(token), null);
        }
    }
}
