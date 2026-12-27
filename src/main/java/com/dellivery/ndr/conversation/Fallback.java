package com.dellivery.ndr.conversation;

public final class Fallback {
    private Fallback() {}

    public static String get(String key, String lang) {
        if (key.equals("GREETING")) return switch (lang) {
            case "hi" -> "नमस्ते! आपके पार्सल के लिए क्या करें: नया दिन और समय, नया पता, ऑनलाइन पेमेंट, या वापसी?";
            case "hinglish" -> "Namaste! Aapke parcel ke liye kya karein: naya din aur time, naya address, online payment, ya wapas?";
            case "ta" -> "வணக்கம்! உங்கள் பார்சலுக்கு என்ன செய்யலாம்: புதிய நாள் மற்றும் நேரம், புதிய முகவரி, ஆன்லைன் கட்டணம், அல்லது திருப்பி அனுப்புவது?";
            default -> "Hello! What should we do with your parcel: a new day and time, a new address, pay online, or return it?";
        };
        if (key.equals("ALL_SET")) return switch (lang) {
            case "hi" -> "आपका अनुरोध दर्ज हो चुका है। धन्यवाद।";
            case "hinglish" -> "Aapki request ho chuki hai. Dhanyavaad.";
            case "ta" -> "உங்கள் கோரிக்கை பதிவாகிவிட்டது. நன்றி.";
            default -> "Your request is already recorded. Thank you.";
        };
        if (key.equals("NEED_PIN")) return switch (lang) {
            case "hi" -> "कृपया पूरा पता 6 अंकों के पिनकोड के साथ भेजें।";
            case "hinglish" -> "Poora address 6 digit pincode ke saath bhejein.";
            case "ta" -> "முழு முகவரியை 6 இலக்க பின்கோடுடன் அனுப்புங்கள்.";
            default -> "Please send the full address with its 6-digit pincode.";
        };
        if (key.equals("SLOT_OVER")) return switch (lang) {
            case "hi" -> "आज का वह समय निकल चुका है। किस और दिन भेजें: कल या परसों?";
            case "hinglish" -> "Aaj ka woh time nikal chuka hai. Kis aur din bhejein: kal ya parso?";
            case "ta" -> "இன்றைய அந்த நேரம் முடிந்துவிட்டது. வேறு எந்த நாள்: நாளை அல்லது நாளை மறுநாள்?";
            default -> "That time today has already passed. Which other day should we come: tomorrow or the day after?";
        };
        if (key.equals("EXPIRED")) return switch (lang) {
            case "hi" -> "वह समय अब निकल चुका है, इसलिए कुछ बुक नहीं हुआ। कौन सा दिन और समय रखें?";
            case "hinglish" -> "Woh time ab nikal chuka hai, isliye kuch book nahi hua. Kaunsa din aur time rakhein?";
            case "ta" -> "அந்த நேரம் கடந்துவிட்டதால் எதுவும் பதிவு செய்யப்படவில்லை. எந்த நாள் மற்றும் நேரம் வேண்டும்?";
            default -> "That time has now passed, so nothing was booked. Which day and time should we come instead?";
        };
        if (key.equals("PERSON")) return switch (lang) {
            case "hi" -> "कृपया प्रतीक्षा करें। हमारे डिलीवरी सपोर्ट एग्ज़ीक्यूटिव यहीं आपको जवाब देंगे।";
            case "hinglish" -> "Please wait kijiye. Hamare Delivery Support Executive yahin reply karenge.";
            case "ta" -> "தயவுசெய்து காத்திருங்கள். எங்கள் டெலிவரி சப்போர்ட் எக்ஸிகியூட்டிவ் இங்கே பதிலளிப்பார்.";
            default -> "Please wait. Our Delivery Support Executive will reply to you here.";
        };
        if (key.equals("CLOSED_BY_DESK")) return switch (lang) {
            case "hi" -> "यह चैट बंद कर दी गई है। धन्यवाद।";
            case "hinglish" -> "Yeh chat band kar di gayi hai. Dhanyavaad.";
            case "ta" -> "இந்த உரையாடல் முடிக்கப்பட்டது. நன்றி.";
            default -> "This chat is now closed. Thank you.";
        };
        if (key.equals("DECLINED")) return switch (lang) {
            case "hi" -> "ठीक है, कुछ नहीं बदला गया। आप क्या चाहते हैं: नया दिन और समय, नया पता, ऑनलाइन पेमेंट, या पार्सल वापस?";
            case "hinglish" -> "Theek hai, kuch nahi badla. Aap kya chahte hain: naya din aur time, naya address, online payment, ya parcel wapas?";
            case "ta" -> "சரி, எதுவும் மாற்றப்படவில்லை. புதிய நாள் மற்றும் நேரம், புதிய முகவரி, ஆன்லைன் கட்டணம், அல்லது திருப்பி அனுப்புவது, எது வேண்டும்?";
            default -> "Okay, nothing was changed. Would you like a new day and time, a new address, to pay online, or to return the parcel?";
        };
        int i = switch (key) { case "MENU" -> 0; case "HANDOFF" -> 1; default -> 2; };
        return switch (lang) {
            case "hi" -> new String[] {"माफ़ कीजिए, मैं समझ नहीं पाया। आप क्या चाहते हैं: नया दिन और समय, नया पता, ऑनलाइन पेमेंट, या पार्सल वापस?",
                    "मैं आपको हमारी टीम से जोड़ रहा हूँ। वे जल्द आपसे बात करेंगे।", "आपका संदेश हमारी टीम को मिल गया है। वे यहीं जवाब देंगे।"}[i];
            case "hinglish" -> new String[] {"Sorry, main samajh nahi paaya. Aap kya chahte hain: naya din aur time, naya address, online payment, ya parcel wapas?",
                    "Main aapko hamari team se jod raha hoon. Woh jaldi baat karenge.", "Aapka message hamari team ko mil gaya hai. Woh yahin reply karenge."}[i];
            case "ta" -> new String[] {"மன்னிக்கவும், புரியவில்லை. புதிய நாள் மற்றும் நேரம், புதிய முகவரி, ஆன்லைன் கட்டணம், அல்லது பார்சலைத் திருப்பி அனுப்புவது, எது வேண்டும்?",
                    "உங்களை எங்கள் குழுவுடன் இணைக்கிறேன். விரைவில் தொடர்பு கொள்வார்கள்.", "உங்கள் செய்தி எங்கள் குழுவுக்குக் கிடைத்தது. இங்கேயே பதிலளிப்பார்கள்."}[i];
            default -> new String[] {"Sorry, I did not understand. Would you like a new day and time, a new address, to pay online, or to return the parcel?",
                    "I am connecting you to our team. They will reply soon.", "Our team has your message and will reply here."}[i];
        };
    }
}