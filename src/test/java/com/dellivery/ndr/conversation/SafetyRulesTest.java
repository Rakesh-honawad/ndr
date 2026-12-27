package com.dellivery.ndr.conversation;

import static org.junit.jupiter.api.Assertions.*;

import com.dellivery.ndr.llm.PiiGuard;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SafetyRulesTest {
    @Test
    void optOutPhrases() {
        for (String s : new String[] {"STOP!!", "please stop", "stop calling me", "band karo", "message band karo",
                "stop bhejna band karo", "मुझे मैसेज मत भेजो", "மெசேஜ் அனுப்பாதீங்க"}) assertTrue(Rules.isStop(s), s);
        for (String s : new String[] {"You people are useless idiots, stop wasting my time", "don't call me in the morning",
                "tomorrow evening"}) assertFalse(Rules.isStop(s), s);
    }

    @Test
    void addressesStayLocal() {
        for (String s : new String[] {"12 MG Rd Indiranagar", "मेरा घर गांधी चौक मंदिर के सामने है",
                "காந்தி தெரு, பிள்ளையார் கோவில் பக்கத்தில்", "Gandhi chowk, mandir ke samne wala ghar"})
            assertNull(PiiGuard.safe(s, null), s);
        assertEquals("call [phone]", PiiGuard.safe("call ९८७६५४३२१०", null));
    }

    @Test
    void datesAndRefusals() {
        LocalDate today = LocalDate.of(2026, 12, 26);
        assertEquals(2, Rules.dateOffset("28 december evening", today));
        assertEquals(6, Rules.dateOffset("Jan 1", today));
        assertEquals(1, Rules.dayOffset("tmrw eve"));
        assertEquals("evening", Rules.slot("tmrw eve"));
        assertEquals(2, Rules.dayOffset("after 2 days"));
        assertTrue(Rules.isNo("no"));
        assertFalse(Rules.isNo("no, evening"));
        assertNull(Rules.request("cancel nahi karna"));
        assertNull(Rules.request("mujhe cancel nahi chahiye"));
    }

    @Test
    void smallTalkAndAbuse() {
        assertTrue(Rules.isGreeting("Hi!"));
        assertFalse(Rules.isGreeting("hi, tomorrow evening"));
        assertTrue(Rules.isThanks("ok thanks"));
        assertTrue(Rules.isAbuse("You people are useless idiots, stop wasting my time"));
        assertFalse(Rules.isAbuse("order from Bewakoof, tomorrow"));
    }

    @Test
    void messyReplies() {
        assertEquals("evening", Rules.slot("no, evening not morning"));
        assertEquals("prepaid", Rules.request("no cash, gpay"));
        assertEquals("rto", Rules.request("I don't want it anymore"));
        assertNull(Rules.request("don't return it"));
        assertTrue(Rules.isStop("stop msging me"));
        assertTrue(Rules.isYes("correct"));
    }

    @Test
    void questionIsNotAnAddress() {
        assertNotNull(PiiGuard.safe("आपके पास मेरा ऑर्डर है?", null));
        assertNull(PiiGuard.safe("मंदिर के पास", null));
    }

    @Test
    void slotIsRecheckedAtConfirmation() {
        LocalDate monday = LocalDate.of(2026, 12, 28);
        assertEquals(0, Rules.dayOffset("this morning"));
        assertEquals(0, Rules.dayOffset("tonight"));
        assertEquals("evening", Rules.slot("tonight"));
        assertTrue(Rules.stillBookable(monday, "evening", monday.atTime(19, 59)));
        assertFalse(Rules.stillBookable(monday, "evening", monday.atTime(20, 0)));
        assertFalse(Rules.stillBookable(monday, "morning", monday.atTime(12, 5)));
        assertFalse(Rules.stillBookable(monday, "morning", monday.plusDays(1).atTime(9, 0)));
    }

    @Test
    void asksForAPerson() {
        for (String s : new String[] {"Talk to a person", "I want to speak with a real human", "connect me to an agent", "but i want to talk to manager",
                "kisi se baat karni hai", "agent se baat karao", "किसी से बात करनी है"}) assertTrue(Rules.wantsPerson(s), s);
        for (String s : new String[] {"I will be the person at home", "tell the agent to come tomorrow", "kal baat karte hain"})
            assertFalse(Rules.wantsPerson(s), s);
    }

    @Test
    void everydayPhrasings() {
        assertEquals("morning", Rules.slot("before noon please"));
        assertEquals("afternoon", Rules.slot("post lunch"));
        assertEquals("evening", Rules.slot("6pm"));
        assertNull(Rules.slot("11pm"));
        assertEquals("morning", Rules.slot("kal savere"));
        assertTrue(Rules.isYes("haan bhai"));
        assertEquals("prepaid", Rules.request("net banking se"));
        assertNull(Rules.request("online nahi kar sakta"));
        assertEquals("rto", Rules.request("this is not my order"));
        for (String s : new String[] {"remove my number", "quit messaging me", "message karna band karo", "संदेश भेजना बंद करें"})
            assertTrue(Rules.isStop(s), s);
        assertFalse(Rules.isStop("who gave you my number"));
        assertEquals("rto", Rules.request("please send it back"));
        assertNull(Rules.request("don't send it back"));
    }

    @Test
    void ruledOutDaysAndFinalOptOuts() {
        assertEquals(2, Rules.dayOffset("not tomorrow, the day after, afternoon"));
        assertEquals(1, Rules.dayOffset("aaj possible nahi hai, kal subah"));
        assertEquals(2, Rules.dayOffset("कल नहीं, परसों शाम को"));
        assertEquals(2, Rules.dayOffset("நாளை வேண்டாம், நாளை மறுநாள் காலை"));
        assertEquals("evening", Rules.slot("tomorow evning pls"));
        assertTrue(Rules.isYes("yess"));
        assertTrue(Rules.isStop("I already told you, never contact me again"));
        assertTrue(Rules.isStop("இனி எனக்கு செய்தி அனுப்ப வேண்டாம்"));
        assertFalse(Rules.isStop("never call me before 5"));
    }
}
