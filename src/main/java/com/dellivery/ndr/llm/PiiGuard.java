package com.dellivery.ndr.llm;

import java.util.regex.Pattern;

/** Decides what may leave our server for the LLM. */
public final class PiiGuard {
    private PiiGuard() {}

    private static final Pattern ADDRESS = Pattern.compile(
            "(?iu)pin ?code|\\b\\d{6}\\b|\\b\\d{3} \\d{3}\\b|\\bnear\\b|\\bke paas\\b|\\bopposite\\b|\\bbehind\\b"
            + "|\\b(flat|house|road|street|nagar|colony|layout|sector|apartment|floor|cross|block|lane|rd|st|marg|gali|chowk|mohalla|village|enclave|phase|mandir|society|building|tower|villa|plot|ke samne|ke piche|ke peeche)\\b"
            + "|\u0917\u0932\u0940|\u091A\u094C\u0915|\u092E\u0902\u0926\u093F\u0930|\u0938\u093E\u092E\u0928\u0947|\u092A\u0940\u091B\u0947|\u0928\u0917\u0930|\u092E\u094B\u0939\u0932\u094D\u0932\u093E|\u092E\u0915\u093E\u0928|\u0938\u095C\u0915|\u0938\u0921\u093C\u0915|\u0930\u094B\u0921|\u0915\u0949\u0932\u094B\u0928\u0940"
            + "|\u0BA4\u0BC6\u0BB0\u0BC1|\u0B9A\u0BBE\u0BB2\u0BC8|\u0BA8\u0B95\u0BB0\u0BCD|\u0B95\u0BCB\u0BB5\u0BBF\u0BB2\u0BCD|\u0BAA\u0B95\u0BCD\u0B95\u0BA4\u0BCD\u0BA4\u0BBF\u0BB2\u0BCD|\u0B8E\u0BA4\u0BBF\u0BB0\u0BBF\u0BB2\u0BCD|\u0BB5\u0BC0\u0B9F\u0BCD\u0B9F\u0BC1 \u0B8E\u0BA3\u0BCD"
            + "|(?<!\\p{Nd})\\p{Nd}{6}(?!\\p{Nd})"
            + "|\\b\\d{1,5}[a-z]?\\s*[,/]|(?<!\u0906\u092A)\u0915\u0947 \u092A\u093E\u0938|\u0B85\u0BB0\u0BC1\u0B95\u0BBF\u0BB2\u0BCD");
    private static final Pattern EMAIL = Pattern.compile("\\S+@\\S+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\p{Nd}[\\p{Nd}\\s-]{7,}\\p{Nd}");

    /** Masked text, or null if it looks like an address and must not be sent. */
    public static String safe(String text, String customerName) {
        if (ADDRESS.matcher(text).find()) return null;
        String t = PHONE.matcher(EMAIL.matcher(text).replaceAll("[email]")).replaceAll("[phone]");
        t = t.replaceAll("(?iu)(my name is|mera naam|this is) +\\p{L}+( \\p{Lu}\\p{L}+)?", "$1 [name]");
        if (customerName != null) {
            for (String part : customerName.split("\\s+")) {
                if (part.length() > 2) t = t.replaceAll("(?iu)" + Pattern.quote(part), "[name]");
            }
        }
        return t;
    }
}
