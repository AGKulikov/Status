/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Activity;
import android.app.Application;
import android.content.ContentProvider;
import android.content.Intent;
import androidx.core.app.CoreComponentFactory;

/** Diagnostics surround the original factory; component construction/compat wrappers stay native. */
public final class NavigatorDiagnosticComponentFactory extends CoreComponentFactory {
    @Override public Application instantiateApplication(ClassLoader loader, String name)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        mark("application_enter", name);
        boolean returned = false;
        try {
            Application result = super.instantiateApplication(loader, name);
            returned = true;
            return result;
        } finally { mark(returned ? "application_constructed" : "application_failed", name); }
    }

    @Override public ContentProvider instantiateProvider(ClassLoader loader, String name)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        mark("provider_enter", name);
        boolean returned = false;
        try {
            ContentProvider result = super.instantiateProvider(loader, name);
            returned = true;
            return result;
        } finally { mark(returned ? "provider_constructed" : "provider_failed", name); }
    }

    @Override public Activity instantiateActivity(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        mark("activity_enter", name);
        boolean returned = false;
        try {
            Activity result = super.instantiateActivity(loader, name, intent);
            returned = true;
            return result;
        } finally { mark(returned ? "activity_constructed" : "activity_failed", name); }
    }

    // This guard also catches diagnostic class initialization/linkage failures. Never catch or
    // replace exceptions from super. Receiver and Service intentionally inherit the original ABI.
    private static void mark(String phase, String component) {
        try { NavigatorStartupDiagnostics.mark(phase, component); } catch (Throwable ignored) { }
    }
}
