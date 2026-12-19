/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.widget.Toast;

import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.settings.SettingsEditSession;

/** In-task editing surface. Never a HOME entry point, never an independent writer. */
public final class LauncherLayoutEditorActivity extends LauncherSurfaceActivity {
    @Override protected boolean acceptSurface() {
        if (LauncherHomeSurface.requestsAnyHomeEditor(getIntent())
                && SettingsEditSession.hasOpenParent(getIntent(), getLastCustomNonConfigurationInstance())) {
            return true;
        }
        // After process death the old Intent may survive its in-memory transaction.
        // Never turn this orphan into a standalone editor that could save on its own.
        DiagnosticJournal.infoAsync("settings-layout", "event=entry_rejected parent=missing");
        Toast.makeText(this, "Откройте раскладку заново из настроек рабочего стола.",
                Toast.LENGTH_LONG).show();
        return false;
    }
}
