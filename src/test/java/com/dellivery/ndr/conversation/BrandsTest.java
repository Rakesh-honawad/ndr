package com.dellivery.ndr.conversation;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BrandsTest {
    @Test
    void unknownBrandUsesDefaults() {
        assertTrue(Brands.allows("Some New Brand", "reattempt"));
        assertFalse(Brands.allows("Some New Brand", "discount"));
        assertEquals("ta", Brands.language("Some New Brand", "ta"));
        assertEquals("en", Brands.language("Some New Brand", "fr"));
    }

    @Test
    void openerNamesTheBrand() {
        assertTrue(Brands.opener("Wakefit", "en", "Hello").contains("Wakefit"));
    }
}
