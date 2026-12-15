/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import dezz.status.widget.phone.transport.AncsProtocol;
import dezz.status.widget.phone.transport.v2.AncsCallbackDiagnosticsV2.Event;

/** Status names belong to the callback namespace. No recovery decisions or peer data. */
final class AncsBluetoothErrorV2 {
    private AncsBluetoothErrorV2() {}

    static String scanName(int code) {
        switch (code) {
            case 1: return "SCAN_FAILED_ALREADY_STARTED";
            case 2: return "SCAN_FAILED_APPLICATION_REGISTRATION_FAILED";
            case 3: return "SCAN_FAILED_INTERNAL_ERROR";
            case 4: return "SCAN_FAILED_FEATURE_UNSUPPORTED";
            case 5: return "SCAN_FAILED_OUT_OF_HARDWARE_RESOURCES";
            case 6: return "SCAN_FAILED_SCANNING_TOO_FREQUENTLY";
            default: return "unknown";
        }
    }

    static String describe(Event event, int status, int argument) {
        return describe(event, status, argument, false);
    }

    static String describe(Event event, int status, int argument, boolean exactAncsWrite) {
        boolean invalidParameter = exactAncsWrite && event == Event.WRITE
                && status == AncsProtocol.ERROR_INVALID_PARAMETER;
        String detail = "event=" + event + ", status=" + status
                + ", status_hex=0x" + Integer.toHexString(status)
                + ", status_name=" + (invalidParameter ? "ANCS_INVALID_PARAMETER" : statusName(event, status));
        if (event == Event.CONNECTION) detail += ", new_state=" + argument;
        if (event == Event.MTU) detail += ", mtu=" + argument;
        return detail + ", cause=unknown";
    }

    private static String statusName(Event event, int status) {
        if (status == 133) return "GATT_ERROR";
        if (event == Event.CONNECTION) {
            switch (status) {
                case 8: return "GATT_CONN_TIMEOUT";
                case 19: return "GATT_CONN_TERMINATE_PEER_USER";
                case 22: return "GATT_CONN_TERMINATE_LOCAL_HOST";
                case 62: return "GATT_CONN_FAIL_ESTABLISH";
                default: return "unknown";
            }
        }
        if (event == Event.READ || event == Event.WRITE || event == Event.DESCRIPTOR) {
            switch (status) {
                case 1: return "ATT_INVALID_HANDLE";
                case 2: return "ATT_READ_NOT_PERMITTED";
                case 3: return "ATT_WRITE_NOT_PERMITTED";
                case 5: return "ATT_INSUFFICIENT_AUTHENTICATION";
                case 6: return "ATT_REQUEST_NOT_SUPPORTED";
                case 8: return "ATT_INSUFFICIENT_AUTHORIZATION";
                case 12: return "ATT_INSUFFICIENT_ENCRYPTION_KEY_SIZE";
                case 14: return "ATT_UNLIKELY_ERROR";
                case 15: return "ATT_INSUFFICIENT_ENCRYPTION";
                default: return "unknown";
            }
        }
        return "unknown";
    }

    static String scope(boolean sameWrapper, boolean sameEpoch, boolean closing,
                        boolean frozen, boolean predatesLastCall) {
        if (!sameWrapper) return "stale_wrapper";
        if (!sameEpoch) return "stale_epoch";
        if (closing) return "closing";
        if (frozen) return "inactive";
        return predatesLastCall ? "predates_last_call" : "current_wrapper";
    }
}
