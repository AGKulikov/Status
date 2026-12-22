/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.app.ActivityManager;
import android.app.Application;
import android.content.*;
import android.os.*;
import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Explicit, same-UID maintenance session. No application writer may run during file replacement. */
public final class BackupMaintenance implements AutoCloseable {
    private static final String ACTION = "ru.natro.statuswidget.BACKUP_FREEZE";
    private static volatile boolean restoredSession;
    private final Context context;
    private final RandomAccessFile lockFile;
    private final FileChannel channel;
    private final FileLock lock;
    private boolean closed;
    private Closeable operation;
    private static final java.util.concurrent.atomic.AtomicBoolean reserved = new java.util.concurrent.atomic.AtomicBoolean();

    private BackupMaintenance(Context context, RandomAccessFile lockFile, FileLock lock) {
        this.context=context.getApplicationContext();this.lockFile=lockFile;this.channel=lockFile.getChannel();this.lock=lock;
    }
    public static boolean isMaintenanceProcess() {
        String name=Application.getProcessName();return name!=null&&name.endsWith(":backup");
    }
    public static File control(Context context) {
        return new File(context.createDeviceProtectedStorageContext().getNoBackupFilesDir(),"natro-backup");
    }
    public static boolean suppressAutomaticPlayback() { return restoredSession; }

    /** Called before preferences, receivers, controllers and services initialize in each process. */
    public static boolean prepareApplication(Context context) {
        if(isMaintenanceProcess())return false;
        File control=control(context), lease=new File(control,"lease.json");
        try {
            BackupFiles.directory(control);
            try(RandomAccessFile file=new RandomAccessFile(new File(control,"maintenance.lock"),"rw")) {
                FileLock test;
                try {test=file.getChannel().tryLock();}catch(OverlappingFileLockException busy){test=null;}
                if(test==null) {android.os.Process.killProcess(android.os.Process.myPid());return false;}
                try {
                    dezz.status.widget.settings.SettingsApplyJournal.recover(context);
                    File journal=new File(control,"restore/journal.json");
                    if(journal.isFile())new BackupStorage(context).transaction().recover();
                    if(lease.exists())BackupFiles.delete(lease);
                    File restored=new File(control,"restored-session");
                    if(restored.isFile()) {
                        restoredSession=true;
                        // Kept until the next explicit maintenance session acknowledges the restore.
                        // Both main and HUD must see the marker; one process must not consume it for the other.
                    }
                } finally {test.release();}
            }
            registerFreezeReceiver(context);
            return true;
        } catch(Exception failure) {
            // A damaged transaction cannot fall through to services reading a mixed generation.
            Intent recovery=new Intent(context,dezz.status.widget.FullBackupActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("recovery",true);
            context.startActivity(recovery);
            android.os.Process.killProcess(android.os.Process.myPid());return false;
        }
    }

    /**
     * Serialize live capture, Navigator IPC and manual maintenance across processes.
     * Do not use maintenance.lock here: an ordinary app launch treats that lock as a
     * file replacement in progress and exits. Reserve in-process before opening the
     * descriptor: closing a second descriptor can release a process' native lock.
     */
    static Closeable reserveOperation(Context context) throws IOException {
        File root = control(context);
        BackupFiles.directory(root);
        if (!reserved.compareAndSet(false, true)) throw new IOException("Копирование уже выполняется");
        RandomAccessFile file = null;
        try {
            file = new RandomAccessFile(new File(root, "operation.lock"), "rw");
            FileLock lock = file.getChannel().tryLock();
            if (lock == null) throw new IOException("Другая операция с копией ещё выполняется");
            RandomAccessFile owner = file;
            return new Closeable() {
                private boolean released;
                @Override public synchronized void close() throws IOException {
                    if (released) return;
                    released = true;
                    try { lock.release(); }
                    finally { try { owner.close(); } finally { reserved.set(false); } }
                }
            };
        } catch (IOException | RuntimeException failure) {
            try { if (file != null) file.close(); } finally { reserved.set(false); }
            throw failure;
        }
    }

    /**
     * For a short, worker-thread settings snapshot only. Closing verifies that
     * the writer fence covered the whole copy; propagate close errors and discard
     * the snapshot. Never hold this across encryption, Binder or a network call.
     */
    public static AutoCloseable freezeForSnapshot(Context context) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper() || isMaintenanceProcess())
            throw new IOException("Live backup requires an application worker");
        return SnapshotBarrier.start(context.getApplicationContext(), 1800);
    }

    static void checkSnapshotState(Context context) throws IOException {
        File root = control(context);
        if (new File(root, "restore/journal.json").exists() || new File(root, "settings-apply-v1.json").exists())
            throw new IOException("Требуется завершить восстановление настроек");
    }

    /** Also installed in the recovery process, which must never initialize ordinary features. */
    public static void registerFreezeReceiver(Context context) {
        File lease=new File(control(context),"lease.json");
        BroadcastReceiver freeze=new BroadcastReceiver() {
            @Override public void onReceive(Context receiverContext,Intent intent) {
                if(intent.getIntExtra("pid",-1)!=android.os.Process.myPid())return;
                PendingResult result=goAsync();
                new Thread(()->{
                    try {
                        JSONObject leaseState=new JSONObject(new String(BackupFiles.read(lease,4096),StandardCharsets.UTF_8));
                        if(!leaseState.getString("token").equals(intent.getStringExtra("token")))throw new IOException("Invalid maintenance token");
                        exitAfterFlush(receiverContext, () -> {
                            result.setResultCode(android.app.Activity.RESULT_OK);result.finish();
                        });
                    } catch(Exception error) {result.setResultCode(android.app.Activity.RESULT_CANCELED);result.finish();}
                },"backup-flush").start();
            }
        };
        String permission=context.getPackageName()+".permission.BACKUP_INTERNAL";
        context.registerReceiver(freeze,new IntentFilter(ACTION),permission,new Handler(Looper.getMainLooper()));
    }

    /** Same write barriers for a backup and for a user-requested runtime suspension. */
    public static void exitAfterFlush(Context context, Runnable acknowledge) throws Exception {
        try(AutoCloseable phone=dezz.status.widget.phone.AncsCatalogWrites.freezeForBackup();
            dezz.status.widget.sprut.SprutHubCatalogStore.BackupFreeze sprut=dezz.status.widget.sprut.SprutHubCatalogStore.freezeForBackup();
            AutoCloseable runtime=dezz.status.widget.media.RuntimePreferenceWriter.freezeForBackup()){
            dezz.status.widget.RuntimeSnapshotPreferences.flushForBackup();
            try(AutoCloseable writes=BackupPreferences.freezeAndFlush()){
                flushPreferences(context);
                sprut.sealForProcessExit();
                acknowledge.run();
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        }
    }

    /** Hold the same lock across both the journal mutation and shutdown of existing writers.
     * Release before waking the ordinary app, which takes this lock in prepareApplication. */
    public static Closeable lockForServiceMode(Context context) throws IOException {
        // Same acquisition order as begin(). Never close a second descriptor
        // to a native lock that the current process might already own.
        Closeable operation = reserveOperation(context);
        try {
            Closeable maintenance = lockForTransition(context);
            return () -> {
                try { maintenance.close(); }
                finally { operation.close(); }
            };
        } catch (IOException | RuntimeException | Error failure) {
            operation.close();
            throw failure;
        }
    }

    private static Closeable lockForTransition(Context context) throws IOException {
        File root=control(context);
        BackupFiles.directory(root);
        RandomAccessFile file=new RandomAccessFile(new File(root,"maintenance.lock"),"rw");
        try {
            FileLock lock=file.getChannel().tryLock();
            if(lock!=null) return file; // Closing this channel releases its lock.
        } catch (OverlappingFileLockException busy) {
            // Another thread already holds the same maintenance lease.
        } catch (IOException failure) { file.close();throw failure; }
        file.close();
        throw new IOException("Идёт работа с резервной копией. Повторите после её завершения.");
    }

    public static BackupMaintenance begin(Context context) throws Exception {
        if(!isMaintenanceProcess())throw new IOException("Backup requires the maintenance process");
        Closeable operation = reserveOperation(context);
        try {
            BackupMaintenance session = beginExclusive(context);
            session.operation = operation;
            return session;
        } catch (Exception | Error failure) {
            operation.close();
            throw failure;
        }
    }

    private static BackupMaintenance beginExclusive(Context context) throws Exception {
        File root=control(context);BackupFiles.directory(root);
        RandomAccessFile file=new RandomAccessFile(new File(root,"maintenance.lock"),"rw");
        FileLock lock;
        try {lock=file.getChannel().tryLock();}catch(Exception busy){file.close();throw busy;}
        if(lock==null){file.close();throw new IOException("Другая операция с копией ещё выполняется");}
        BackupMaintenance session=new BackupMaintenance(context,file,lock);
        try {
            String token=UUID.randomUUID().toString();
            BackupFiles.atomicWrite(new File(root,"lease.json"),new JSONObject().put("token",token)
                    .put("pid",android.os.Process.myPid()).toString().getBytes(StandardCharsets.UTF_8));
            ActivityManager manager=context.getSystemService(ActivityManager.class);
            if(manager==null)throw new IOException("Cannot inspect application processes");
            List<ActivityManager.RunningAppProcessInfo> running=manager.getRunningAppProcesses();
            if(running==null)throw new IOException("Cannot inspect application processes");
            for(ActivityManager.RunningAppProcessInfo process:running) {
                if(process.uid!=android.os.Process.myUid()||process.pid==android.os.Process.myPid())continue;
                if(process.processName==null)throw new IOException("Unknown application process");
                if(!process.processName.equals(context.getPackageName())
                        &&!process.processName.startsWith(context.getPackageName()+":"))continue;
                CountDownLatch acknowledged=new CountDownLatch(1);int[] result={android.app.Activity.RESULT_CANCELED};
                Intent request=new Intent(ACTION).setPackage(context.getPackageName())
                        .putExtra("pid",process.pid).putExtra("token",token);
                context.sendOrderedBroadcast(request,context.getPackageName()+".permission.BACKUP_INTERNAL",new BroadcastReceiver(){
                    @Override public void onReceive(Context c,Intent i){result[0]=getResultCode();acknowledged.countDown();}
                },new Handler(Looper.getMainLooper()),android.app.Activity.RESULT_CANCELED,null,null);
                if(!acknowledged.await(20,TimeUnit.SECONDS)||result[0]!=android.app.Activity.RESULT_OK)
                    throw new IOException("Не удалось завершить сохранение настроек в процессе приложения");
                long deadline=SystemClock.uptimeMillis()+3000;
                while(processExists(manager,process.pid)&&SystemClock.uptimeMillis()<deadline)Thread.sleep(20);
                if(processExists(manager,process.pid))throw new IOException("Application writer is still running");
            }
            dezz.status.widget.settings.SettingsApplyJournal.recover(context);
            return session;
        } catch(Exception failure){session.close();throw failure;}
    }

    private static boolean processExists(ActivityManager manager,int pid) {
        List<ActivityManager.RunningAppProcessInfo> values=manager.getRunningAppProcesses();
        if(values==null)return true;
        for(ActivityManager.RunningAppProcessInfo process:values)if(process.pid==pid)return true;
        return false;
    }

    private static void flushPreferences(Context context)throws IOException {
        for(Context storage:new Context[]{context.getApplicationContext(),context.createDeviceProtectedStorageContext()}) {
            File directory=new File(storage.getDataDir(),"shared_prefs");File[] files=directory.listFiles();
            if(files==null){if(directory.exists())throw new IOException("Cannot read preferences");continue;}
            Set<String> names=new HashSet<>();
            for(File file:files){String name=file.getName();if(name.endsWith(".xml.bak"))name=name.substring(0,name.length()-4);
                if(name.endsWith(".xml"))names.add(name.substring(0,name.length()-4));}
            for(String name:names) {
                // commit waits for earlier apply writes of this actual framework store.
                if(!storage.getSharedPreferences(name,Context.MODE_PRIVATE).edit().commit())
                    throw new IOException("Preference flush failed");
            }
        }
    }

    public static void markRestored(Context context)throws IOException {
        File reviewed=new File(control(context),"reviewed-system-operations");BackupFiles.removeTree(reviewed);
        BackupFiles.atomicWrite(new File(control(context),"restored-system-operations"),new byte[]{1});
        BackupFiles.atomicWrite(new File(control(context),"restored-session"),new byte[]{1});
        restoredSession=true;
    }
    /** Archived route flags are desired settings, not permission to replay a native patch. */
    public static boolean systemOperationNeedsReview(Context context,String operation){
        if(!operation.matches("[A-Z_]{1,40}"))throw new IllegalArgumentException("Unknown system operation");
        File root=control(context);
        return new File(root,"restored-system-operations").isFile()
                &&!new File(root,"reviewed-system-operations/"+operation).isFile();
    }
    public static void systemOperationVerified(Context context,String operation){
        if(!systemOperationNeedsReview(context,operation))return;
        try{BackupFiles.atomicWrite(new File(control(context),"reviewed-system-operations/"+operation),new byte[]{1});}
        catch(IOException unavailable){android.util.Log.e("BackupMaintenance","System operation needs review again on next start",unavailable);}
    }
    public static void acknowledgePlayback(Context context)throws IOException {
        BackupFiles.delete(new File(control(context),"restored-session"));restoredSession=false;
    }
    @Override public void close()throws IOException {
        if(closed)return;closed=true;
        // Unfinished restore keeps its durable journal. The next startup recovers it before runtime.
        try {
            BackupTransaction transaction=new BackupStorage(context).transaction();
            if(transaction.hasUnfinishedRestore())transaction.recover();
            BackupFiles.delete(new File(control(context),"lease.json"));
        }catch(Exception failure){throw new IOException("Recovery must finish before application startup",failure);}
        finally {
            try { try { lock.release(); } finally { channel.close(); lockFile.close(); } }
            finally { if (operation != null) operation.close(); }
        }
    }
}
