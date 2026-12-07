/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class PhoneInstallPauseGateTest {
    private static class Phone implements PhoneInstallPauseGate.Participant {
        int pauses, resumes;
        boolean failResume;
        public void pauseForInstall() { pauses++; }
        public void resumeAfterInstall() {
            resumes++;
            if (failResume) throw new IllegalStateException("test");
        }
    }
    @Test public void prepublishedControllerIsStoppedAndNewOneCannotStart() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        Phone prepared = new Phone(), duringInstall = new Phone();
        assertTrue(gate.admit(prepared));
        Object lease = gate.begin();
        assertFalse(gate.admit(duringInstall));
        gate.pauseParticipants(lease);
        assertEquals(1, prepared.pauses);
        assertEquals(1, duringInstall.pauses);
        gate.end(lease);
        assertEquals(1, prepared.resumes);
        assertEquals(1, duringInstall.resumes);
        assertTrue(gate.admit(duringInstall));
    }
    @Test public void cancellationBeforeWorkerRunsDoesNotStopPhoneLater() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        Phone phone = new Phone();gate.admit(phone);
        Object lease = gate.begin();gate.end(lease);gate.pauseParticipants(lease);
        assertEquals(0, phone.pauses);assertEquals(1, phone.resumes);
    }
    @Test public void lateEndCannotReleaseNextInstall() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        Object first = gate.begin();gate.end(first);
        Object next = gate.begin();gate.end(first);
        assertTrue(gate.paused());gate.end(next);assertFalse(gate.paused());
    }
    @Test public void removedServiceDoesNotResumeAfterCancel() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        Phone phone = new Phone();gate.admit(phone);
        Object lease=gate.begin();gate.pauseParticipants(lease);gate.remove(phone);gate.end(lease);
        assertEquals(1,phone.pauses);assertEquals(0,phone.resumes);
    }
    @Test public void oneResumeFailureDoesNotStrandAnotherController() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        Phone failed=new Phone(), healthy=new Phone();failed.failResume=true;
        gate.admit(failed);gate.admit(healthy);Object lease=gate.begin();
        try {gate.end(lease);fail();}catch(IllegalStateException expected){}
        assertFalse(gate.paused());assertEquals(1,failed.resumes);assertEquals(1,healthy.resumes);
    }
    @Test public void duplicateInstallerIsRefusedWithoutReplacingToken() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();Object lease=gate.begin();
        try {gate.begin();fail();}catch(IllegalStateException expected){}
        gate.end(lease);assertFalse(gate.paused());
    }
    @Test public void admissionIsAlreadyClosedWhileControllerCleanupBlocks() throws Exception {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        CountDownLatch entered=new CountDownLatch(1), release=new CountDownLatch(1);
        gate.admit(new Phone(){ public void pauseForInstall(){entered.countDown();try{
            assertTrue(release.await(2,TimeUnit.SECONDS));
        }catch(InterruptedException error){throw new AssertionError(error);}}});
        Object lease=gate.begin();Thread worker=new Thread(()->gate.pauseParticipants(lease));worker.start();
        try {assertTrue(entered.await(2,TimeUnit.SECONDS));assertFalse(gate.admit(new Phone()));}
        finally {release.countDown();worker.join(2000);gate.end(lease);}
        assertFalse(worker.isAlive());
    }
    @Test public void timeoutReleasesAdmissionWithoutWaitingForControllerResume() {
        PhoneInstallPauseGate gate = new PhoneInstallPauseGate();
        Phone phone = new Phone();gate.admit(phone);Object lease=gate.begin();
        Runnable resume=gate.release(lease);
        assertFalse(gate.paused());assertEquals(0,phone.resumes);
        gate.pauseParticipants(lease);assertEquals(0,phone.pauses);
        resume.run();assertEquals(1,phone.resumes);
    }

}
