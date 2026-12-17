package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class AccountInputTest {
    @Test
    public void vietnameseInputAndExplicitInternationalInputReachSameLookupKey() {
        assertEquals("+84912345678", AccountInput.phoneE164("0912 345 678"));
        assertEquals("+84912345678", AccountInput.phoneE164("+84 (912) 345-678"));
        assertEquals("+16505550101", AccountInput.phoneE164("+1 650 555 0101"));
    }

    @Test
    public void rejectsMalformedOrAmbiguousNumbers() {
        for (String phone : new String[]{"", "84912345678", "+000000000", "+84912/345678",
                "+84912a45678", "0016505550101", "+1234567890123456"}) {
            assertThrows(phone, IllegalArgumentException.class, () -> AccountInput.phoneE164(phone));
        }
    }

    @Test
    public void acceptsOnlySixAsciiOtpDigits() {
        assertTrue(AccountInput.isOtp("012345"));
        assertFalse(AccountInput.isOtp("12345"));
        assertFalse(AccountInput.isOtp("12 345"));
        assertFalse(AccountInput.isOtp("１２３４５６"));
    }

    @Test
    public void validatesTrimmedNamesAndCountsUnicodeCharacters() {
        assertEquals("Ánh Nguyễn", AccountInput.displayName("  Ánh Nguyễn  "));
        assertEquals("🎈".repeat(50), AccountInput.displayName("🎈".repeat(50)));
        assertThrows(IllegalArgumentException.class, () -> AccountInput.displayName(" \t "));
        assertThrows(IllegalArgumentException.class, () -> AccountInput.displayName("🎈".repeat(51)));
    }

    @Test
    public void trimsUnicodeSpacesAndRejectsInvisibleOrMultilineNames() {
        assertEquals("Ánh Minh", AccountInput.displayName("\u00a0 Ánh Minh\u2002"));
        for (String invalid : new String[]{"\u200b", "\u00a0 ", "\u2060", "An\nMinh", "Tên\tB"}) {
            assertThrows(IllegalArgumentException.class, () -> AccountInput.displayName(invalid));
        }
    }

    @Test
    public void nameLimitCountsCodePointsInsteadOfUtf16Units() {
        String atLimit = "Ă".repeat(49) + "🎈";
        assertEquals(atLimit, AccountInput.displayName("  " + atLimit + "  "));
        assertThrows(IllegalArgumentException.class, () -> AccountInput.displayName(atLimit + "B"));
    }

    @Test
    public void phoneNormalizationKeepsInternationalPrefixAndRejectsPaths() {
        assertEquals("+16505550181", AccountInput.phoneE164(" (+1) 650-555-0181 "));
        assertThrows(IllegalArgumentException.class, () -> AccountInput.phoneE164("+16505550181/other"));
        assertThrows(IllegalArgumentException.class, () -> AccountInput.phoneE164("+16505550181\n123"));
        assertFalse(AccountInput.isE164(null));
    }
}
