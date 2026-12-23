package com.dellivery.ndr.conversation;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RulesTest {
    @Test
    void stopIsNotAbuse() {
        assertTrue(Rules.isStop("STOP"));
        assertTrue(Rules.isStop("stop bhejna band karo"));
        assertFalse(Rules.isStop("stop wasting my time"));
    }

    @Test
    void readsCorrectedDay() {
        assertEquals(2, Rules.dayOffset("kal nahi, parso"));
        assertEquals("evening", Rules.slot("parso shaam ko bhej do"));
        assertFalse(Rules.isYes("haan but evening"));
    }

    @Test
    void sundayIsRejected() {
        LocalDate friday = LocalDate.of(2026, 12, 25);
        assertFalse(Rules.validDate(friday.plusDays(2), friday));
        assertTrue(Rules.validDate(friday.plusDays(1), friday));
    }
}
