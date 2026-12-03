package org.truetranslation.omegat.tabularexport.gui;

import org.truetranslation.omegat.tabularexport.Mnemonic;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;

public final class UiUtils {
    private UiUtils() {
    }

    /** Closes and disposes the dialog on Esc. */
    public static void installEscapeClose(JDialog dialog) {
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JRootPane root = dialog.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "escapeClose");
        root.getActionMap().put("escapeClose", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
    }

    private static int keyCode(char c) {
        return KeyEvent.getExtendedKeyCodeForChar(Character.toUpperCase(c));
    }

    /** Sets text and mnemonic from a bundle value such as "Save &Profile...". */
    public static void apply(AbstractButton button, String raw) {
        Mnemonic m = Mnemonic.parse(raw);
        button.setText(m.text);
        if (m.hasKey()) {
            button.setMnemonic(keyCode(m.key));
            button.setDisplayedMnemonicIndex(m.index);
        }
    }

    public static void apply(JLabel label, String raw, Component labelFor) {
        Mnemonic m = Mnemonic.parse(raw);
        label.setText(m.text);
        if (m.hasKey()) {
            label.setDisplayedMnemonic(keyCode(m.key));
            label.setDisplayedMnemonicIndex(m.index);
            if (labelFor != null) label.setLabelFor(labelFor);
        }
    }

    public static JButton button(String raw) {
        JButton b = new JButton();
        apply(b, raw);
        return b;
    }

    public static JCheckBox checkBox(String raw) {
        JCheckBox c = new JCheckBox();
        apply(c, raw);
        return c;
    }

    public static void openInDesktop(File target) throws IOException {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(target);
            return;
        }
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("linux")) {
            new ProcessBuilder("xdg-open", target.getAbsolutePath()).start();
        } else if (os.contains("mac")) {
            new ProcessBuilder("open", target.getAbsolutePath()).start();
        } else if (os.contains("win")) {
            new ProcessBuilder("explorer", target.getAbsolutePath()).start();
        } else {
            throw new IOException("Desktop open is not supported on this platform.");
        }
    }
}
