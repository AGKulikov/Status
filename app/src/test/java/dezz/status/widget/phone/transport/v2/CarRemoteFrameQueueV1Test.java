/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public final class CarRemoteFrameQueueV1Test {
    @Test public void statePressureNeverEvictsCatalogOrSyncBoundary() {
        CarRemoteFrameQueueV1 queue = new CarRemoteFrameQueueV1();
        long sequence = 1L;
        for (int id = 1; id <= 39; id++) {
            assertNotNull(queue.offer(frame(IphoneCarRemoteProtocolV1.Type.CATALOG,
                    id, 1, id == 39 ? 0 : IphoneCarRemoteProtocolV1.FLAG_MORE,
                    sequence++)));
        }
        queue.offer(frame(IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE,
                0, 0, 0, sequence++));
        for (int id = 1; id <= 180; id++) {
            queue.offer(frame(IphoneCarRemoteProtocolV1.Type.STATE,
                    id, 0, IphoneCarRemoteProtocolV1.FLAG_AVAILABLE, sequence++));
        }

        int catalogs = 0;
        int sync = 0;
        byte[] raw;
        while ((raw = queue.poll()) != null) {
            IphoneCarRemoteProtocolV1.Frame decoded = IphoneCarRemoteProtocolV1.decode(raw);
            assertNotNull(decoded);
            if (decoded.type == IphoneCarRemoteProtocolV1.Type.CATALOG) catalogs++;
            if (decoded.type == IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE) sync++;
        }
        assertEquals(39, catalogs);
        assertEquals(1, sync);
    }

    @Test public void latestStateForOneControlReplacesOlderSnapshot() {
        CarRemoteFrameQueueV1 queue = new CarRemoteFrameQueueV1();
        queue.offer(state(11, 1, 1));
        assertEquals(CarRemoteFrameQueueV1.OfferResult.REPLACED_STATE,
                queue.offer(state(11, 2, 2)));
        assertEquals(1, queue.size());
        IphoneCarRemoteProtocolV1.Frame latest =
                IphoneCarRemoteProtocolV1.decode(queue.poll());
        assertNotNull(latest);
        assertEquals(2, latest.value);
    }

    @Test public void providerStaysAheadOfSyncDuringPauseAndPressure() {
        CarRemoteFrameQueueV1 queue = new CarRemoteFrameQueueV1();
        queue.offer(state(0xfb, 1, 2));
        queue.offer(frame(IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE, 0, 0, 0, 3));
        org.junit.Assert.assertTrue(queue.pauseRejectedSync(
                frame(IphoneCarRemoteProtocolV1.Type.CATALOG, 1, 1, 0, 1), 4000));
        queue.offer(state(0xfb, 0, 4));
        for (int i = 1; i <= 150; i++) queue.offer(state(i, 1, i + 4));
        assertEquals(1, IphoneCarRemoteProtocolV1.decode(queue.poll()).sequence);
        IphoneCarRemoteProtocolV1.Frame provider = IphoneCarRemoteProtocolV1.decode(queue.poll());
        assertEquals(0xfb, provider.controlId);
        assertEquals(2, provider.sequence);
        assertEquals(0, provider.value);
        assertEquals(IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE,
                IphoneCarRemoteProtocolV1.decode(queue.poll()).type);
    }

    @Test public void expiryDoesNotLoseLaterResultsOrFreshCatalog() {
        CarRemoteFrameQueueV1 queue = new CarRemoteFrameQueueV1();
        queue.offer(frame(IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE, 0, 0, 0, 3));
        org.junit.Assert.assertTrue(queue.pauseRejectedSync(
                frame(IphoneCarRemoteProtocolV1.Type.CATALOG, 7, 1, 0, 2), 4000));
        queue.offer(IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
                IphoneCarRemoteProtocolV1.Type.RESULT, 7, 0, 0, 1, 4, 1, 0)));
        queue.offer(frame(IphoneCarRemoteProtocolV1.Type.CATALOG, 1, 1, 0, 5));
        queue.offer(frame(IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE, 0, 0, 0, 6));
        queue.expirePausedSync(4000);
        assertEquals(3, queue.size());
        for (long i=4; i<=6; i++) assertEquals(i, IphoneCarRemoteProtocolV1.decode(queue.poll()).sequence);
    }

    @Test public void commandIsNeverARetryableCatalogRecord() {
        CarRemoteFrameQueueV1 queue = new CarRemoteFrameQueueV1();
        queue.offer(frame(IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE, 0, 0, 0, 3));
        byte[] command = IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
                IphoneCarRemoteProtocolV1.Type.COMMAND, 1, 1, 0, 1, 2, 1, 10));
        org.junit.Assert.assertFalse(queue.pauseRejectedSync(command, 4000));
        assertEquals(1, queue.size());
    }

    private static byte[] state(int id, int value, long sequence) {
        return IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
                IphoneCarRemoteProtocolV1.Type.STATE, id, 0,
                IphoneCarRemoteProtocolV1.FLAG_AVAILABLE, 0, sequence, value, 0));
    }

    private static byte[] frame(IphoneCarRemoteProtocolV1.Type type, int id, int code,
                                int flags, long sequence) {
        return IphoneCarRemoteProtocolV1.encode(new IphoneCarRemoteProtocolV1.Frame(
                type, id, code, flags, 0, sequence, 0, 0));
    }
}
