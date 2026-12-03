package org.truetranslation.omegat.tabularexport.core;

import org.truetranslation.omegat.tabularexport.Messages;
import org.truetranslation.omegat.tabularexport.model.FallbackNotice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses segment range lists such as "2-15, 17, 23, 75-110". */
public final class RangeParser {
    private static final Pattern ALLOWED = Pattern.compile("[0-9,\\-]*");
    private static final Pattern ITEM = Pattern.compile("(\\d+)(?:-(\\d+))?");

    private RangeParser() {
    }

    public static boolean isBlank(String raw) {
        return raw == null || raw.trim().isEmpty();
    }

    /** Returns items in typed order as {low, high} pairs. */
    public static List<int[]> parse(String raw) throws ExportValidationException {
        String shown = raw == null ? "" : raw.trim();
        String compact = shown.replaceAll("\\p{javaWhitespace}+", "");
        if (!ALLOWED.matcher(compact).matches()) {
            throw new ExportValidationException(Messages.format("range.error.invalidChars", shown));
        }
        if (compact.endsWith(",")) {
            compact = compact.substring(0, compact.length() - 1);
        }
        if (compact.isEmpty()) {
            throw new ExportValidationException(Messages.format("range.error.emptyItem", shown));
        }
        List<int[]> items = new ArrayList<>();
        for (String token : compact.split(",", -1)) {
            if (token.isEmpty()) {
                throw new ExportValidationException(Messages.format("range.error.emptyItem", shown));
            }
            Matcher m = ITEM.matcher(token);
            if (!m.matches()) {
                throw new ExportValidationException(Messages.format("range.error.malformedItem", shown, token));
            }
            int lo;
            int hi;
            try {
                lo = Integer.parseInt(m.group(1));
                hi = m.group(2) == null ? lo : Integer.parseInt(m.group(2));
            } catch (NumberFormatException e) {
                throw new ExportValidationException(Messages.format("range.error.tooLarge", shown, token));
            }
            if (lo == 0 || hi == 0) {
                throw new ExportValidationException(Messages.format("range.error.zero", shown, token));
            }
            if (lo > hi) {
                throw new ExportValidationException(Messages.format("range.error.reversed", shown, token));
            }
            items.add(new int[] {lo, hi});
        }
        return items;
    }

    /** Clamps items to the project and returns the segment numbers in typed order (first occurrence wins). */
    public static LinkedHashSet<Integer> resolve(List<int[]> items, int total, String shown, List<FallbackNotice> notices)
        throws ExportValidationException {
        LinkedHashSet<Integer> seq = new LinkedHashSet<>();
        long sumLen = 0;
        for (int[] it : items) {
            int lo = it[0];
            int hi = it[1];
            if (lo > total) {
                notices.add(new FallbackNotice("RANGE_ITEM_DROPPED",
                    Messages.format("fallback.rangeItemDropped", label(lo, hi), total)));
                continue;
            }
            int clampedHi = Math.min(hi, total);
            if (clampedHi != hi) {
                notices.add(new FallbackNotice("RANGE_ITEM_ADJUSTED",
                    Messages.format("fallback.rangeItemAdjusted", label(lo, hi), label(lo, clampedHi), total)));
            }
            sumLen += (long) clampedHi - lo + 1;
            for (int n = lo; n <= clampedHi; n++) {
                seq.add(n);
            }
        }
        if (seq.isEmpty()) {
            throw new ExportValidationException(Messages.format("range.error.noneInProject", shown, total));
        }
        if (seq.size() < sumLen) {
            List<Integer> sorted = new ArrayList<>(seq);
            java.util.Collections.sort(sorted);
            notices.add(new FallbackNotice("RANGE_MERGED", Messages.format("fallback.rangeMerged", format(sorted, 0))));
        }
        return seq;
    }

    private static String label(int lo, int hi) {
        return lo == hi ? Integer.toString(lo) : lo + "-" + hi;
    }

    public static String pad(int n, int width) {
        String s = Integer.toString(n);
        StringBuilder sb = new StringBuilder();
        for (int i = s.length(); i < width; i++) sb.append('0');
        return sb.append(s).toString();
    }

    /** Compresses an ascending list into runs, e.g. [3,4,7] becomes "3-4,7". Width above 0 adds leading zeros. */
    public static String format(List<Integer> sortedAsc, int width) {
        StringBuilder sb = new StringBuilder();
        int n = sortedAsc.size();
        int i = 0;
        while (i < n) {
            int start = sortedAsc.get(i);
            int end = start;
            while (i + 1 < n && sortedAsc.get(i + 1) == end + 1) {
                end = sortedAsc.get(i + 1);
                i++;
            }
            if (sb.length() > 0) sb.append(',');
            sb.append(pad(start, width));
            if (end > start) sb.append('-').append(pad(end, width));
            i++;
        }
        return sb.toString();
    }

    /** Preview for the Variables dialog: {range, range_lz}. Falls back to the raw text when it cannot be parsed. */
    public static String[] preview(String raw, int total) {
        String shown = raw == null ? "" : raw.trim();
        if (shown.isEmpty()) return new String[] {"", ""};
        try {
            LinkedHashSet<Integer> seq = resolve(parse(shown), total, shown, new ArrayList<>());
            List<Integer> sorted = new ArrayList<>(seq);
            java.util.Collections.sort(sorted);
            int width = Integer.toString(Math.max(1, total)).length();
            return new String[] {format(sorted, 0), format(sorted, width)};
        } catch (ExportValidationException e) {
            return new String[] {shown, shown};
        }
    }

    public static int[] firstLast(Collection<Integer> sortedAsc) {
        List<Integer> l = new ArrayList<>(sortedAsc);
        return new int[] {l.get(0), l.get(l.size() - 1)};
    }
}
