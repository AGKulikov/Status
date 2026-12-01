/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.*;
import org.junit.Test;

public final class GattRegistrationProbeV2Test {
    private static class Registered { private int mClientIf = 17; }
    private static final class Derived extends Registered { }
    private static final class Empty { private int mClientIf; }
    private static final class NonNumeric { private String mClientIf = "private data"; }
    private static final class NullValue { private Object mClientIf; }
    private static final class BrokenNumber {
        private Number mClientIf = new Number() {
            public int intValue() { throw new IllegalStateException("private detail"); }
            public long longValue() { return 0L; }
            public float floatValue() { return 0F; }
            public double doubleValue() { return 0D; }
        };
    }

    @Test public void positiveSuperclassFieldRemainsRegistrationEvidence() {
        GattRegistrationProbeV2.Result r = GattRegistrationProbeV2.read(new Derived());
        assertEquals(Integer.valueOf(17), r.clientIf);
        assertEquals("registered", r.reason);
    }
    @Test public void zeroDoesNotBecomeUnavailableOrRegistrationProof() {
        GattRegistrationProbeV2.Result r = GattRegistrationProbeV2.read(new Empty());
        assertEquals(Integer.valueOf(0), r.clientIf);
        assertEquals("not_registered", r.reason);
    }
    @Test public void missingNullAndWrongTypeAreDistinctWithoutFieldContents() {
        assertEquals("field_missing", GattRegistrationProbeV2.read(new Object()).reason);
        assertEquals("no_wrapper", GattRegistrationProbeV2.read(null).reason);
        assertEquals("non_numeric_field", GattRegistrationProbeV2.read(new NonNumeric()).reason);
        assertEquals("null_field", GattRegistrationProbeV2.read(new NullValue()).reason);
        assertNull(GattRegistrationProbeV2.read(new NonNumeric()).clientIf);
    }
    @Test public void exceptionOnlyRetainsSafeClassAndCannotEscapeProbe() {
        GattRegistrationProbeV2.Result r = GattRegistrationProbeV2.read(new BrokenNumber());
        assertNull(r.clientIf);
        assertEquals("field_access_failed", r.reason);
        assertEquals("IllegalStateException", r.exceptionClass);
    }
}
