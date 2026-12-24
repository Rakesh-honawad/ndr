package com.dellivery.ndr.conversation;

import java.util.regex.Pattern;

/** Reads an address without any LLM. */
public final class AddressParser {
    private AddressParser() {}
    public record Address(String line1, String landmark, String pincode) {}

    private static final Pattern PIN = Pattern.compile("(?<!\\d)\\d{6}(?!\\d)");

    public static Address parse(String text) {
        var m = PIN.matcher(text);
        String pin = m.find() ? m.group() : "";
        String s = text.substring(text.lastIndexOf(':') + 1)
                .replaceAll("(?iu)[,\\s]*(pin ?code|pin|\u092A\u093F\u0928 ?\u0915\u094B\u0921|\u092A\u093F\u0928|\u0BAA\u0BBF\u0BA9\u0BCD ?\u0B95\u0BCB\u0B9F\u0BC1|\u0BAA\u0BBF\u0BA9\u0BCD)?[\\s-]*(?<!\\d)\\d{5,6}(?!\\d).*$", "")
                .trim();
        while (true) {
            var end = Pattern.compile("[.\u0964]\\s+").matcher(s);
            if (!end.find() || s.substring(0, end.start()).matches("(?s).*[,\\d].*")) break;
            s = s.substring(end.end());
        }
        s = s.replaceFirst("(?i)^it is ", "").trim();
        String line1 = s, landmark = "";
        int comma = s.lastIndexOf(',');
        if (comma > 0) {
            line1 = s.substring(0, comma).trim();
            landmark = s.substring(comma + 1)
                    .replaceAll("(?iu)\\b(landmark|near|ke paas)\\b|\u0915\u0947 \u092A\u093E\u0938|\u0B85\u0BB0\u0BC1\u0B95\u0BBF\u0BB2\u0BCD", "")
                    .trim();
        }
        if (!line1.matches("(?s).*\\d.*")) return new Address("", "", pin);
        return new Address(line1, landmark, pin);
    }
}
