/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.os.Looper;

/** Fixed no-argument ABI for pinned native method wrappers. Never changes their return/throw. */
public final class NavigatorStartupHooks {
    private NavigatorStartupHooks() { }
    public static void applicationEnter() { phase(0, 0); }
    public static void applicationReturn() { phase(0, 1); }
    public static void applicationThrow() { phase(0, 2); }
    public static void runtimeEnter() { phase(1, 0); }
    public static void runtimeReturn() { phase(1, 1); }
    public static void runtimeThrow() { phase(1, 2); }
    public static void mapEnter() { phase(2, 0); }
    public static void mapReturn() { phase(2, 1); }
    public static void mapThrow() { phase(2, 2); }
    private static void phase(int slot, int event) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper())
                NavigatorStartupDiagnostics.span(slot, event);
        } catch (Throwable ignored) { }
    }
}
