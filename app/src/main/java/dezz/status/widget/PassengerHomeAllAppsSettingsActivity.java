/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

/** The passenger HOME has its own launcher profile, separate from the passenger side panel. */
public final class PassengerHomeAllAppsSettingsActivity extends AllAppsSettingsActivity {
    @Override protected boolean passengerHome() { return true; }
}
