/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

import static dezz.status.widget.instrument.InstrumentColdWindowQuery.Result.*;
import static org.junit.Assert.*;

public final class InstrumentColdWindowQueryTest {
    private static String activity(int id, String pkg, String name, String bounds) {
        return "  Window #" + id + " Window{abc u0 " + pkg + "/" + pkg + name + "}:\n"
                + "    mDisplayId=2 stackId=" + id + " mSession=Session{abc}\n"
                + "    mOwnerUid=1000 package=" + pkg + " appop=NONE\n"
                + "    mAttrs={(0,0) ty=BASE_APPLICATION fmt=TRANSLUCENT}\n"
                + "    mHasSurface=true isReadyForDisplay()=true mWindowRemovalAllowed=false\n"
                + "    mFrame=" + bounds + " last=[0,0][0,0]\n    isOnScreen=true\n";
    }

    // Reconstructed only from the two lower window frames observed on KX11.
    private static final String START = "WINDOW MANAGER WINDOWS (dumpsys window windows)\n";
    private static final String HUD = activity(0, "com.ecarx.hud", ".hud.HomeActivity", "[0,720][728,906]");
    private static final String MENU = activity(1, "com.ecarx.dimmenu", ".MainActivity", "[728,720][1568,1032]");
    private static final String END = "  mSystemBooted=true mDisplayEnabled=true\n"
            + "  mDisplayFrozen=false windows=0 client=false apps=0 waitingForConfig=false\n";
    private static final String CLEAR = START + HUD + MENU + END;

    @Test public void onlyBothExactLowerActivitiesConfirmVacancy() {
        assertEquals(VACANT, InstrumentColdWindowQuery.inspect(CLEAR));
        assertEquals(VACANT, InstrumentColdWindowQuery.inspect(CLEAR.replace("\n", "\r\n")));
        for (String bad : new String[]{
                START + HUD + END, START + MENU + END, START + END, "",
                CLEAR.replace("mDisplayId=2", "mDisplayId=3"),
                CLEAR.replace("mDisplayFrozen=false", "mDisplayFrozen=true"),
                CLEAR.replace("mSystemBooted=true", "mSystemBooted=false"),
                CLEAR.replace("mDisplayEnabled=true", "mDisplayEnabled=false"),
                CLEAR.replace("isOnScreen=true", "isOnScreen=false"),
                CLEAR.replace("mHasSurface=true", "mHasSurface=false"),
                CLEAR.replace("Window #1", "Window #2"),
                CLEAR.replace("[0,720]", "[0,719]"),
                CLEAR.replace("[728,720]", "[728,719]"),
                CLEAR.replace(".MainActivity", ".CallActivity"),
                CLEAR.replace("package=com.ecarx.hud", "package=other"),
                CLEAR.replace(END, activity(2, "foreign", ".Camera", "[0,0][1920,720]") + END),
                CLEAR.replace(END, activity(2, "other", ".Menu", "[0,0][1920,720]")
                        .replace(" stackId=2", "").replace("BASE_APPLICATION", "APPLICATION_OVERLAY") + END),
                CLEAR.replace(END, activity(2, "ru.natro.statuswidget", ".Panel", "[0,0][1920,720]") + END)})
            assertFalse(bad, VACANT == InstrumentColdWindowQuery.inspect(bad));
    }

    @Test public void fullFreshFramedResultIsRequiredAndCannotBeReusedAfterExpiry() {
        for (int i = 0; i < 7; i++) {
            InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
            Matcher token = Pattern.compile("NATRO_EXIT_[a-f0-9]{32}").matcher(q.command(1_000));
            assertTrue(token.find());
            String raw = (i == 1 ? "" : token.group() + "_BEGIN\n") + CLEAR
                    + (i == 2 ? "" : token.group() + (i == 3 ? ":1" : ":0"));
            long now = i == 4 ? 999 : i == 5 ? 2_501 : 2_500;
            assertEquals(i == 0, q.finish(raw, i == 6 ? "failed" : null, now) == VACANT);
            assertFalse(q.fresh(2_501));
        }
    }

    private static InstrumentColdWindowQuery.Result framed(InstrumentColdWindowQuery q, String dump) {
        Matcher token = Pattern.compile("NATRO_EXIT_[a-f0-9]{32}").matcher(q.command(1_000));
        assertTrue(token.find());
        return q.finish(token.group() + "_BEGIN\n" + dump + token.group() + ":0", null, 2_499);
    }

    @Test public void expiryWhileQueuedOnMainIsNotAConfirmedConflict() {
        InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
        InstrumentColdWindowQuery.Result parsed = framed(q, CLEAR);
        assertEquals(VACANT, q.atAdmission(parsed, 2_200, 300));
        assertEquals(EXPIRED, q.atAdmission(parsed, 2_201, 300));
        assertEquals(VACANT, q.atAdmission(parsed, 2_500, 0));
        assertEquals(EXPIRED, q.atAdmission(parsed, 2_501, 0));
        assertEquals(OCCUPIED, q.atAdmission(OCCUPIED, 2_501, 300));
        assertEquals(TRANSPORT, q.atAdmission(TRANSPORT, 2_501, 300));
    }

    @Test public void occupiedReasonsAreFixedCodesOnly() {
        String task = activity(2, "other", ".PrivateTitle", "[0,0][1920,720]");
        String[] cases = {
                CLEAR.replace("ty=BASE_APPLICATION", "ty=OTHER"),
                CLEAR.replace("[728,906]", "[728,907]"),
                CLEAR.replace("[1568,1032]", "[1568,1031]"),
                CLEAR.replace(END, HUD.replace("#0", "#2") + END),
                CLEAR.replace(END, MENU.replace("#1", "#2") + END),
                CLEAR.replace(END, task + END),
                CLEAR.replace(END, task.replace(" stackId=2", "")
                        .replace("BASE_APPLICATION", "APPLICATION_OVERLAY") + END)
        };
        String[] codes = {"WINDOW_TYPE", "HUD_FRAME", "MENU_FRAME", "HUD_DUPLICATE",
                "MENU_DUPLICATE", "OTHER_TASK", "OVERLAY"};
        for (int i = 0; i < cases.length; i++) {
            InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
            assertEquals(OCCUPIED, framed(q, cases[i]));
            assertEquals(codes[i], q.conflict().name());
        }
        InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
        assertEquals(VACANT, framed(q, CLEAR));
        assertEquals(InstrumentColdWindowQuery.Conflict.NONE, q.conflict());
    }

    @Test public void completeLargeSnapshotStillChecksTheLastWindowAndRejectsOverflow() {
        StringBuilder dump = new StringBuilder(START).append(HUD).append(MENU);
        // Other displays can push a valid KX11 dump past the generic shell cap.
        String padding = new String(new char[2500]).replace('\0', 'x');
        for (int i = 2; i < 60; i++) {
            dump.append(activity(i, "test", ".Main", "[0,0][1920,720]")
                    .replace("mDisplayId=2", "mDisplayId=0")).append("    ").append(padding).append('\n');
        }
        assertTrue(dump.length() > 128 * 1024);
        assertEquals(VACANT, framed(new InstrumentColdWindowQuery(), dump.toString() + END));
        String conflict = activity(60, "foreign", ".Camera", "[0,0][1920,720]");
        assertEquals(OCCUPIED, framed(new InstrumentColdWindowQuery(), dump.toString() + conflict + END));
        while (dump.length() <= 1024 * 1024) dump.append("    ").append(padding).append('\n');
        assertNotEquals(VACANT, framed(new InstrumentColdWindowQuery(), dump.toString() + END));
    }

    @Test public void kx11OnlyStrictlyLowerNonBlockingOverlaysCanCoexistWithBothLowerOwners() {
        String lower = activity(2, "example.synthetic", ".Layer", "[0,720][728,906]")
                .replace(" stackId=2", "").replace("ty=BASE_APPLICATION fmt=TRANSLUCENT",
                        "ty=APPLICATION_OVERLAY fmt=TRANSLUCENT fl=NOT_FOCUSABLE");
        InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
        assertEquals(VACANT, framed(q, START + HUD + MENU + lower + END));
        assertTrue(q.detail().contains("overlays_below=1"));
        assertFalse(q.detail().contains("example"));
        assertEquals(INCOMPLETE, InstrumentColdWindowQuery.inspect(
                START + HUD + lower.replace("#2", "#1") + END));
        assertEquals(VACANT, InstrumentColdWindowQuery.inspect(START + HUD + MENU
                + lower.replace("[0,720][728,906]", "[728,720][1920,1080]") + END));
        for (String blocked : new String[]{
                lower.replace("[0,720]", "[0,719]"),
                lower.replace("[0,720][728,906]", "[0,0][1920,720]").replace("TRANSLUCENT", "TRANSPARENT"),
                lower.replace("[0,720][728,906]", "[0,0][1920,720]").replace("TRANSLUCENT", "OPAQUE"),
                lower.replace("NOT_FOCUSABLE", "FOCUSABLE"),
                lower.replace("NOT_FOCUSABLE", "NOT_FOCUSABLE|DIM_BEHIND"),
                lower.replace("NOT_FOCUSABLE", "FAKE_NOT_FOCUSABLE"),
                lower.replace("APPLICATION_OVERLAY", "SYSTEM_ALERT"),
                lower.replace("[728,906]", "[728,720]"),
                lower.replace("[728,906]", "[728,1081]"),
                lower.replace("[728,906]", "[0,900]"),
                lower.replace("mFrame=", "unknown="),
                lower.replace("mFrame=", "mFrame=[0,0][1920,720] last=[0,0][0,0]\n    mFrame="),
                lower.replace("mFrame=", "mAnimatingExit=true\n    mFrame="),
                lower.replace("mFrame=", "mFrame=["),
                lower.replace("[0,720]", "[-1,720]")}) {
            q = new InstrumentColdWindowQuery();
            assertEquals(OCCUPIED, framed(q, START + HUD + MENU + blocked + END));
            assertEquals(InstrumentColdWindowQuery.Conflict.OVERLAY, q.conflict());
        }
        String overlap = lower.replace("[0,720]", "[0,719]").replace("#2", "#0");
        q = new InstrumentColdWindowQuery();
        assertEquals(OCCUPIED, framed(q, START + overlap + HUD.replace("#0", "#1") + END));
        assertTrue(q.detail().contains("lower_hud=true lower_menu=false scan_complete=true"));
        assertTrue(q.detail().contains("blocking_region=driver"));
        q = new InstrumentColdWindowQuery();
        assertEquals(OCCUPIED, framed(q, START + overlap + MENU.replace("#1", "#2") + END));
        assertTrue(q.detail().contains("scan_complete=false"));
    }
}
