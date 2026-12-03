package org.truetranslation.omegat.tabularexport.export;

import org.truetranslation.omegat.tabularexport.config.ExportConfig;
import org.truetranslation.omegat.tabularexport.model.ExportRow;

public final class SpreadsheetStyleHelper {
    public static final class RowStyleFlags {
        public final boolean paragraphStart;
        public final boolean nonUnique;
        public final boolean alternative;
        public final boolean notesComments;

        public RowStyleFlags(boolean paragraphStart, boolean nonUnique, boolean alternative, boolean notesComments) {
            this.paragraphStart = paragraphStart;
            this.nonUnique = nonUnique;
            this.alternative = alternative;
            this.notesComments = notesComments;
        }

        public String styleKey() {
            return (paragraphStart ? "P" : "")
                + (nonUnique ? "D" : "")
                + (alternative ? "A" : "")
                + (notesComments ? "N" : "");
        }
    }

    private SpreadsheetStyleHelper() {}

    public static RowStyleFlags decide(ExportConfig cfg, ExportRow row) {
        return new RowStyleFlags(
            cfg.isMarkParagraphStart() && row.isParagraphStart(),
            cfg.isMarkNonUnique() && row.isDuplicate(),
            cfg.isMarkAlternative() && row.isAlternative(),
            cfg.isMarkNotesComments() && (row.hasNote() || row.hasComment())
        );
    }
}
