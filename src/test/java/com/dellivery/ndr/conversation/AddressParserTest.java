package com.dellivery.ndr.conversation;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AddressParserTest {
    @Test
    void splitsAddressLandmarkAndPincode() {
        var a = AddressParser.parse("Flat 302, Shanti Apartments, Sector 21, near SBI ATM, pincode 560038");
        assertEquals("Flat 302, Shanti Apartments, Sector 21", a.line1());
        assertEquals("SBI ATM", a.landmark());
        assertEquals("560038", a.pincode());
    }

    @Test
    void shortPincodeIsNotAccepted() {
        assertEquals("", AddressParser.parse("Flat 3, Green Road, near park, pincode 56003").pincode());
    }
}
