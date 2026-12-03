package org.truetranslation.omegat.tabularexport;

public final class Mnemonic {
    public final String text;
    public final int index;
    public final char key;

    private Mnemonic(String text, int index, char key) {
        this.text = text;
        this.index = index;
        this.key = key;
    }

    public boolean hasKey() {
        return index >= 0;
    }

    /** Parses "Save &Profile" into text "Save Profile", index 5, key 'P'. "&&" is a literal ampersand. */
    public static Mnemonic parse(String raw) {
        if (raw == null) {
            return new Mnemonic("", -1, '\0');
        }
        StringBuilder sb = new StringBuilder();
        int idx = -1;
        char key = '\0';
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '&' && i + 1 < raw.length()) {
                char n = raw.charAt(i + 1);
                if (n == '&') {
                    sb.append('&');
                    i++;
                    continue;
                }
                if (idx < 0 && !Character.isWhitespace(n)) {
                    idx = sb.length();
                    key = n;
                    continue;
                }
            }
            sb.append(c);
        }
        return new Mnemonic(sb.toString(), idx, key);
    }
}
