/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import dezz.status.widget.backup.BackupMaintenance;
import dezz.status.widget.climate.ClimatePanelService;
import dezz.status.widget.instrument.InstrumentDisplayLauncher;
import dezz.status.widget.systemui.SystemStatusBarContentPolicy;

/**
 * Recovery lives in its own process. Other processes close their own Android components, drain
 * pending stores, acknowledge the transition, then discard their callbacks, windows and binders.
 * This includes features that have no service owner. No package force-stop or permission changes.
 */
public final class ServiceModeRuntime {
    private static final String TAG = "NatroServiceMode";
    static final String RECOVERY = ":service_mode";
    private static final String ACTION = ".SERVICE_MODE_TRANSITION";
    private static final String PERMISSION = ".permission.SERVICE_MODE_INTERNAL";
    private static final int ALREADY_READY = Activity.RESULT_FIRST_USER;
    private static final int PARTIAL = Activity.RESULT_FIRST_USER + 1;
    private static final Set<Activity> activities = Collections.newSetFromMap(new WeakHashMap<>());
    private static volatile boolean hidden;
    private static boolean recoveryProcess;
    private static boolean transitioning;

    private ServiceModeRuntime() {}
    public static boolean isHidden() { return hidden; }
    public static boolean isRecoveryProcess() { return recoveryProcess; }

    public static void attach(Application app) {
        recoveryProcess = (app.getPackageName() + RECOVERY).equals(Application.getProcessName());
        hidden = NatroSelfVisibility.recorded(app);
        if (recoveryProcess) return;
        app.registerActivityLifecycleCallbacks(new Windows());
        app.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (intent.getIntExtra("pid", -1) != Process.myPid()) return;
                boolean suspend = intent.getBooleanExtra("suspend", false);
                if (transitioning) return;
                if (!hidden && !suspend) { setResultCode(ALREADY_READY); return; }
                shutdown(app, goAsync(), suspend);
            }
        }, new IntentFilter(app.getPackageName() + ACTION), app.getPackageName() + PERMISSION,
                new Handler(Looper.getMainLooper()));
    }

    static void shutdown(Application app, BroadcastReceiver.PendingResult result, boolean release) {
        if (transitioning) { result.finish(); return; }
        transitioning = true;
        hidden = true;
        result.setResultData(Integer.toString(Process.myPid()));
        new Shutdown(app, result).begin(release);
    }

    static java.io.Closeable lock(Context context) throws IOException {
        if (!recoveryProcess || Looper.myLooper() == Looper.getMainLooper())
            throw new IOException("Операция требует фонового потока восстановления");
        return BackupMaintenance.lockForServiceMode(context);
    }

    /** Called with the self record still present, including when leaving service mode. */
    static void transition(Context context, boolean suspend) throws IOException {
        hidden = true;
        if (suspend) KeepAliveService.stop(context);
        ActivityManager manager = context.getSystemService(ActivityManager.class);
        if (manager == null) throw new IOException("Недоступен список процессов Natro");
        String pkg = context.getPackageName();
        List<String> failures = new ArrayList<>();
        for (ActivityManager.RunningAppProcessInfo p : processes(manager)) {
            if (!ordinaryProcess(pkg, p.uid, p.pid, p.processName)) continue;
            if (suspend && pkg.equals(p.processName)) continue; // primary is always addressed below
            try { requestShutdown(context, manager, p.pid, suspend); }
            catch (IOException | RuntimeException error) { failures.add(error.getMessage()); }
        }
        if (suspend) {
            // Explicit dispatch also repairs the journalled SystemUI and screen reservation
            // after a process death or a partially completed transition.
            try { requestShutdown(context, manager, -1, true); }
            catch (IOException | RuntimeException error) { failures.add(error.getMessage()); }
            NotificationManager notifications = context.getSystemService(NotificationManager.class);
            if (notifications != null) notifications.cancelAll();
            removeOldTasks(context, manager);
        }
        if (!failures.isEmpty()) throw new IOException(String.join(", ", failures));
    }

    static void resume(Context context) throws IOException {
        CountDownLatch reply = new CountDownLatch(1);
        int[] code = { Activity.RESULT_CANCELED };
        hidden = false;
        context.sendOrderedBroadcast(new Intent(context, ResumeReceiver.class), null, new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                code[0] = getResultCode();
                reply.countDown();
            }
        }, new Handler(Looper.getMainLooper()), Activity.RESULT_CANCELED, null, null);
        try {
            if (!reply.await(12, TimeUnit.SECONDS) || code[0] != Activity.RESULT_OK)
                throw new IOException("Возобновление Natro не подтверждено");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Возобновление Natro прервано", interrupted);
        }
    }

    static boolean ordinaryProcess(String pkg, int uid, int pid, String name) {
        return uid == Process.myUid() && pid != Process.myPid() && name != null
                && (pkg.equals(name) || name.startsWith(pkg + ":")) && !name.equals(pkg + RECOVERY);
    }

    private static List<ActivityManager.RunningAppProcessInfo> processes(ActivityManager manager)
            throws IOException {
        List<ActivityManager.RunningAppProcessInfo> running = manager.getRunningAppProcesses();
        if (running == null) throw new IOException("Не удалось проверить процессы Natro");
        return running;
    }

    private static boolean live(ActivityManager manager, int pid) throws IOException {
        for (ActivityManager.RunningAppProcessInfo p : processes(manager))
            if (p.pid == pid && p.uid == Process.myUid()) return true;
        return false;
    }

    private static void requestShutdown(Context context, ActivityManager manager, int pid,
            boolean suspend) throws IOException {
        String pkg = context.getPackageName();
        CountDownLatch reply = new CountDownLatch(1);
        int[] code = { Activity.RESULT_CANCELED };
        int[] target = {pid};
        Intent request = pid < 0 ? new Intent(context, ResumeReceiver.class)
                : new Intent(pkg + ACTION).setPackage(pkg);
        request.putExtra("pid", pid).putExtra("suspend", suspend);
        context.sendOrderedBroadcast(request, pkg + PERMISSION, new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                code[0] = getResultCode();
                if (pid < 0 && getResultData() != null) {
                    try { target[0] = Integer.parseInt(getResultData()); }
                    catch (NumberFormatException invalid) { code[0] = Activity.RESULT_CANCELED; }
                }
                reply.countDown();
            }
        }, new Handler(Looper.getMainLooper()), Activity.RESULT_CANCELED, null, null);
        try {
            if (!reply.await(22, TimeUnit.SECONDS)) throw new IOException("Нет ответа от процесса Natro");
            if (code[0] == ALREADY_READY) return;
            if (target[0] < 0) throw new IOException("Нет ответа основной службы Natro");
            long deadline = SystemClock.uptimeMillis() + 2500;
            while (live(manager, target[0]) && SystemClock.uptimeMillis() < deadline) Thread.sleep(35);
            if (live(manager, target[0])) throw new IOException("Остановка процесса Natro не подтверждена");
            if (code[0] == PARTIAL) throw new IOException("Возврат штатного интерфейса не подтверждён");
            if (code[0] != Activity.RESULT_OK) throw new IOException("Нет подтверждения сохранения настроек Natro");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Операция прервана", interrupted);
        }
    }

    private static void removeOldTasks(Context context, ActivityManager manager) {
        for (ActivityManager.AppTask task : manager.getAppTasks()) {
            try {
                ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                if (info == null || info.baseIntent == null) continue;
                ComponentName base = info.baseIntent.getComponent();
                if (base != null && context.getPackageName().equals(base.getPackageName())
                        && !MainActivity.class.getName().equals(base.getClassName()))
                    task.finishAndRemoveTask();
            } catch (IllegalArgumentException gone) { /* Removed by the owning activity. */ }
        }
    }

    private static final class Windows implements Application.ActivityLifecycleCallbacks {
        @Override public void onActivityCreated(Activity a, Bundle state) {
            activities.add(a);
            if (hidden && !(a instanceof ServiceModeComponentFactory.ClosedActivity)) a.finish();
        }
        @Override public void onActivityDestroyed(Activity a) { activities.remove(a); }
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivityStopped(Activity a) {}
        @Override public void onActivityResumed(Activity a) { if (hidden) a.finish(); }
        @Override public void onActivityPaused(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
    }

    private static final class Shutdown {
        final Application app;
        final BroadcastReceiver.PendingResult result;
        final Handler main = new Handler(Looper.getMainLooper());
        boolean ok = true;
        boolean finished;
        int pending = 1;
        Shutdown(Application app, BroadcastReceiver.PendingResult result) {
            this.app = app;
            this.result = result;
        }

        void begin(boolean release) {
            main.postDelayed(() -> finish(false), 14_000);
            if ((app.getPackageName() + ":renewal").equals(Application.getProcessName()))
                await(ru.natro.renewallab.AutoService::suspendForServiceMode);
            if (BackupMaintenance.isMaintenanceProcess())
                dezz.status.widget.backup.HelperBackupInbox.clearPending();
            if (release && app.getPackageName().equals(Application.getProcessName())) {
                await(done -> dezz.status.widget.transfer.LanTransferService.suspendForServiceMode(app, done));
                await(done -> InstrumentDisplayLauncher.suspendForServiceMode(app, done));
                await(done -> SystemStatusBarContentPolicy.suspendForServiceMode(app, done));
                await(done -> ClimatePanelService.suspendForServiceMode(app, done));
            }
            for (Activity a : new ArrayList<>(activities)) {
                try { if (!a.isFinishing() && !a.isDestroyed()) a.finish(); }
                catch (RuntimeException error) { failed(error); }
            }
            try {
                String pkg = app.getPackageName();
                ServiceInfo[] services = app.getPackageManager().getPackageInfo(pkg,
                        PackageManager.GET_SERVICES | PackageManager.MATCH_DISABLED_COMPONENTS
                        | PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE).services;
                if (services != null) for (ServiceInfo service : services) {
                    if (!Application.getProcessName().equals(service.processName)) continue;
                    try { app.stopService(new Intent().setClassName(pkg, service.name)); }
                    catch (RuntimeException error) { failed(error); }
                }
            } catch (Exception error) { failed(error); }
            // Give onDestroy work already posted to the main queue a turn before draining stores.
            main.post(() -> complete(true));
        }

        private void failed(Exception error) {
            ok = false;
            Log.w(TAG, "Incomplete release of an application surface", error);
        }

        private void await(Consumer<Consumer<Boolean>> action) {
            pending++;
            try { action.accept(success -> main.post(() -> complete(success))); }
            catch (RuntimeException error) { failed(error); complete(false); }
        }

        private void complete(boolean success) {
            ok &= success;
            if (--pending == 0) finish(ok);
        }

        private void finish(boolean success) {
            if (finished) return;
            finished = true;
            new Thread(() -> {
                try {
                    BackupMaintenance.exitAfterFlush(app, () -> {
                        result.setResultCode(success ? Activity.RESULT_OK : PARTIAL);
                        result.finish();
                    });
                } catch (Exception failure) {
                    Log.w(TAG, "Pending settings could not be saved", failure);
                    main.post(() -> transitioning = false);
                    result.setResultCode(Activity.RESULT_CANCELED);
                    result.finish();
                }
            }, "natro-service-drain").start();
        }
    }
}
