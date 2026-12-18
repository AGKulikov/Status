/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import android.app.Application;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class ServiceResumeTest {
    @Test public void optionalFailureNeverPreventsRecoveryOfOtherServices() {
        AtomicInteger started = new AtomicInteger();
        Runnable denied = () -> { throw new IllegalStateException("disabled"); };
        ResumeReceiver.resumeOptional(denied, started::incrementAndGet);
        ResumeReceiver.resumeOptional(started::incrementAndGet, denied);
        ResumeReceiver.resumeOptional(denied, denied);
        assertEquals(2, started.get());
    }
}
