package org.truetranslation.omegat.tabularexport.gui;

import org.truetranslation.omegat.tabularexport.Messages;

import javax.swing.*;
import java.awt.*;

public class RemoveDefaultsDialog extends JDialog {
    public enum Action {
        NONE,
        GLOBAL_PROFILE,
        GLOBAL_ALL,
        PROJECT_PROFILE,
        PROJECT_ALL,
        BOTH_PROFILE,
        BOTH_ALL
    }

    private Action selected = Action.NONE;

    public RemoveDefaultsDialog(Window owner, String profileKey) {
        super(owner, Messages.plain("remove.title"), ModalityType.APPLICATION_MODAL);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        root.add(new JLabel(Messages.format("remove.message", profileKey)), BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(3, 2, 8, 8));
        grid.add(makeBtn("remove.globalProfile", Action.GLOBAL_PROFILE));
        grid.add(makeBtn("remove.globalAll", Action.GLOBAL_ALL));
        grid.add(makeBtn("remove.projectProfile", Action.PROJECT_PROFILE));
        grid.add(makeBtn("remove.projectAll", Action.PROJECT_ALL));
        grid.add(makeBtn("remove.bothProfile", Action.BOTH_PROFILE));
        grid.add(makeBtn("remove.bothAll", Action.BOTH_ALL));
        root.add(grid, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton cancelBtn = UiUtils.button(Messages.get("remove.cancel"));
        cancelBtn.addActionListener(e -> dispose());
        bottom.add(cancelBtn);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        UiUtils.installEscapeClose(this);
        pack();
        setLocationRelativeTo(owner);
    }

    private JButton makeBtn(String key, Action action) {
        JButton b = UiUtils.button(Messages.get(key));
        b.addActionListener(e -> {
            selected = action;
            dispose();
        });
        return b;
    }

    public Action getSelectedAction() {
        return selected;
    }
}
