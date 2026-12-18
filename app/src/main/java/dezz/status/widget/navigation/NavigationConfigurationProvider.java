/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import dezz.status.widget.Preferences;

/**
 * Synchronous, signature-checked fallback for the latest Navigator configuration.
 *
 * <p>The normal Messenger bridge continues to push live changes.  KX11 can delay or kill that
 * background connection while MapActivity is starting, so the patched Navigator also reads one
 * current snapshot here on every resume.  This prevents the floating controller from silently
 * falling back to its unlocked, all-controls-visible defaults.</p>
 */
public final class NavigationConfigurationProvider extends ContentProvider {
    private volatile Preferences launcherPreferences;

    // Only modify the outgoing copy. There is one owner of this setting, in driver HOME,
    // never a second value in the saved navigation document or in the Messenger cache.
    static String forNavigator(String raw, boolean enabled) {
        if (raw == null) raw = "";
        if (!enabled && !raw.contains("hideTopBarsOnHome")) return raw;
        try {
            org.json.JSONObject root = raw.trim().isEmpty()
                    ? new org.json.JSONObject() : new org.json.JSONObject(raw);
            org.json.JSONObject window = root.optJSONObject("mainFloatingWindow");
            if (window == null) {
                window = new org.json.JSONObject();
                root.put("mainFloatingWindow", window);
            }
            window.put("hideTopBarsOnHome", enabled);
            String result = root.toString();
            return result.length() <= NavigationHudEndpointService.MAX_CONFIGURATION_CHARS
                    ? result : raw;
        } catch (org.json.JSONException invalid) {
            return raw;
        }
    }

    @Override public boolean onCreate() {
        return true;
    }

    @Nullable
    @Override public Bundle call(@NonNull String method, @Nullable String argument,
                                 @Nullable Bundle extras) {
        Context context = getContext();
        if (context == null
                || !NavigationBridgeCallerVerifier.isTrustedNavigator(
                        context, Binder.getCallingUid())) {
            return new Bundle();
        }
        if ("alice_prepare_v1".equals(method)) {
            dezz.status.widget.launcher.NativeAliceCoordinator.prepare(context, argument, extras);
            return new Bundle();
        }
        if ("home_window_v1".equals(method)) {
            Bundle answer = new Bundle();
            if (extras == null) return answer;
            Preferences prefs = launcherPreferences;
            if (prefs == null) launcherPreferences = prefs = new Preferences(context);
            answer.putBoolean("hideTopBarsOnHome",
                    dezz.status.widget.StatusBarSurfaceContext.reportNavigatorFocus(
                            extras.getString("owner"), extras.getInt("mode", -2),
                            prefs.launcherHideTopBarsOnHome.get()));
            return answer;
        }
        if (!NavigationBridgeContract.CONFIGURATION_PROVIDER_METHOD.equals(method)) return new Bundle();
        Preferences prefs = new Preferences(context);
        String raw = prefs.navigationIntegrationConfigJson.get();
        Bundle result = new Bundle();
        if (raw != null && raw.length() <= NavigationHudEndpointService.MAX_CONFIGURATION_CHARS
                && raw.indexOf('\u0000') < 0) {
            result.putString(NavigationBridgeContract.KEY_CONFIGURATION_JSON,
                    forNavigator(raw, prefs.launcherHideTopBarsOnHome.get()));
        }
        return result;
    }

    @Nullable @Override public Cursor query(@NonNull Uri uri, @Nullable String[] projection,
                                             @Nullable String selection,
                                             @Nullable String[] selectionArgs,
                                             @Nullable String sortOrder) {
        return null;
    }

    @Nullable @Override public String getType(@NonNull Uri uri) {
        return null;
    }

    @Nullable @Override public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override public int delete(@NonNull Uri uri, @Nullable String selection,
                                @Nullable String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override public int update(@NonNull Uri uri, @Nullable ContentValues values,
                                @Nullable String selection,
                                @Nullable String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }
}
