package com.dellivery.ndr.conversation;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Spots a customer saying the courier never came or never called. It records their claim
 * for the desk; it decides nothing about who is right and writes nothing to the TMS.
 */
public final class Dispute {
    private Dispute() {}

    private static final Pattern CLAIM = Pattern.compile(String.join("|",
            // English
            " (no ?one|nobody) (ever |even |actually )?(came|called|showed up|turned up|visited|rang) ",
            " (courier|delivery (boy|guy|man|person|agent)|rider|they) (has |have )?(never|did not|didnt|not) (even |ever |actually )?(come|came|call|called|show up|showed up|turn up|visit|visited) ",
            " (i |we )?(never|did not|didnt) (get|got|receive|received) (a |any )?(phone )?call ",
            " (got |received )?no (phone )?call (came|received|from (the )?(courier|delivery)) ",
            // Hinglish
            " (koi|courier|courier wala|delivery wala|delivery boy|delivery wale) (\\S+ ){0,3}?(nahi|nahin|nai) (aaya|aya|aaye|aye) ",
            " (koi|courier|courier wala|delivery wala|delivery boy|delivery wale) (\\S+ ){0,2}?(aaya|aya) (hi )?(nahi|nahin|nai) ",
            " (call|phone) (bhi |tak |hi )?(nahi|nahin|nai) (aaya|aya|kiya) ",
            // Hindi
            " (कोई|कूरियर|कोरियर|कूरियर वाला|डिलीवरी वाला|डिलीवरी बॉय) (\\S+ ){0,3}?नहीं (आया|आए|आये) ",
            " (कोई|कूरियर|कोरियर|कूरियर वाला|डिलीवरी वाला|डिलीवरी बॉय) (\\S+ ){0,2}?(आया|आए) (ही )?नहीं ",
            " (कॉल|काल|फोन) (भी |तक |ही )?नहीं (आया|किया) ",
            // Tamil
            " (யாரும்|கூரியர்|டெலிவரி பாய்|டெலிவரி ஆள்) (\\S+ ){0,3}?(வரவில்லை|வரவே இல்லை|வரல|வரலை) ",
            " யாரும் (\\S+ ){0,2}?(அழைக்கவில்லை|கூப்பிடவில்லை|கூப்பிடல) ",
            " (அழைப்பு|கால்|போன்|ஃபோன்) (எதுவும் |கூட )?(வரவில்லை|வரவே இல்லை|வரல|வரலை|செய்யவில்லை|பண்ணல|பண்ணவில்லை) "));

    public static boolean claimed(String text) {
        if (text == null) return false;
        // drop apostrophes and the Hindi nukta so "didn't" and "फ़ोन" match their plain forms
        String t = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("['’\\u093C]", "");
        t = Normalizer.normalize(t, Normalizer.Form.NFC).toLowerCase().replaceAll("[\\p{P}\\s]+", " ").trim();
        return CLAIM.matcher(" " + t + " ").find();
    }
}
