package dezz.status.widget.instrument;
import org.junit.Test;
import static org.junit.Assert.*;

public class InstrumentDisplayOwnerTest {
    private static final String PKG = "ru.natro.statuswidget";
    private static final String OWN = PKG + "/dezz.status.widget.instrument.InstrumentPanelActivity";
    private static final String HUD = "com.ecarx.hud/com.ecarx.hud.hud.HomeActivity";
    private static final String MENU = "com.ecarx.dimmenu/com.ecarx.dimmenu.MainActivity";

    // Reconstruct the 15 Dec counters with separately verified KX11 task geometry.
    // The archived panel.log only has counts, so do not infer actual geometry from it.
    private static String container(int id, String owner, String bounds) {
        return "Stack id=" + id + " bounds=[0,0][1920,1080] displayId=2 userId=0\n"
                + " configuration={}\n taskId=" + id + ": private-label bounds=" + bounds
                + " userId=0 visible=true topActivity=ComponentInfo{" + owner + "}\n";
    }

    private static String combinedDisplay() {
        return stack(0, true, "other/.Home") + stack(1, true, "other/.Page")
                + container(12, HUD, "[0,720][728,906]")
                + container(14, OWN, "[0,0][1920,720]")
                + container(15, MENU, "[728,720][1568,1032]")
                + "Stack id=22 bounds=[0,0][1920,1080] displayId=2 userId=0\n";
    }

    @Test public void lowerTasksOnlyPermitRefreshingAnExistingKx11Panel() {
        String raw = combinedDisplay();
        assertTrue(InstrumentDisplayOwner.describe(raw, 2, PKG).contains(
                "target_stacks=4, visible_panel=1, visible_other=2, unparsed_visible=0, overlapping_other=2"));
        assertFalse(InstrumentDisplayOwner.owns(raw, 2, PKG));
        assertFalse(InstrumentDisplayOwner.regionVacant(raw, 2, PKG, 1920, 720));
        InstrumentDisplayOwner.WakeOwner result = InstrumentDisplayOwner.forWake(raw, 2, PKG);
        assertFalse(result.strict);
        assertTrue(result.lowerOemTasks);
        assertTrue(result.description.contains("wake_owner=lower_oem_tasks"));
        assertTrue(result.description.contains("task=[0,720][728,906]"));
        assertTrue(result.description.contains("task=[728,720][1568,1032]"));
        assertFalse(result.description.contains("private-label"));
        assertFalse(result.description.contains("ecarx"));
        assertFalse(result.description.contains(PKG));
        assertTrue(InstrumentDisplayOwner.forWake(raw.replace(HUD, "com.ecarx.hud/.hud.HomeActivity")
                .replace(MENU, "com.ecarx.dimmenu/.MainActivity").replace("\n", "\r\n"), 2, PKG).lowerOemTasks);
    }

    @Test public void twoOverlapsAndKnownOemPackagesAloneNeverAuthorizeARefresh() {
        String raw = combinedDisplay();
        for (String bad : new String[]{
                raw.replace("[0,720][728,906]", "[0,719][728,906]"),
                raw.replace("[728,720][1568,1032]", "[728,719][1568,1032]"),
                raw.replace("[0,720][728,906]", "[0,0][1920,1080]"),
                raw.replace("bounds=[0,720][728,906]", ""),
                raw.replace("taskId=12:", "taskId=unknown:"),
                raw.replace("[0,720][728,906]", "[0,720][728,906] bounds=broken"),
                raw.replace("[0,0][1920,720]", "[0,0][1280,720]"),
                raw.replace("[0,0][1920,1080]", "[0,0][1920,719]"),
                raw.replace(MENU, "com.ecarx.dimmenu/.CallActivity"),
                raw.replace(HUD, "com.ecarx.hud/.UnknownActivity"),
                raw.replace(HUD, "other/.Navigation"),
                raw.replace(" taskId=12:", " taskId=11: background visible=false\n taskId=12:"),
                raw.replace(" taskId=12:", " taskId=11: background visible=true\n taskId=12:"),
                raw.replace(" taskId=12:", " invalid_row\n taskId=12:"),
                raw + container(24, HUD, "[0,720][728,906]"),
                raw + container(27, OWN, "[0,0][1920,720]")}) {
            InstrumentDisplayOwner.WakeOwner result = InstrumentDisplayOwner.forWake(bad, 2, PKG);
            assertFalse(result.description, result.strict || result.lowerOemTasks);
        }
        assertFalse(InstrumentDisplayOwner.forWake(raw.replace("displayId=2", "displayId=3"),
                3, PKG).lowerOemTasks);
    }

    @Test public void completeFreshQueryAndReadyWindowAreBothRequired() {
        InstrumentPanelLaunchCoordinator.WindowState ready = new InstrumentPanelLaunchCoordinator.WindowState(
                true, true, true, true, true, 2, 1920, 720);
        for (int age : new int[]{241, 391, 304, 1501, -1}) {
            InstrumentOwnerQuery query = new InstrumentOwnerQuery();
            java.util.regex.Matcher frame = java.util.regex.Pattern.compile("NATRO_EXIT_[a-f0-9]{32}")
                    .matcher(query.command(10_000));
            assertTrue(frame.find());
            String output = frame.group() + "_BEGIN\n" + combinedDisplay() + frame.group() + ":0";
            InstrumentOwnerQuery.Observation observed = query.finish(output, null, 10_000 + age, 2, PKG);
            assertEquals(age >= 0 && age <= 1500, observed.mayRefresh(ready, 2));
            assertFalse(observed.panelRegionVacant);
            assertFalse(observed.panelOwnsDisplay);
            assertFalse(observed.mayRefresh(InstrumentPanelLaunchCoordinator.WindowState.absent(), 2));
            assertFalse(observed.mayRefresh(new InstrumentPanelLaunchCoordinator.WindowState(
                    true, true, true, true, true, 2, 1920, 1080), 2));
            assertFalse(observed.mayRefresh(new InstrumentPanelLaunchCoordinator.WindowState(
                    true, true, true, true, false, 2, 1920, 720), 2));
        }
    }
    private static String stack(int display, boolean visible, String component) {
        return "Stack id=4 bounds=[0,0][1920,720] displayId=" + display + " userId=0\n"
                + " configuration={}\n  taskId=17: Natro bounds=[0,0][1920,720] userId=0 visible="
                + visible + " topActivity=ComponentInfo{" + component + "}\n";
    }
    @Test public void vacantRegionRejectsUnknownOwnersEvenIfStockOverlayHasPriority() {
        String hud=stack(2,true,"com.ecarx.hud/.HomeActivity")
                .replace("[0,0][1920,720]","[0,720][728,906]");
        assertTrue(InstrumentDisplayOwner.regionVacant(hud,2,PKG,1920,720));
        assertFalse(InstrumentDisplayOwner.regionVacant(hud.replace("[0,720]", "[0,719]"),2,PKG,1920,720));
        assertFalse(InstrumentDisplayOwner.regionVacant(stack(2,true,"other/.Home"),2,PKG,1920,720));
        assertFalse(InstrumentDisplayOwner.regionVacant(stack(2,true,OWN),2,PKG,1920,720));
        assertFalse(InstrumentDisplayOwner.regionVacant("Permission denied",2,PKG,1920,720));
    }

    @Test public void exactVisibleSecondaryActivityIsAcceptedWithoutDefaultDisplayFocus() {
        assertTrue(InstrumentDisplayOwner.owns(stack(0,true,"other/.Home")+stack(2,true,OWN),2,PKG));
        assertTrue(InstrumentDisplayOwner.owns(stack(2,true,OWN).replace("\n","\r\n"),2,PKG));
    }
    @Test public void hiddenWrongDisplayWrongActivityAndAmbiguityAreRejected() {
        for(String input:new String[]{"Permission denied", "", stack(3,true,OWN),stack(2,false,OWN),
                stack(2,true,PKG+"/.Settings"), stack(2,true,OWN)+stack(2,true,"other/.Home"),
                stack(2,true,OWN).replace("topActivity=", "unknown=")})
            assertFalse(input,InstrumentDisplayOwner.owns(input,2,PKG));
    }
    @Test public void hudAndLowerMenuStacksDoNotOwnInstrumentRegion() {
        String panel = stack(2,true,OWN);
        String hud = stack(2,true,"com.ecarx.hud/.HomeActivity")
                .replace("[0,0][1920,720]","[0,720][728,906]");
        String menu = stack(2,true,"com.ecarx.dimmenu/.MainActivity")
                .replace("[0,0][1920,720]","[728,720][1568,1032]");
        assertTrue(InstrumentDisplayOwner.owns(hud + panel + menu,2,PKG));
        assertTrue(InstrumentDisplayOwner.owns(menu + hud + panel,2,PKG));
        assertFalse("Even one pixel of overlap retains OEM priority",
                InstrumentDisplayOwner.owns(panel + hud.replace("[0,720]","[0,719]"),2,PKG));
        assertFalse("Unknown geometry never grants ownership",
                InstrumentDisplayOwner.owns(panel + hud.replace("bounds=","unknown="),2,PKG));
    }
    @Test public void stackTopRepeatedForBackgroundTasksUsesStackGeometry() {
        String panel = stack(2,true,OWN);
        String hud = stack(2,true,"com.ecarx.hud/.HomeActivity")
                .replace("[0,0][1920,720]","[0,720][728,906]");
        // AOSP StackInfo prints the same topActivity/visible fields on every task row.
        hud += "  taskId=18: old bounds=[0,0][1920,1080] userId=0 visible=true "
                + "topActivity=ComponentInfo{com.ecarx.hud/.HomeActivity}\n";
        assertTrue(InstrumentDisplayOwner.owns(panel + hud,2,PKG));
        assertFalse(InstrumentDisplayOwner.owns(panel + hud
                + "  taskId=19: missing visible=true\n",2,PKG));
        assertFalse(InstrumentDisplayOwner.owns(panel + panel,2,PKG));
    }
}
