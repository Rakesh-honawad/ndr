package com.dellivery.ndr.conversation;

import java.util.Map;

public final class Openers {
    private Openers() {}

    // order: en, hi, ta
    private static final Map<String, String[]> T = Map.of(
        "CUSTOMER_NOT_REACHABLE", new String[] {
            "Hi, we could not reach you to deliver your order. Which day (today, tomorrow, day after) and time (morning, afternoon, evening) suits you?",
            "नमस्ते, डिलीवरी के समय आपसे संपर्क नहीं हो पाया। किस दिन (आज, कल, परसों) और किस समय (सुबह, दोपहर, शाम) भेजें?",
            "வணக்கம், டெலிவரிக்கு உங்களைத் தொடர்பு கொள்ள முடியவில்லை. எந்த நாள் (இன்று, நாளை, நாளை மறுநாள்), எந்த நேரம் (காலை, மதியம், மாலை)?"},
        "FUTURE_DELIVERY_REQUESTED", new String[] {
            "Hi, you asked for a later delivery. Which day (today, tomorrow, day after) and time (morning, afternoon, evening)?",
            "नमस्ते, आपने बाद में डिलीवरी माँगी थी। किस दिन (आज, कल, परसों) और किस समय (सुबह, दोपहर, शाम)?",
            "வணக்கம், பின்னர் டெலிவரி கேட்டிருந்தீர்கள். எந்த நாள் (இன்று, நாளை, நாளை மறுநாள்), எந்த நேரம் (காலை, மதியம், மாலை)?"},
        "COD_NOT_READY", new String[] {
            "Hi, delivery failed because cash was not ready. You can pay online, or tell us a day and time when cash will be ready.",
            "नमस्ते, कैश तैयार न होने से डिलीवरी नहीं हुई। ऑनलाइन पेमेंट करें, या दिन और समय बताइए जब कैश तैयार हो।",
            "வணக்கம், பணம் தயாராக இல்லாததால் டெலிவரி ஆகவில்லை. ஆன்லைனில் செலுத்தலாம், அல்லது பணம் தயாராகும் நாள், நேரம் சொல்லுங்கள்."},
        "ADDRESS_ISSUE", new String[] {
            "Hi, we could not deliver because of an address problem. Please send your full address with landmark and 6-digit pincode.",
            "नमस्ते, पते की समस्या से डिलीवरी नहीं हो पाई। पूरा पता, लैंडमार्क और 6 अंकों का पिनकोड भेजें।",
            "வணக்கம், முகவரி சிக்கலால் டெலிவரி ஆகவில்லை. முழு முகவரி, அடையாளம், 6 இலக்க பின்கோடு அனுப்புங்கள்."},
        "CUSTOMER_REFUSED", new String[] {
            "Hi, our courier reported that the order was not accepted. Should we deliver again (tell us day and time), or return it?",
            "नमस्ते, कूरियर के अनुसार ऑर्डर स्वीकार नहीं हुआ। दोबारा भेजें (दिन और समय बताइए) या वापस कर दें?",
            "வணக்கம், ஆர்டர் ஏற்கப்படவில்லை என கூரியர் தெரிவித்தார். மீண்டும் அனுப்பவா (நாள், நேரம் சொல்லுங்கள்) அல்லது திருப்பி அனுப்பவா?"});

    public static String hello(String reason, String pref) {
        String[] t = T.getOrDefault(reason, T.get("CUSTOMER_NOT_REACHABLE"));
        return switch (pref) {
            case "hi" -> t[1] + " बंद करने के लिए STOP लिखें।";
            case "ta" -> t[2] + " நிறுத்த STOP என அனுப்பவும்.";
            case "en" -> t[0] + " Reply STOP to opt out.";
            default -> t[0] + " / " + t[1] + " (STOP = opt out)";
        };
    }
}