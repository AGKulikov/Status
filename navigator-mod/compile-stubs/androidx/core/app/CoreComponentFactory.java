/* SPDX-License-Identifier: GPL-3.0-or-later */
package androidx.core.app;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.app.Application;
import android.content.ContentProvider;
import android.content.Intent;

/**
 * Hand-authored compile-only ABI declarations, NOT an implementation or APK payload.
 * The signed Navigator baseline supplies the actual AndroidX class, including CompatWrapped.
 * Redeclaring the overridden signatures ensures javac targets that exact superclass ABI.
 */
public class CoreComponentFactory extends AppComponentFactory {
    @Override public Application instantiateApplication(ClassLoader loader, String name)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        throw new UnsupportedOperationException("compile-only ABI");
    }
    @Override public ContentProvider instantiateProvider(ClassLoader loader, String name)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        throw new UnsupportedOperationException("compile-only ABI");
    }
    @Override public Activity instantiateActivity(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        throw new UnsupportedOperationException("compile-only ABI");
    }
}
