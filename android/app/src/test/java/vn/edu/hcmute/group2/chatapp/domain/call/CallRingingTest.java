package vn.edu.hcmute.group2.chatapp.domain.call;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class CallRingingTest {
    private static final long START = 1_700_000_000_000L;

    @Test public void restoredCallUsesOnlyRemainingTime() {
        assertEquals(60_000L, CallRinging.remainingMillis(START, START));
        assertEquals(1L, CallRinging.remainingMillis(START, START + 59_999));
    }

    @Test public void staleOrUnconfirmedCallIsNotPresented() {
        assertEquals(0L, CallRinging.remainingMillis(START, START + 60_000));
        assertEquals(0L, CallRinging.remainingMillis(START, START + 360_000));
        assertEquals(0L, CallRinging.remainingMillis(0, START));
        assertEquals(0L, CallRinging.remainingMillis(null, START));
    }

    @Test public void clockSkewDoesNotExtendRingingBeyondOneMinute() {
        assertEquals(60_000L, CallRinging.remainingMillis(START + 4000, START));
        assertEquals(0L, CallRinging.remainingMillis(START + 120_000, START));
    }
}
