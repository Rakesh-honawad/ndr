package com.dellivery.ndr.llm;

import java.util.regex.Pattern;

/** Checks a model-written reply before a customer sees it. */
public final class ReplyGuard {
    private ReplyGuard() {}

    private static final Pattern BANNED = Pattern.compile("(?iu)refund|discount|cashback|compensat|waive|\\bfree\\b|guarantee|muft|https?:|www\\."
            + "|\\b(i|we)('ve| have) (booked|cancelled|updated|scheduled|changed)"
            + "|\u0930\u093F\u092B\u0902\u0921|\u091B\u0942\u091F|\u092E\u0941\u092B\u094D\u0924|\u0BA4\u0BB3\u0BCD\u0BB3\u0BC1\u0BAA\u0B9F\u0BBF|\u0B87\u0BB2\u0BB5\u0B9A");
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    public static boolean ok(String reply, String facts) {
        if (reply.isBlank() || reply.length() > 350 || BANNED.matcher(reply).find()) return false;
        var m = NUMBER.matcher(reply);
        while (m.find()) if (!facts.contains(m.group())) return false;
        return true;
    }
}
