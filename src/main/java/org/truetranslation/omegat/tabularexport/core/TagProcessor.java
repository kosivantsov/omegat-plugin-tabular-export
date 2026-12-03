package org.truetranslation.omegat.tabularexport.core;

import org.truetranslation.omegat.tabularexport.model.TagMode;
import org.omegat.util.PatternConsts;

import java.util.regex.Matcher;

public final class TagProcessor {
    private TagProcessor() {
    }

    public static String process(String text, TagMode mode, String placeholder) {
        if (text == null || text.isEmpty() || mode == TagMode.VERBATIM) {
            return text == null ? "" : text;
        }
        Matcher matcher = PatternConsts.OMEGAT_TAG.matcher(text);
        if (mode == TagMode.STRIPPED) {
            return matcher.replaceAll("");
        }
        String replacement = placeholder == null ? "[tag]" : Matcher.quoteReplacement(placeholder);
        return matcher.replaceAll(replacement);
    }
}
