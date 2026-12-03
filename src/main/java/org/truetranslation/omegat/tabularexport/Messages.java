package org.truetranslation.omegat.tabularexport;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

public final class Messages {
    private static final String BUNDLE_NAME = "org.truetranslation.omegat.tabularexport.Bundle";
    private static final ResourceBundle BUNDLE = ResourceBundle.getBundle(BUNDLE_NAME, Locale.getDefault());

    private Messages() {
    }

    /** Raw value, including any mnemonic marker. */
    public static String get(String key) {
        try {
            return BUNDLE.getString(key);
        } catch (MissingResourceException e) {
            return "!" + key + "!";
        }
    }

    /** Value with the mnemonic marker removed (for use inside messages). */
    public static String plain(String key) {
        return Mnemonic.parse(get(key)).text;
    }

    public static String format(String key, Object... args) {
        return MessageFormat.format(plain(key), args);
    }
}
