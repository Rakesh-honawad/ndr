package com.dellivery.ndr.llm;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ReplyGuardTest {
    @Test
    void blocksPromisesLinksAndInventedNumbers() {
        String facts = "cod_amount 399";
        for (String s : new String[] {"You will get a refund", "We can give a discount", "Delivery is free",
                "Pay at www.example.com", "I have booked it", "Please pay 299"})
            assertFalse(ReplyGuard.ok(s, facts), s);
        assertTrue(ReplyGuard.ok("The amount to pay is 399.", facts));
    }
}
