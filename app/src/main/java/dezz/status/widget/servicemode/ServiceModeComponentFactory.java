/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import android.app.Activity;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;

import androidx.core.app.CoreComponentFactory;

import dezz.status.widget.SettingsHubActivity;

/**
 * One default for all Android entry points, including merged library and flavor components.
 * Do not invoke constructors, static initializers or AndroidX wrappers of suspended features.
 * The OS still expects an instance for sticky restarts, bindings, providers and queued intents.
 */
public final class ServiceModeComponentFactory extends CoreComponentFactory {
    static boolean recoveryActivity(String name) {
        return MainActivity.class.getName().equals(name) || AboutActivity.class.getName().equals(name)
                || SettingsHubActivity.class.getName().equals(name);
    }

    @Override public Activity instantiateActivity(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (ServiceModeRuntime.isHidden() && !MainActivity.class.getName().equals(name)
                && !AboutActivity.class.getName().equals(name)) {
            return new ClosedActivity(SettingsHubActivity.class.getName().equals(name));
        }
        return super.instantiateActivity(loader, name, intent);
    }

    @Override public Service instantiateService(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (ServiceModeRuntime.isHidden()) return new ClosedService();
        return super.instantiateService(loader, name, intent);
    }

    @Override public BroadcastReceiver instantiateReceiver(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (ServiceModeRuntime.isHidden() && !DialerCodeReceiver.class.getName().equals(name)
                && !ResumeReceiver.class.getName().equals(name)
                && !BootReceiver.class.getName().equals(name)) return new ClosedReceiver();
        return super.instantiateReceiver(loader, name, intent);
    }

    @Override public ContentProvider instantiateProvider(ClassLoader loader, String name)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (ServiceModeRuntime.isHidden()) return new ClosedProvider();
        return super.instantiateProvider(loader, name);
    }

    static final class ClosedActivity extends Activity {
        private final boolean recovery;
        ClosedActivity(boolean recovery) { this.recovery = recovery; }
        @Override protected void onCreate(Bundle state) {
            super.onCreate(null);
            if (recovery) startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        }
    }

    static final class ClosedService extends Service {
        @Override public IBinder onBind(Intent intent) { return null; }
        @Override public int onStartCommand(Intent intent, int flags, int startId) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
    }

    static final class ClosedReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) { }
    }

    static final class ClosedProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public Cursor query(Uri uri, String[] projection, String selection,
                String[] args, String order) { return null; }
        @Override public String getType(Uri uri) { return null; }
        @Override public Uri insert(Uri uri, ContentValues values) { return null; }
        @Override public int delete(Uri uri, String where, String[] args) { return 0; }
        @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
    }
}
