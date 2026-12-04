package org.truetranslation.omegat.tabularexport.gui;

import javax.swing.*;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.*;

/** A modal message dialog with mnemonic-enabled buttons. Esc closes it and returns -1. */
public final class ChoiceDialog extends JDialog {
    private int choice = -1;

    private ChoiceDialog(Window owner, String title, String message, int messageType, String[] rawLabels, int defaultIndex) {
        super(owner, title, ModalityType.APPLICATION_MODAL);

        Color bg = UIManager.getColor("Panel.background");
        String hex = bg != null
            ? String.format("#%02x%02x%02x", bg.getRed(), bg.getGreen(), bg.getBlue())
            : "transparent";

        String html = message.startsWith("<html>") ? message : toHtml(message);
        JEditorPane area = new JEditorPane();
        area.setContentType("text/html");
        if (bg != null && area.getEditorKit() instanceof HTMLEditorKit) {
            ((HTMLEditorKit) area.getEditorKit()).getStyleSheet()
                .addRule("body { background-color: " + hex + "; }");
        }
        area.setText(html);
        area.setEditable(false);
        area.setOpaque(false);
        if (bg != null) area.setBackground(bg);
        area.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        Font labelFont = UIManager.getFont("Label.font");
        if (labelFont != null) area.setFont(labelFont);
        area.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

        int minWidth = 540;
        int maxWidth = 900;
        area.setSize(new Dimension(Integer.MAX_VALUE, Short.MAX_VALUE));
        int contentWidth = Math.max(minWidth, Math.min(area.getPreferredSize().width, maxWidth));
        area.setSize(new Dimension(contentWidth, Short.MAX_VALUE));
        Dimension pref = area.getPreferredSize();

        JScrollPane scroll = new JScrollPane(area);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setOpaque(false);
        if (bg != null) scroll.getViewport().setBackground(bg);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        if (bg != null) scroll.setBackground(bg);
        scroll.setPreferredSize(new Dimension(contentWidth + 24, Math.min(pref.height + 16, 420)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton defaultButton = null;
        for (int i = 0; i < rawLabels.length; i++) {
            final int idx = i;
            JButton b = UiUtils.button(rawLabels[i]);
            b.addActionListener(e -> {
                choice = idx;
                dispose();
            });
            buttons.add(b);
            if (i == defaultIndex) defaultButton = b;
        }

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        Icon icon = UIManager.getIcon(iconKey(messageType));
        if (icon != null) root.add(new JLabel(icon), BorderLayout.WEST);
        root.add(scroll, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        if (defaultButton != null) getRootPane().setDefaultButton(defaultButton);
        UiUtils.installEscapeClose(this);
        pack();
        setLocationRelativeTo(owner);
    }

    private static String toHtml(String text) {
        String escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\n", "<br>");
        return "<html><body style='margin:0;'>" + escaped + "</body></html>";
    }

    private static String iconKey(int type) {
        switch (type) {
            case JOptionPane.ERROR_MESSAGE: return "OptionPane.errorIcon";
            case JOptionPane.WARNING_MESSAGE: return "OptionPane.warningIcon";
            case JOptionPane.QUESTION_MESSAGE: return "OptionPane.questionIcon";
            default: return "OptionPane.informationIcon";
        }
    }

    /** Returns the index of the clicked button, or -1 if the dialog was dismissed. */
    public static int show(Component parent, String title, String message, int messageType, String[] rawLabels, int defaultIndex) {
        Window owner = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
        ChoiceDialog d = new ChoiceDialog(owner, title, message, messageType, rawLabels, defaultIndex);
        d.setVisible(true);
        return d.choice;
    }
}
