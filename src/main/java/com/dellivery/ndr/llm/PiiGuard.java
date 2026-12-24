package com.dellivery.ndr.llm;

import java.util.regex.Pattern;

/** Decides what may leave our server for the LLM. */
public final class PiiGuard {
    private PiiGuard() {}

    private static final Pattern ADDRESS = Pattern.compile(
            "(?iu)pin ?code|\\b\\d{6}\\b|\\b\\d{3} \\d{3}\\b|\\bnear\\b|\\bke paas\\b|\\bopposite\\b|\\bbehind\\b"
            + "|\\b(flat|house|road|street|nagar|colony|layout|sector|apartment|floor|cross|block|lane)\\b"
            + "|\\b\\d{1,5}[a-z]?\\s*[,/]|\u0915\u0947 \u092A\u093E\u0938|\u0B85\u0BB0\u0BC1\u0B95\u0BBF\u0BB2\u0BCD");
    private static final Pattern EMAIL = Pattern.compile("\\S+@\\S+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s-]{7,}\\d");

    /** Masked text, or null if it looks like an address and must not be sent. */
    public static String safe(String text, String customerName) {
        if (ADDRESS.matcher(text).find()) return null;
        String t = PHONE.matcher(EMAIL.matcher(text).replaceAll("[email]")).replaceAll("[phone]");
        if (customerName != null) {
            for (String part : customerName.split("\\s+")) {
                if (part.length() > 2) t = t.replaceAll("(?iu)" + Pattern.quote(part), "[name]");
            }
        }
        return t;
    }
}
