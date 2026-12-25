package com.dellivery.ndr.conversation;

import java.util.Map;

/** Fixed templates, so the agent can never invent a promise. */
public final class Replies {
    private Replies() {}

    public static String detect(String text, String previous) {
        if (text.codePoints().anyMatch(c -> c >= 0x0B80 && c <= 0x0BFF)) return "ta";
        if (text.codePoints().anyMatch(c -> c >= 0x0900 && c <= 0x097F)) return "hi";
        String t = Rules.norm(text);
        if (t.matches(".* (haan|nahi|kal|aaj|parso|hai|karo|bhej|chahiye|mein|shaam|subah|dopahar|theek|dunga|se) .*")) return "hinglish";
        if (t.trim().contains(" ") || t.matches(" (tomorrow|today|morning|afternoon|evening|hello|hey) ")) return "en";
        return previous; // "ok", "yes" or "STOP" alone keeps the language
    }

    // order: en, hi, hinglish, ta
    private static final Map<String, String[]> T = Map.of(
        "HELLO", new String[] {
            "Hi, we could not deliver your order. Which day (today, tomorrow, day after) and time (morning, afternoon, evening) suits you? Reply STOP to opt out.",
            "नमस्ते, आपका ऑर्डर डिलीवर नहीं हो पाया। किस दिन (आज, कल, परसों) और किस समय (सुबह, दोपहर, शाम) भेजें? बंद करने के लिए STOP लिखें।",
            "Hi, aapka order deliver nahi ho paya. Kis din (aaj, kal, parso) aur kis time (subah, dopahar, shaam) bhejein? Band karne ke liye STOP likhein.",
            "வணக்கம், உங்கள் ஆர்டரை டெலிவரி செய்ய முடியவில்லை. எந்த நாள் (இன்று, நாளை, நாளை மறுநாள்), எந்த நேரம் (காலை, மதியம், மாலை)? நிறுத்த STOP என அனுப்பவும்."},
        "ASK_DAY", new String[] {"Which day: today, tomorrow or day after?", "किस दिन: आज, कल या परसों?", "Kis din: aaj, kal ya parso?", "எந்த நாள்: இன்று, நாளை அல்லது நாளை மறுநாள்?"},
        "ASK_TIME", new String[] {"Which time: morning, afternoon or evening?", "किस समय: सुबह, दोपहर या शाम?", "Kis time: subah, dopahar ya shaam?", "எந்த நேரம்: காலை, மதியம் அல்லது மாலை?"},
        "CONFIRM", new String[] {"Book delivery on %s, %s? Reply yes to confirm.", "%s को %s में डिलीवरी बुक करें? पुष्टि के लिए हाँ लिखें।", "%s ko %s mein delivery book karein? Confirm karne ke liye haan likhein.", "%s அன்று %s டெலிவரி பதிவு செய்யவா? உறுதிப்படுத்த ஆம் என அனுப்பவும்."},
        "DONE", new String[] {"Done. Delivery is booked for %s, %s.", "हो गया। डिलीवरी %s को %s में बुक है।", "Ho gaya. Delivery %s ko %s mein book hai.", "முடிந்தது. %s அன்று %s டெலிவரி பதிவு செய்யப்பட்டது."},
        "BAD_DAY", new String[] {"We cannot deliver on that day (no Sundays). Please choose another day.", "उस दिन डिलीवरी नहीं हो सकती (रविवार बंद)। कोई और दिन बताइए।", "Us din delivery nahi ho sakti (Sunday band). Koi aur din batayein.", "அந்த நாளில் டெலிவரி இல்லை (ஞாயிறு கிடையாது). வேறு நாளைச் சொல்லுங்கள்."},
        "DESK", new String[] {"I could not confirm the booking yet. Our team will check and update you.", "बुकिंग की पुष्टि अभी नहीं हो पाई। हमारी टीम जाँच करके बताएगी।", "Booking abhi confirm nahi hui. Hamari team check karke batayegi.", "பதிவை இன்னும் உறுதிப்படுத்த முடியவில்லை. எங்கள் குழு சரிபார்த்துத் தெரிவிக்கும்."},
        "STOPPED", new String[] {"You will not receive any more messages.", "अब आपको कोई संदेश नहीं भेजा जाएगा।", "Ab aapko koi message nahi aayega.", "இனி உங்களுக்கு செய்திகள் அனுப்பப்படாது."},
        "ALREADY", new String[] {"Your delivery is already booked.", "आपकी डिलीवरी पहले से बुक है।", "Aapki delivery pehle se book hai.", "உங்கள் டெலிவரி ஏற்கனவே பதிவு செய்யப்பட்டுள்ளது."});

    private static final Map<String, String[]> SLOTS = Map.of(
        "morning", new String[] {"morning", "सुबह", "subah", "காலை"},
        "afternoon", new String[] {"afternoon", "दोपहर", "dopahar", "மதியம்"},
        "evening", new String[] {"evening", "शाम", "shaam", "மாலை"});

    private static int col(String lang) {
        return switch (lang == null ? "en" : lang) { case "hi" -> 1; case "hinglish" -> 2; case "ta" -> 3; default -> 0; };
    }

    public static String get(String key, String lang) { return T.get(key)[col(lang)]; }

    public static String get(String key, String lang, String date, String slot) {
        return String.format(get(key, lang), date, SLOTS.get(slot)[col(lang)]);
    }
}