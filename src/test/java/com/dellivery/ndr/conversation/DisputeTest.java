package com.dellivery.ndr.conversation;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DisputeTest {
    @Test
    void detectsClaims() {
        for (String s : new String[] {"Nobody came!", "no one even called me", "The delivery boy never came",
                "courier didn't call", "I did not receive any call", "they never showed up",
                "koi nahi aaya", "delivery wala ghar pe nahi aaya", "courier aaya hi nahi", "call bhi nahi kiya", "phone nahi aaya",
                "कोई नहीं आया", "डिलीवरी वाला आया ही नहीं", "मुझे फ़ोन नहीं आया",
                "யாரும் வரவில்லை", "கூரியர் வரல", "கால் எதுவும் வரவில்லை"}) assertTrue(Dispute.claimed(s), s);
    }

    @Test
    void ignoresOtherMessages() {
        for (String s : new String[] {"I was not at home", "I could not take the call", "don't call me", "I never ordered this",
                "please come tomorrow", "call me before you come", "I didn't call", "the courier came when I was out",
                "main nahi aa paya", "koi ghar pe nahi tha", "OTP nahi aaya", "call mat karo", "kal aana",
                "मैं घर पर नहीं था", "कॉल मत करो", "நான் வீட்டில் இல்லை", "OTP வரவில்லை", "நாளை வாருங்கள்"})
            assertFalse(Dispute.claimed(s), s);
    }
}
