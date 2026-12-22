/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Test;
import static org.junit.Assert.*;

public class MusicWaveRecoveryTest {
    private static void commit(MusicWaveRecovery r, long pid, long t, long seq, String mode) {
        r.nativeEvent(pid,t,seq,false,t,"QUEUE_APPLIED","NATIVE_STATE_COMMITTED",mode);
    }
    private static MusicWaveRecovery offline() {
        MusicWaveRecovery r = new MusicWaveRecovery();
        commit(r,42,1000,1,"OFFLINE");
        return r;
    }
    private static void has(MusicWaveRecovery r, String field) {
        assertTrue(r.describe(),r.describe().contains(field));
    }

    @Test public void validatedEthernetToWifiRequiresNewNativeCommit() {
        MusicWaveRecovery r = offline();
        long ticket = r.request(1000);
        r.network(ticket,1000,1010,1,4,true);
        assertEquals(-1,r.request(5999));
        r.nativeEvent(42,5000,2,false,5001,"ONLINE_RETRY_FAILED","KEEP_OFFLINE_RESULT","UNKNOWN");
        assertEquals(ticket,r.request(6000));
        r.network(ticket,6000,6010,2,1,true);
        has(r,"wave_return=AWAITING_COMMIT_AFTER_NETWORK");
        r.nativeEvent(42,6100,3,false,6101,"NATIVE_SERVICE_AVAILABILITY","FULL","UNKNOWN");
        r.nativeEvent(42,6200,4,false,6201,"ONLINE_RESULT_SELECTED","ONLINE_PROLONGATION_COMPLETED","UNKNOWN");
        r.nativeEvent(42,6300,5,false,6301,"ONLINE_MIGRATION_STARTED","ONLINE_SESSION_AVAILABLE","UNKNOWN");
        r.nativeEvent(42,6400,6,false,6401,"ONLINE_CREATION_RESULT","QUEUE_RESULT","ONLINE");
        assertTrue(r.watching());
        has(r,"wave_commit_after_change_ms=-1");
        commit(r,42,6500,7,"ONLINE");
        assertFalse(r.watching());
        has(r,"wave_return=ONLINE_COMMIT");
        has(r,"wave_commit_after_change_ms=490");
        assertEquals(-1,r.request(12000));
    }

    @Test public void sameRouteCanRegainValidationOrRemainUnavailable() {
        MusicWaveRecovery r = offline();
        long ticket = r.request(1000);
        r.network(ticket,1000,1010,3,1,false);
        r.network(ticket,6000,6010,3,1,false);
        has(r,"wave_validated_change_ms=-1");
        r.network(ticket,11000,11020,3,1,true);
        has(r,"wave_validated_change_ms=11020");
        r.network(ticket,16000,16001,null,0,false);
        r.network(ticket,21000,21010,4,1,true);
        has(r,"wave_validated_change_ms=11020");
        assertEquals(-1,r.request(101020));
        has(r,"wave_return=UNCONFIRMED_TIMEOUT");
        commit(r,42,101040,2,"ONLINE");
        has(r,"wave_return=LATE_ONLINE_COMMIT");
    }

    @Test public void noReaderNoNetworkAndRepeatedOfflineCannotRunForever() {
        MusicWaveRecovery r = offline();
        long ticket = r.request(1000);
        r.network(ticket,1000,4000,1,4,true);
        has(r,"wave_first_transport_mask=-1");
        commit(r,42,100000,2,"OFFLINE");
        assertEquals(ticket,r.request(180999));
        assertEquals(-1,r.request(181000));
        has(r,"wave_return=UNCONFIRMED_TIMEOUT");
        commit(r,42,601001,3,"ONLINE");
        has(r,"wave_return=UNCONFIRMED_TIMEOUT");
    }

    @Test public void lateNetworkResponsesCannotMoveAnotherEpisode() {
        MusicWaveRecovery r = offline();
        long first = r.request(1000);
        commit(r,42,1100,2,"ONLINE");
        commit(r,42,1200,3,"OFFLINE");
        long second = r.request(1200);
        assertNotEquals(first,second);
        r.network(first,1000,1300,1,4,true);
        has(r,"wave_first_transport_mask=-1");
        r.network(second,1200,1400,2,1,true);
        r.network(first,1300,1500,3,4,true);
        has(r,"wave_validated_change_ms=-1");
        r.interrupt("READER_STOPPED",1600);
        r.network(second,1700,1800,3,4,true);
        commit(r,42,1900,4,"ONLINE");
        has(r,"wave_return=READER_STOPPED");
    }

    @Test public void staleFutureAndMissingSequencesCannotProveReturn() {
        MusicWaveRecovery r = new MusicWaveRecovery();
        r.nativeEvent(42,1000,1,false,8000,"QUEUE_APPLIED","NATIVE_STATE_COMMITTED","OFFLINE");
        assertFalse(r.watching());
        commit(r,42,9000,2,"OFFLINE");
        r.nativeEvent(42,10000,3,false,9001,"QUEUE_APPLIED","NATIVE_STATE_COMMITTED","ONLINE");
        commit(r,42,5000,1,"ONLINE");
        assertTrue(r.watching());
        commit(r,42,11000,4,"ONLINE");
        has(r,"wave_return=SEQUENCE_GAP");
        commit(r,42,12000,5,"OFFLINE");
        r.nativeEvent(42,13000,6,true,13000,"QUEUE_APPLIED","NATIVE_STATE_COMMITTED","ONLINE");
        has(r,"wave_return=SEQUENCE_GAP");
        commit(r,42,14000,7,"OFFLINE");
        r.nativeEvent(42,15000,8,false,20500,"QUEUE_APPLIED","NATIVE_STATE_COMMITTED","ONLINE");
        has(r,"wave_return=STALE_EVENT");
    }

    @Test public void differentProcessUnknownModeAndClockConflictAreNotSuccess() {
        MusicWaveRecovery r = offline();
        commit(r,22,1100,1,"ONLINE");
        has(r,"wave_return=PID_CHANGED");
        commit(r,22,1200,2,"OFFLINE");
        commit(r,22,1400,3,"UNKNOWN");
        has(r,"wave_return=AMBIGUOUS_COMMIT");
        commit(r,22,1500,4,"OFFLINE");
        commit(r,22,1600,5,"ONLINE");
        commit(r,23,1600,1,"ONLINE");
        has(r,"wave_return=PID_CONFLICT");
        commit(r,23,1700,2,"OFFLINE");
        commit(r,23,1700,3,"ONLINE");
        has(r,"wave_return=AMBIGUOUS_COMMIT");
    }

    @Test public void nativeRetryFailureWithoutObservedOfflineRetainsItsRealTrigger() {
        MusicWaveRecovery r = new MusicWaveRecovery();
        r.nativeEvent(3,1010,45,false,1020,"ONLINE_RETRY_FAILED","KEEP_OFFLINE_RESULT","UNKNOWN");
        assertTrue(r.watching());
        commit(r,3,2100,46,"ONLINE");
        has(r,"wave_trigger=KEEP_OFFLINE_RESULT");
        has(r,"wave_return=ONLINE_COMMIT");
        has(r,"wave_commit_after_change_ms=-1");
    }

    @Test public void dec22WifiAlreadyValidatedAtFirstSampleDoesNotProveOnline() {
        MusicWaveRecovery r = offline();
        long ticket = r.request(1000);
        r.network(ticket,1000,1457,"wifi",1,true);
        has(r,"wave_first_validated_ms=1457");
        has(r,"wave_validated_change_ms=-1");
        has(r,"wave_commit_after_first_validated_ms=-1");
        long before = r.revision();
        r.network(ticket,16000,16457,"wifi",1,true);
        assertEquals(before+1,r.revision());
        has(r,"wave_awaiting_commit_15s=true");
        assertTrue(r.watching());
        r.network(ticket,21000,21457,"wifi",1,true);
        assertEquals(before+1,r.revision());
        commit(r,42,23000,2,"ONLINE");
        has(r,"wave_commit_after_first_validated_ms=21543");
        assertFalse(r.watching());
        commit(r,42,24000,3,"OFFLINE");
        has(r,"wave_first_validated_ms=-1");
        has(r,"wave_awaiting_commit_15s=false");
    }
}
