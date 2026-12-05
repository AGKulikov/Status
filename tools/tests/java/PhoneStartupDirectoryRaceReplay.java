/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.content.Context;
import java.io.File;
import java.lang.reflect.Field;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Real three-writer directory-creation race; only synthetic clear records and temporary files. */
public final class PhoneStartupDirectoryRaceReplay {
    private static ExecutorService executor(String name) throws Exception {
        Field field = PhoneConnectionJournal.class.getDeclaredField(name);
        field.setAccessible(true);
        return (ExecutorService) field.get(null);
    }

    private static void settled() throws Exception {
        for (String name : new String[]{"WRITER", "INCIDENT_WRITER", "STARTUP_WRITER"})
            executor(name).submit(() -> {}).get(5, TimeUnit.SECONDS);
    }

    private static long counter(String name) {
        Matcher value = Pattern.compile("(?:^|, )" + name + "=([0-9]+)(?:,|$)")
                .matcher(PhoneConnectionJournal.writerState());
        if (!value.find()) throw new AssertionError("missing " + name);
        return Long.parseLong(value.group(1));
    }

    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        if (!root.isDirectory() && !root.mkdirs()) throw new AssertionError("fixture directory");
        int rounds = 300, startupFailures = 0, incidentFailures = 0, ordinaryFailures = 0, pending = 0;
        for (int i = 0; i < rounds; i++) {
            final File directory = new File(root, "case-" + i);
            if (!directory.mkdir()) throw new AssertionError("fixture requires a new directory");
            PhoneConnectionJournal.initialize(new Context() {
                @Override public File getFilesDir() { return directory; }
            });
            long startup = counter("startup_write_failures");
            long incidents = counter("incident_write_failures"), ordinary = counter("disk_failures");
            // All three actual writers race to create the same initially absent diagnostics child.
            PhoneConnectionJournal.clear();
            settled();
            if (counter("startup_write_failures") > startup) startupFailures++;
            if (counter("incident_write_failures") > incidents) incidentFailures++;
            if (counter("disk_failures") > ordinary) ordinaryFailures++;
            if (PhoneConnectionJournal.writerState().contains("startup_pending=true")) pending++;
        }
        String result = "fresh_directory_rounds=" + rounds + ", startup_failure_rounds=" + startupFailures
                + ", incident_failure_rounds=" + incidentFailures + ", ordinary_failure_rounds=" + ordinaryFailures
                + ", pending_after_settle_rounds=" + pending;
        System.out.println(result);
        if (startupFailures != 0 || incidentFailures != 0 || ordinaryFailures != 0 || pending != 0)
            throw new AssertionError("Concurrent directory creation must not be treated as unavailable storage: " + result);
        System.out.println("actual adapter PASS: concurrent directory creation, all three writers, no false pending state");
    }
}
