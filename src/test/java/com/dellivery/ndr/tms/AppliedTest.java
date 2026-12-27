package com.dellivery.ndr.tms;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AppliedTest {
    @Test
    void onlyTheRequestedSlotCounts() {
        var wanted = Applied.reattempt("2026-12-28", "evening");
        assertTrue(wanted.test("{\"next_attempt\":{\"date\":\"2026-12-28\",\"slot\":\"evening\"}}"));
        assertFalse(wanted.test("{\"next_attempt\":{\"date\":\"2026-12-28\",\"slot\":\"morning\"}}"));
        assertFalse(wanted.test("{}"));
    }
}
