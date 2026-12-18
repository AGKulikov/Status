package ru.natro.renewallab;

import android.os.Build;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28)
public class AndroidProfilesTest {
    @Test public void signedFixturesUnderApi28() throws Exception {
        assertEquals(28, Build.VERSION.SDK_INT);
        TransactionTest.main(new String[] {System.getProperty("lab.now"), System.getProperty("lab.team"),
            System.getProperty("lab.device"), System.getProperty("lab.other")});
    }
}
