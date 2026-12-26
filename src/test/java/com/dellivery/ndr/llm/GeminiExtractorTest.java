package com.dellivery.ndr.llm;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

class GeminiExtractorTest {
    @Test
    void addressNeverLeaves() {
        assertNull(PiiGuard.safe("Flat 302, Sector 21, pincode 560038", null));
        assertEquals("call [phone]", PiiGuard.safe("call 98765 43210", null));
    }

    @Test
    void badModelOutputIsDropped() {
        var r = new GeminiExtractor("k", "m").parse("{\"intent\":\"REATTEMPT\",\"date\":\"soon\",\"slot\":\"night\"}", "x");
        assertNull(r.date());
        assertNull(r.slot());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
    void liveCall() {
        var gemini = new GeminiExtractor(System.getenv("GEMINI_API_KEY"), "gemini-3.5-flash-lite");
        assertEquals(GeminiExtractor.Intent.REFUSE, gemini.intent("I never ordered this, take it back", null));
        assertEquals(GeminiExtractor.Intent.PREPAID, gemini.intent("can I pay online instead", null));
    }
}
