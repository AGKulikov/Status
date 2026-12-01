/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

/** The existing passive registration probe, with safe explanations for unavailable evidence. */
public final class GattRegistrationProbeV2 {
    public static final class Result {
        public final Integer clientIf;
        public final String reason;
        public final String exceptionClass;
        private Result(Integer clientIf, String reason, String exceptionClass) {
            this.clientIf = clientIf; this.reason = reason; this.exceptionClass = exceptionClass;
        }
    }
    private GattRegistrationProbeV2() {}

    public static Result read(Object gatt) {
        if (gatt == null) return new Result(null, "no_wrapper", "none");
        Class<?> type = gatt.getClass();
        while (type != null) {
            try {
                java.lang.reflect.Field field = type.getDeclaredField("mClientIf");
                field.setAccessible(true);
                Object value = field.get(gatt);
                if (!(value instanceof Number)) {
                    return new Result(null, value == null ? "null_field" : "non_numeric_field", "none");
                }
                int clientIf = ((Number) value).intValue();
                return new Result(clientIf, clientIf > 0 ? "registered" : "not_registered", "none");
            } catch (NoSuchFieldException missing) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException | RuntimeException unavailable) {
                return new Result(null, "field_access_failed", unavailable.getClass().getSimpleName());
            }
        }
        return new Result(null, "field_missing", "none");
    }
}
