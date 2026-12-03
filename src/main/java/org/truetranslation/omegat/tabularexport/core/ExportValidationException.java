package org.truetranslation.omegat.tabularexport.core;

import java.io.IOException;

/** Thrown for user-correctable input problems; the GUI shows it as a warning and nothing is written. */
public class ExportValidationException extends IOException {
    private static final long serialVersionUID = 1L;

    public ExportValidationException(String message) {
        super(message);
    }
}
