package lab;

import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** Match only the verified action/scheme sets extracted by run.sh. Does not launch an app. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, manifest=Config.NONE)
public class PackageFilterTest {
    @Test public void replacementBroadcast() throws Exception {
        assertEquals(28, Build.VERSION.SDK_INT);
        int checked = 0;
        for (String line : Files.readAllLines(Paths.get(System.getProperty("filters")))) {
            String[] row = line.split("\\t", -1);
            IntentFilter f = new IntentFilter();
            for (String action : row[1].split(",")) f.addAction(action);
            if (!row[2].isEmpty()) f.addDataScheme(row[2]);
            int code = f.match(Intent.ACTION_MY_PACKAGE_REPLACED, null, null, null, null, "lab");
            boolean global = f.match(Intent.ACTION_PACKAGE_REPLACED, null, "package",
                    Uri.parse("package:lab.updated"), null, "lab") >= 0;
            System.out.println(row[0] + " MY_PACKAGE_REPLACED=" + code
                    + " PACKAGE_REPLACED(package:lab.updated)=" + global);
            if ("iPhone-Bridge".equals(row[0])) {
                assertEquals(IntentFilter.NO_MATCH_DATA, code);
                assertTrue(global);
            } else {
                assertTrue(code >= 0);
                assertFalse(global);
            }
            checked++;
        }
        assertEquals(4, checked);
    }
}
