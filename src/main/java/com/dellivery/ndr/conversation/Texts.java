package com.dellivery.ndr.conversation;

import java.util.Map;

public final class Texts {
    private Texts() {}

    // order: en, hi, hinglish, ta
    private static final Map<String, String[]> T = Map.of(
        "ASK_ADDR", new String[] {"Please send your full address with landmark and 6-digit pincode.", "कृपया पूरा पता, लैंडमार्क और 6 अंकों का पिनकोड भेजें।", "Poora address, landmark aur 6 digit pincode bhejein.", "முழு முகவரி, அடையாளம் மற்றும் 6 இலக்க பின்கோடு அனுப்புங்கள்."},
        "BAD_PIN", new String[] {"We cannot use that pincode. Please send a correct 6-digit pincode.", "यह पिनकोड सही नहीं है। सही 6 अंकों का पिनकोड भेजें।", "Yeh pincode sahi nahi hai. Sahi 6 digit pincode bhejein.", "அந்த பின்கோடு சரியில்லை. சரியான 6 இலக்க பின்கோடு அனுப்புங்கள்."},
        "CONFIRM_ADDR", new String[] {"Update the address to %s? Reply yes.", "पता %s कर दें? हाँ लिखें।", "Address %s kar dein? Haan likhein.", "முகவரியை %s என மாற்றவா? ஆம் என அனுப்பவும்."},
        "CONFIRM_PREPAID", new String[] {"Switch this order to online payment? Reply yes.", "इस ऑर्डर को ऑनलाइन पेमेंट में बदलें? हाँ लिखें।", "Order ko online payment mein badal dein? Haan likhein.", "ஆன்லைன் கட்டணத்திற்கு மாற்றவா? ஆம் என அனுப்பவும்."},
        "CONFIRM_RTO", new String[] {"Cancel delivery and return the parcel? Reply yes.", "डिलीवरी रद्द करके पार्सल वापस भेजें? हाँ लिखें।", "Delivery cancel karke parcel wapas bhej dein? Haan likhein.", "டெலிவரியை ரத்து செய்து திருப்பி அனுப்பவா? ஆம் என அனுப்பவும்."},
        "DONE_ADDR", new String[] {"Your address is updated.", "आपका पता अपडेट हो गया।", "Aapka address update ho gaya.", "உங்கள் முகவரி புதுப்பிக்கப்பட்டது."},
        "DONE_PREPAID", new String[] {"Please complete your online payment using the link.", "हो गया। आपको पेमेंट लिंक भेजा जाएगा।", "Ho gaya. Aapko payment link bheja jayega.", "முடிந்தது. கட்டண இணைப்பு அனுப்பப்படும்."},
        "DONE_RTO", new String[] {"Okay, the parcel will be returned. Thank you.", "ठीक है, पार्सल वापस भेज दिया जाएगा। धन्यवाद।", "Theek hai, parcel wapas bhej diya jayega. Dhanyavaad.", "சரி, பார்சல் திருப்பி அனுப்பப்படும். நன்றி."},
        "NO_PROMISE", new String[] {"I cannot offer refunds or discounts. Should we deliver again, or return the parcel?", "रिफंड या छूट का वादा नहीं कर सकते। दोबारा डिलीवरी करें या पार्सल वापस भेजें?", "Refund ya discount nahi de sakte. Dobara delivery karein ya parcel wapas bhejein?", "பணத்திரும்பல் அல்லது தள்ளுபடி தர இயலாது. மீண்டும் டெலிவரி செய்யவா அல்லது திருப்பி அனுப்பவா?"},
        "CLOSE", new String[] {"Sorry for the trouble. Our team can help you if needed. Thank you.", "असुविधा के लिए खेद है। ज़रूरत हो तो हमारी टीम मदद करेगी।", "Takleef ke liye sorry. Zarurat ho to hamari team madad karegi.", "சிரமத்திற்கு வருந்துகிறோம். தேவைப்பட்டால் எங்கள் குழு உதவும்."});

    public static String get(String key, String lang) {
        int i = switch (lang) { case "hi" -> 1; case "hinglish" -> 2; case "ta" -> 3; default -> 0; };
        return T.get(key)[i];
    }
}