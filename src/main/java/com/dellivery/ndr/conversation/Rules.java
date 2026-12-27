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
        return t.matches(".* never (contact|message|msg|text|call) me( again)? ")
                || t.matches(".* (remove (my|this) (number|no)|quit (messaging|msging|texting|calling)( me)?) .*")
                || t.matches(".* (message|messages|msg)( (karna|bhejna|mujhe))? band (karo|kar do|karein|kijiye) .*")
                || text.matches("(?s).*(\u092E\u0948\u0938\u0947\u091C|\u092E\u0947\u0938\u0947\u091C|\u0938\u0902\u0926\u0947\u0936) (\u092D\u0947\u091C\u0928\u093E|\u0915\u0930\u0928\u093E) \u092C\u0902\u0926.*")
                || t.matches(" (please |pls |plz )?(stop|unsubscribe|band karo|stop it|stop all|stop please|stop pls) ")
                || t.matches(".* (stop (bhejna|messaging|msging|messaging me|sending|calling|texting|msg|messages)|unsubscribe|(don't|dont|do not) (message|msg|text|contact)"
                        + "|(message|messages|msg) (band karo|band kar do|mat bhejo|mat bhejna|mat karo|mat karna|na karo|na bhejo)) .*")
                || text.matches("(?s).*(\u092E\u0948\u0938\u0947\u091C|\u092E\u0947\u0938\u0947\u091C|\u0938\u0902\u0926\u0947\u0936) (\u092E\u0924|\u092C\u0902\u0926).*")
                || text.matches("(?s).*(\u0BAE\u0BC6\u0B9A\u0BC7\u0B9C\u0BCD|\u0B9A\u0BC6\u0BAF\u0BCD\u0BA4\u0BBF) (\u0B85\u0BA9\u0BC1\u0BAA\u0BCD\u0BAA\u0BBE\u0BA4|\u0B9A\u0BC6\u0BAF\u0BCD\u0BAF\u0BBE\u0BA4|\u0BB5\u0BC7\u0BA3\u0BCD\u0B9F\u0BBE\u0BAE\u0BCD|\u0B85\u0BA9\u0BC1\u0BAA\u0BCD\u0BAA \u0BB5\u0BC7\u0BA3\u0BCD\u0B9F\u0BBE\u0BAE\u0BCD).*");
    }

    public static boolean isAbuse(String text) {
        return norm(text).matches(".* (idiot|idiots|useless|stupid|shut up|bakwas|chutiya|madarchod|bhenchod|\u092C\u0915\u0935\u093E\u0938) .*");
    }

    /** The customer asks for a person, by button or in their own words. */
    public static boolean wantsPerson(String text) {
        return norm(text).matches(".* ((talk|speak|chat|connect)( me)? (to|with) (a |an |the |your )?(real |live )?(person|human|agent|executive|someone|manager|supervisor)"
                + "|customer care|(human|agent|insaan|executive|manager) se baat|kisi (aadmi |insaan )?se baat) .*")
                || text.matches("(?s).*((किसी|इंसान|एजेंट) से बात|(ஆளுடன்|மனிதருடன்|ஒருவருடன்) பேச).*");
    }

    public static boolean isGreeting(String text) {
        return norm(text).matches(" (hi|hii+|hello|hey|namaste|namaskar|vanakkam|good (morning|afternoon|evening)|\u0928\u092E\u0938\u094D\u0924\u0947|\u0BB5\u0BA3\u0B95\u0BCD\u0B95\u0BAE\u0BCD) ");
    }

    public static boolean isThanks(String text) {
        return norm(text).matches(" (ok |okay )?(thanks|thank you|thankyou|thx|shukriya|dhanyavaad|dhanyavad|nandri|\u0927\u0928\u094D\u092F\u0935\u093E\u0926|\u0BA8\u0BA9\u0BCD\u0BB1\u0BBF) ");
    }

    private static final Set<String> NO = Set.of("no", "nope", "nahi", "nahin", "\u0928\u0939\u0940\u0902", "\u0B87\u0BB2\u0BCD\u0BB2\u0BC8", "\u0BB5\u0BC7\u0BA3\u0BCD\u0B9F\u0BBE\u0BAE\u0BCD");

    /** A bare refusal of the pending proposal; "no, evening" is not one. */
    public static boolean isNo(String text) {
        for (String w : norm(text).trim().split(" ")) if (!NO.contains(w)) return false;
        return true;
    }

    /** "28 December", "28th dec" or "December 28" as days from today; may fall outside the window. */
    public static Integer dateOffset(String text, LocalDate today) {
        var m = java.util.regex.Pattern.compile(" (?:(\\d{1,2})(?:st|nd|rd|th)? (jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*"
                + "|(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]* (\\d{1,2})(?:st|nd|rd|th)?) ").matcher(norm(text));
        if (!m.find()) return null;
        int day = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(4));
        String name = m.group(2) != null ? m.group(2) : m.group(3);
        int month = "janfebmaraprmayjunjulaugsepoctnovdec".indexOf(name) / 3 + 1;
        try {
            LocalDate d = LocalDate.of(today.getYear(), month, day);
            if (d.isBefore(today.minusMonths(6))) d = d.plusYears(1);
            return (int) java.time.temporal.ChronoUnit.DAYS.between(today, d);
        } catch (java.time.DateTimeException e) {
            return null;
        }
    }

    private static final Set<String> YES = Set.of("yes", "yeah", "yep", "ok", "okay", "sure", "confirm", "confirmed",
            "haan", "ha", "yess", "y", "ya", "yup", "theek", "\u0B86\u0BAE\u0BBE", "thik", "sahi", "\u0939\u093E\u0901", "\u0920\u0940\u0915", "\u0B86\u0BAE\u0BCD", "\u0B9A\u0BB0\u0BBF");
    private static final Set<String> FILLER = Set.of("please", "go", "ahead", "ji", "hai", "correct", "do", "it", "kar",
            "karo", "that's", "right", "bhai", "bhaiya", "sir", "\u091C\u0940", "\u0939\u0948", "\u0938\u0939\u0940");

    /** Every word must be a yes or a filler, so "yes but evening" is not a confirmation. */
    public static boolean isYes(String text) {
        boolean yes = false;
        for (String w : norm(text).trim().split(" ")) {
            if (YES.contains(w) || w.equals("correct")) yes = true;
            else if (!FILLER.contains(w)) return false;
        }
        return yes;
    }

    /** Clear requests that should not depend on the LLM. "prepaid", "rto" or null. */
    public static String request(String text) {
        String t = norm(text);
        if (t.matches(".* (don't cancel|dont cancel|do not cancel|not cancel|cancel (mat|nahi|nahin|na)) .*")) return null;
        if (t.matches(".* (pay online|online pay|online payment|upi|gpay|google pay|phonepe|phone pe|paytm) .*") || t.contains("\u0911\u0928\u0932\u093E\u0907\u0928") || t.contains("\u0B86\u0BA9\u0BCD\u0BB2\u0BC8\u0BA9\u0BCD") || t.contains("\u0B86\u0BA9\u0BCD\u0BB2\u0BC8\u0BA9\u0BBF")) return "prepaid";
        if (t.matches(".* (net ?banking|(pay|paid) (by|with) card|paise online|online (bhej|de|kar)) .*") && !t.matches(".* (nahi|not|don't|dont) .*"))
            return "prepaid";
        if (t.matches(".* (not my order|mera order nahi|parcel nahi lena|order nahi lena) .*") && dayOffset(text) == null)
            return "rto";
        if (text.contains("\u092E\u0947\u0930\u093E \u0911\u0930\u094D\u0921\u0930 \u0928\u0939\u0940\u0902")) return "rto";
        if (t.contains("\u0BAA\u0BBE\u0BB0\u0BCD\u0B9A\u0BB2\u0BCD \u0BB5\u0BC7\u0BA3\u0BCD\u0B9F\u0BBE\u0BAE\u0BCD") && dayOffset(text) == null) return "rto";
        boolean unwanted = t.matches(".* (return it|return the (parcel|order)|send (it |the parcel )?back|(don't|dont|do not) want (it|this|the order|the parcel)) .*")
                && dayOffset(text) == null && slot(text) == null && !t.matches(".* (don't|dont|do not|not) (return|send) .*");
        if (unwanted || t.matches(".* (never ordered|not ordered|didn't order|did not order|order nahi kiya|nahi chahiye|cancel) .*")
                || t.contains("\u0911\u0930\u094D\u0921\u0930 \u0928\u0939\u0940\u0902 \u0915\u093F\u092F\u093E") || t.contains("\u0930\u0926\u094D\u0926")
                || t.contains("\u0B86\u0BB0\u0BCD\u0B9F\u0BB0\u0BCD \u0B9A\u0BC6\u0BAF\u0BCD\u0BAF\u0BB5\u0BBF\u0BB2\u0BCD\u0BB2\u0BC8") || t.contains("\u0BB0\u0BA4\u0BCD\u0BA4\u0BC1")) return "rto";
        return null;
    }

    /** "6pm" or "10 am" as a slot word; hours outside delivery times are left alone. */
    private static String byClock(String t) {
        var m = java.util.regex.Pattern.compile(" (\\d{1,2}) ?(am|pm) ").matcher(t);
        if (!m.find()) return t;
        int hour = Integer.parseInt(m.group(1)) % 12 + (m.group(2).equals("pm") ? 12 : 0);
        String slot = hour >= 8 && hour < 12 ? "morning" : hour >= 12 && hour < 16 ? "afternoon" : hour >= 16 && hour < 20 ? "evening" : null;
        return slot == null ? t : t.substring(0, m.start()) + " " + slot + " " + t.substring(m.end());
    }

    public static String slot(String text) {
        String t = byClock(norm(text))
                .replaceAll(" before noon ", " morning ").replaceAll(" (post|after) lunch ", " afternoon ")
                .replaceAll(" (savere|savera|subha|\u0938\u0935\u0947\u0930\u0947) ", " subah ")
                .replaceAll(" \u0B95\u0BBE\u0BB2\u0BC8\u0BAF\u0BBF\u0BB2\u0BCD ", " \u0B95\u0BBE\u0BB2\u0BC8 ")
                .replaceAll(" \u0BAE\u0BBE\u0BB2\u0BC8\u0BAF\u0BBF\u0BB2\u0BCD | \u0B9A\u0BBE\u0BAF(\u0B99\u0BCD\u0B95\u0BBE\u0BB2\u0BAE\u0BCD|\u0BA8\u0BCD\u0BA4\u0BBF\u0BB0\u0BAE\u0BCD) ", " \u0BAE\u0BBE\u0BB2\u0BC8 ")
                .replaceAll(" (eve|evning|evng) ", " evening ").replaceAll(" tonight ", " evening ").replaceAll(" (mrng|morn) ", " morning ")
                .replaceAll(" not (morning|afternoon|evening) ", " ")
                .replaceAll(" (morning|afternoon|evening|subah|dopahar|shaam) (nahi|nahin) ", " ");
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
                .replaceAll(" \u0BA8\u0BBE\u0BB3\u0BC8\u0B95\u0BCD\u0B95\u0BC1 ", " \u0BA8\u0BBE\u0BB3\u0BC8 ")
                .replaceAll(" (tmrw|tmr|tmrrw|2moro|tomm?orow) ", " tomorrow ")
                .replaceAll(" this (?=(morning|afternoon|evening) )", " today ")
                .replaceAll(" tonight ", " today ")
                .replaceAll(" (after|in) (2|two) days | (2|do) din (baad|bad) ", " day after tomorrow ")
                .replaceAll(" the day after (?!tomorrow)", " day after tomorrow ")
                .replaceAll(" (today|aaj|tomorrow|kal) (possible )?(nahi|nahin) ", " ")
                .replaceAll(" (\u0906\u091C|\u0915\u0932) \u0928\u0939\u0940\u0902 ", " ")
                .replaceAll(" (\u0B87\u0BA9\u0BCD\u0BB1\u0BC1|\u0BA8\u0BBE\u0BB3\u0BC8) \u0BB5\u0BC7\u0BA3\u0BCD\u0B9F\u0BBE\u0BAE\u0BCD ", " ")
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
    /** Checked again at the moment of writing: time moves while we wait for the "yes". */
    public static boolean stillBookable(LocalDate date, String slot, java.time.LocalDateTime now) {
        return validDate(date, now.toLocalDate()) && !slotPassed(date, slot, now);
    }

    public static boolean validDate(LocalDate date, LocalDate today) {
        return !date.isBefore(today) && !date.isAfter(today.plusDays(3))
                && date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }
}
