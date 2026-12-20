/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.io.IOException;

/** The WebSocket actually closed, or the bound network disappeared. A server
 * rejection, arbitrary IOException or protocol error is never sufficient. */
final class SprutTransportLoss extends IOException {
    SprutTransportLoss() { super("Sprut.hub transport disconnected"); }
    SprutTransportLoss(Throwable cause) { super("Sprut.hub transport disconnected", cause); }
}
