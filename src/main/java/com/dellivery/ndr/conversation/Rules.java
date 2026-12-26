package com.dellivery.ndr.conversation;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Deterministic reading of common replies. A null result means "not sure". */
public final class Rules {
    private Rules() {}

    /** Lower-case words separated and padded by single spaces. */
    static String norm(String text) {
        return " " + String.join(" ", text.toLowerCase().trim().split("[\\s,.!?;:\u0964]+")) + " ";
    }

    public static boolean isStop(String text) {
        String t = norm(text.replace('\u2019', '\''));
        return t.equals(" stop ") || t.matches(".* (stop (bhejna|messaging|sending)|unsubscribe|(don't|dont|do not) (message|msg|text|contact)|(message|msg) (mat|na) (karo|karna|bhejo|bhejna)) .*");
    }

    private static final Set<String> YES = Set.of("yes", "yeah", "yep", "ok", "okay", "sure", "confirm", "confirmed",
            "haan", "ha", "theek", "thik", "sahi", "\u0939\u093E\u0901", "\u0920\u0940\u0915", "\u0B86\u0BAE\u0BCD", "\u0B9A\u0BB0\u0BBF");
    private static final Set<String> FILLER = Set.of("please", "go", "ahead", "ji", "hai", "correct", "do", "it", "kar",
            "karo", "that's", "right", "\u091C\u0940", "\u0939\u0948", "\u0938\u0939\u0940");

    /** Every word must be a yes or a filler, so "yes but evening" is not a confirmation. */
    public static boolean isYes(String text) {
        boolean yes = false;
        for (String w : norm(text).trim().split(" ")) {
            if (YES.contains(w)) yes = true;
            else if (!FILLER.contains(w)) return false;
        }
        return yes;
    }

    /** Clear requests that should not depend on the LLM. "prepaid", "rto" or null. */
    public static String request(String text) {
        String t = norm(text);
        if (t.matches(".* (don't cancel|cancel mat|not cancel) .*")) return null;
        if (t.matches(".* (pay online|online pay|online payment|upi) .*") || t.contains("\u0911\u0928\u0932\u093E\u0907\u0928") || t.contains("\u0B86\u0BA9\u0BCD\u0BB2\u0BC8\u0BA9\u0BCD")) return "prepaid";
        if (t.matches(".* (never ordered|not ordered|didn't order|did not order|order nahi kiya|nahi chahiye|cancel) .*")
                || t.contains("\u0911\u0930\u094D\u0921\u0930 \u0928\u0939\u0940\u0902 \u0915\u093F\u092F\u093E") || t.contains("\u0930\u0926\u094D\u0926")
                || t.contains("\u0B86\u0BB0\u0BCD\u0B9F\u0BB0\u0BCD \u0B9A\u0BC6\u0BAF\u0BCD\u0BAF\u0BB5\u0BBF\u0BB2\u0BCD\u0BB2\u0BC8") || t.contains("\u0BB0\u0BA4\u0BCD\u0BA4\u0BC1")) return "rto";
        return null;
    }

    public static String slot(String text) {
        String t = norm(text);
        Map<String, String[]> words = new LinkedHashMap<>();
        words.put("morning", new String[] {"morning", "subah", "\u0938\u0941\u092C\u0939", "\u0B95\u0BBE\u0BB2\u0BC8"});
        words.put("afternoon", new String[] {"afternoon", "dopahar", "\u0926\u094B\u092A\u0939\u0930", "\u0BAE\u0BA4\u0BBF\u0BAF\u0BAE\u0BCD"});
        words.put("evening", new String[] {"evening", "shaam", "sham", "\u0936\u093E\u092E", "\u0BAE\u0BBE\u0BB2\u0BC8"});
        String found = null;
        for (var e : words.entrySet()) {
            for (String w : e.getValue()) {
                if (t.contains(" " + w + " ")) {
                    if (found != null && !found.equals(e.getKey())) return null;
                    found = e.getKey();
                }
            }
        }
        return found;
    }

    /** Days from today: 0, 1 or 2. Null if absent or if two different days are mentioned. */
    public static Integer dayOffset(String text) {
        String t = norm(text)
                .replaceAll(" (today|aaj|tomorrow|kal) (nahi|nahin) ", " ")
                .replaceAll(" not (today|tomorrow) ", " ");
        boolean two = false;
        for (String w : new String[] {"day after tomorrow", "parso", "parson",
                "\u092A\u0930\u0938\u094B\u0902", "\u0BA8\u0BBE\u0BB3\u0BC8 \u0BAE\u0BB1\u0BC1\u0BA8\u0BBE\u0BB3\u0BCD"}) {
            if (t.contains(" " + w + " ")) {
                two = true;
                t = t.replace(" " + w + " ", " ");
            }
        }
        boolean one = has(t, "next day", "tomorrow", "kal", "\u0915\u0932", "\u0BA8\u0BBE\u0BB3\u0BC8");
        boolean zero = has(t, "today", "aaj", "\u0906\u091C", "\u0B87\u0BA9\u0BCD\u0BB1\u0BC1");
        if ((two ? 1 : 0) + (one ? 1 : 0) + (zero ? 1 : 0) != 1) return null;
        return two ? 2 : one ? 1 : 0;
    }

    private static boolean has(String t, String... words) {
        for (String w : words) if (t.contains(" " + w + " ")) return true;
        return false;
    }

    /** TMS rule: today to 3 days ahead, never Sunday. Pass today's date in Asia/Kolkata. */

        /** Days from today to a named weekday (0-6), or null if none or two different days. */
    public static Integer weekdayOffset(String text, LocalDate today) {
        String t = norm(text);
        String[][] days = {
            {"monday", "somvar", "somwar", "\u0938\u094B\u092E\u0935\u093E\u0930", "\u0BA4\u0BBF\u0B99\u0BCD\u0B95\u0BB3\u0BCD"},
            {"tuesday", "mangalvar", "mangalwar", "\u092E\u0902\u0917\u0932\u0935\u093E\u0930", "\u0B9A\u0BC6\u0BB5\u0BCD\u0BB5\u0BBE\u0BAF\u0BCD"},
            {"wednesday", "budhvar", "budhwar", "\u092C\u0941\u0927\u0935\u093E\u0930", "\u0BAA\u0BC1\u0BA4\u0BA9\u0BCD"},
            {"thursday", "guruvar", "guruwar", "\u0917\u0941\u0930\u0941\u0935\u093E\u0930", "\u0BB5\u0BBF\u0BAF\u0BBE\u0BB4\u0BA9\u0BCD"},
            {"friday", "shukravar", "shukrawar", "\u0936\u0941\u0915\u094D\u0930\u0935\u093E\u0930", "\u0BB5\u0BC6\u0BB3\u0BCD\u0BB3\u0BBF"},
            {"saturday", "shanivar", "shaniwar", "\u0936\u0928\u093F\u0935\u093E\u0930", "\u0B9A\u0BA9\u0BBF"},
            {"sunday", "ravivar", "raviwar", "\u0930\u0935\u093F\u0935\u093E\u0930", "\u0B9E\u0BBE\u0BAF\u0BBF\u0BB1\u0BC1"}};
        Integer found = null;
        for (int i = 0; i < days.length; i++) {
            for (String w : days[i]) {
                if (t.contains(" " + w + " ")) {
                    int offset = (i + 1 - today.getDayOfWeek().getValue() + 7) % 7;
                    if (found != null && found != offset) return null;
                    found = offset;
                }
            }
        }
        return found;
    }
        /** True if the slot is today and already over. Pass the time in Asia/Kolkata. */
    public static boolean slotPassed(LocalDate date, String slot, java.time.LocalDateTime now) {
        int end = switch (slot) { case "morning" -> 12; case "afternoon" -> 16; case "evening" -> 20; default -> 24; };
        return date.equals(now.toLocalDate()) && now.getHour() >= end;
    }
    public static boolean validDate(LocalDate date, LocalDate today) {
        return !date.isBefore(today) && !date.isAfter(today.plusDays(3))
                && date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }
}
