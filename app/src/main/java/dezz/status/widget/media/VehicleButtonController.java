/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.media;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.CausalDiagnostics;
import dezz.status.widget.shell.PrivilegedShell;

/** One owner for live InputImpl events. Independent of the optional diagnostic recorder. */
public final class VehicleButtonController implements ButtonGestureEngine.Bindings {
    private static VehicleButtonController instance;
    public static synchronized VehicleButtonController get(Context context) {
        if (instance == null) instance = new VehicleButtonController(context.getApplicationContext());
        return instance;
    }
    private final Context context;
    private final Handler main, input;
    private final ThreadPoolExecutor actions = new ThreadPoolExecutor(0, 1, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(24), r -> new Thread(r, "natro-button-actions"));
    private final ButtonGestureEngine engine;
    private final MediaGestureGate mediaGestures;
    private SharedPreferences storage;
    private volatile Map<String, ?> values = Collections.emptyMap();
    private volatile boolean ready, driveMenu;
    private final java.util.concurrent.atomic.AtomicInteger pendingInputs = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicLong inputEpoch = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicBoolean inputResetPending = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile String status = "Загрузка настроек…";
    private volatile long generation, logGeneration;
    private volatile Process logProcess;
    private volatile boolean listening, permissionPending;
    private final java.util.concurrent.atomic.AtomicLong inputSequence = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicLong discardedInputs = new java.util.concurrent.atomic.AtomicLong();
    private volatile long lastInputAt;
    private String currentInput = "none";
    private final Map<String, String> gestureInputs = new HashMap<>();
    private int permissionAttempts;
    private final java.util.Set<VehicleButton> patching = java.util.EnumSet.noneOf(VehicleButton.class);
    private final java.util.Map<VehicleButton, Boolean> verifiedDefault = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<VehicleButton, String> defaultDetails = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile ButtonActionExecutor executor;
    private final BroadcastReceiver driveReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ignored, Intent intent) {
            driveMenu = intent != null && intent.getBooleanExtra("is_showing", false);
        }
    };
    private VehicleButtonController(Context context) {
        this.context = context;
        main = new Handler(context.getMainLooper());
        HandlerThread thread = new HandlerThread("natro-button-input"); thread.start();
        input = new Handler(thread.getLooper());
        ButtonGestureEngine.Scheduler scheduler = new ButtonGestureEngine.Scheduler() {
            @Override public Object after(long ms, Runnable r) {
                long epoch = inputEpoch.get();
                String inputId = currentInput;
                Runnable guarded = () -> {
                    String previous = currentInput; currentInput = inputId;
                    try { if (epoch == inputEpoch.get()) r.run(); else inputDrop("timer_epoch_changed", -1, inputId); }
                    finally { currentInput = previous; }
                };
                input.postDelayed(guarded, ms); return guarded;
            }
            @Override public void cancel(Object token) { input.removeCallbacks((Runnable) token); }
        };
        mediaGestures = new MediaGestureGate(scheduler, new MediaGestureGate.Output() {
            @Override public void confirmed(String group, String gesture) {
                if (!mediaGesturesEnabled() || !mediaConfigured(group)) return;
                dispatchBinding(group, gesture);
            }
            @Override public void diagnostic(String group, String outcome) {
                if ("overflow_reset".equals(outcome)) resetInputState();
                DiagnosticJournal.infoAsync("media-gestures", "group=" + group + ", outcome=" + outcome);
            }
        });
        engine = new ButtonGestureEngine(scheduler, this, new ButtonGestureEngine.Output() {
            @Override public void diagnostic(int code, String gesture, String outcome) {
                DiagnosticJournal.infoAsync("vehicle-buttons", "input=" + currentInput + ", code=" + code
                        + ", gesture=" + gesture + ", outcome=" + outcome + ", epoch=" + inputEpoch.get());
                if (VehicleButton.fromCode(code) == VehicleButton.MEDIA
                        && ("no_assignment".equals(outcome) || "disabled".equals(outcome))) mediaGestures.discard(code);
            }
            @Override public void action(String group, String gesture) {
                if (VehicleButton.mediaCode(group) != 0) mediaGestures.recognized(group, gesture);
                else dispatchBinding(group, gesture);
            }
            @Override public void stockSrc() {
                submit(() -> context.sendBroadcast(new Intent("ecarx.intent.action.ECARX_KEY_RSRC_EVENT")
                        .setFlags(0x11000000).addCategory(Intent.CATEGORY_DEFAULT)
                        .putExtra("ecarx.extra.ECARX_KEY_EVENT_TYPE", 210004)), "src:stock");
            }
            @Override public void volume(int direction) {
                int steps = integer("volume_steps", 1);
                submit(() -> {
                    AudioManager audio = context.getSystemService(AudioManager.class);
                    if (audio != null) for (int i = 0; i < steps; i++) audio.adjustVolume(direction, 1);
                }, "dm:volume");
            }
            @Override public void driveMenu(int direction) {
                if (DriveSelectorController.isShowing()) {
                    DriveSelectorController.request(context, direction < 0 ? -1 : 1);
                    return;
                }
                submit(() -> context.sendBroadcast(new Intent("dezz.monjaro.drive_modes."
                        + (direction < 0 ? "PREV_1" : "NEXT_1")).addFlags(0x01000020)), "dm:menu");
            }
            @Override public void starHeld() { submit(() -> actionExecutor().starHeld(), "star:10s"); }
        });
        input.post(new Runnable() {
            @Override public void run() {
                if (DiagnosticJournal.isEnabled()) {
                    Process process = logProcess;
                    DiagnosticJournal.infoAsync("vehicle-buttons-health", "ready=" + ready + ", needed=" + needed()
                            + ", va_enabled=" + enabled(VehicleButton.VA) + ", listening=" + listening
                            + ", process_alive=" + (process != null && process.isAlive())
                            + ", read_logs=" + (context.checkSelfPermission("android.permission.READ_LOGS") == PackageManager.PERMISSION_GRANTED)
                            + ", permission_pending=" + permissionPending + ", generation=" + generation
                            + ", log_owner=" + logGeneration + ", epoch=" + inputEpoch.get()
                            + ", input_pending=" + pendingInputs.get() + ", actions_pending=" + actions.getQueue().size()
                            + ", actions_active=" + actions.getActiveCount() + ", discarded=" + discardedInputs.get()
                            + ", last_input_age_ms=" + (lastInputAt == 0 ? -1 : SystemClock.uptimeMillis() - lastInputAt)
                            + ", native_va_route_verified=" + verifiedDefault.containsKey(VehicleButton.VA));
                }
                input.postDelayed(this, 15000);
            }
        });
        input.post(() -> {
            storage = dezz.status.widget.backup.BackupPreferences.open(context.createDeviceProtectedStorageContext(),"vehicle_buttons", Context.MODE_PRIVATE);
            values = new HashMap<>(storage.getAll()); ready = true;
            IntentFilter filter = new IntentFilter("dezz.monjaro.drive_modes.ISSHOWING");
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(driveReceiver, filter,
                    null, input, Context.RECEIVER_EXPORTED);
            else context.registerReceiver(driveReceiver, filter, null, input);
            status = "Настройки загружены";
            reconcile();
            if (needed() || bool("temperature.visible") || bool("drive.restore")) submit(() -> actionExecutor(), null);
            if (bool(VehicleButton.STAR.key + ".disable_default")
                    &&!dezz.status.widget.backup.BackupMaintenance.systemOperationNeedsReview(context,VehicleButton.STAR.name())) setDisableDefault(VehicleButton.STAR, true, null);
        });
    }
    private ButtonActionExecutor actionExecutor() {
        if (executor == null) executor = new ButtonActionExecutor(context, this);
        return executor;
    }
    private void dispatchBinding(String group, String gesture) {
        ButtonBinding binding = binding(group, gesture);
        if (binding.action == ButtonAction.MEDIA_DEFAULT) {
            int code = VehicleButton.mediaCode(group);
            long owner = generation, epoch = inputEpoch.get();
            if (code != 0) MediaButtonController.get(context).dispatchGestureDefault(code,
                    () -> owner == generation && epoch == inputEpoch.get() && mediaGesturesEnabled() && mediaConfigured(group));
        } else submit(() -> {
            if (VehicleButton.mediaCode(group) == 0 || (mediaGesturesEnabled() && mediaConfigured(group)))
                actionExecutor().execute(binding);
        }, group + ":" + gesture + ":" + binding.action.id);
    }
    private void resetInputState() { engine.reset(); mediaGestures.reset(); gestureInputs.clear(); }
    private boolean mediaGesturesEnabled() {
        MediaButtonController media = MediaButtonController.get(context);
        return ready && media.isEnabled() && media.isDisableDefault();
    }
    public boolean mediaConfigured(String group) {
        if (VehicleButton.mediaCode(group) == 0) return false;
        for (String gesture : new String[]{"1", "2", "3", "long"})
            if (actionId(group, gesture) != VehicleButton.defaultAction(group, gesture)) return true;
        return false;
    }
    /** Settings/route changes invalidate physical edges, qualification and delayed gestures. */
    void mediaRouteChanged() {
        input.post(() -> { generation++; inputEpoch.incrementAndGet(); resetInputState(); reconcile(); });
    }
    /** Reserve only configured keys on the isolated NEDIA route. Unassigned keys pass through. */
    boolean consumeMediaEvent(int code, int action, long eventUptime) {
        int physicalCode = VehicleButton.mediaPhysicalCode(code);
        String group = VehicleButton.bindingGroup(physicalCode);
        if (!mediaGesturesEnabled() || !mediaConfigured(group)) return false;
        long epoch = inputEpoch.get(), owner = generation;
        if (action == 0) {
            if (pendingInputs.incrementAndGet() > 64) {
                pendingInputs.decrementAndGet(); invalidateInput(); return true;
            }
            boolean posted = input.post(() -> {
                pendingInputs.decrementAndGet();
                if (epoch != inputEpoch.get() || owner != generation || !mediaGesturesEnabled()) return;
                long now = SystemClock.uptimeMillis();
                if (!MediaKeyPolicy.freshAt(eventUptime, now)) { invalidateInput(); return; }
                mediaGestures.nativeMedia(code, eventUptime, now);
            });
            if (!posted) { pendingInputs.decrementAndGet(); invalidateInput(); }
        }
        return true; // Original synthetic UP/repeat must not escape the gesture owner.
    }
    void whenInputReady(Runnable callback) { input.post(callback); }
    public void whenReady(Runnable callback) { input.post(() -> main.post(callback)); }
    public boolean ready() { return ready; }
    /** Called only after the editor's durable Apply; keep unrelated live state from this owner. */
    public void reloadSettings(java.util.Set<String> keys) {
        java.util.Set<String> requested=new java.util.HashSet<>(keys);
        input.post(()->{
            Map<String,?> stored=storage.getAll();Map<String,Object> next=new HashMap<>(values);
            for(String key:requested){if(stored.containsKey(key))next.put(key,stored.get(key));else next.remove(key);}
            values=Collections.unmodifiableMap(next);generation++;inputEpoch.incrementAndGet();resetInputState();reconcile();
            if(executor!=null||needed()||bool("drive.restore"))submit(()->actionExecutor().settingsChanged(),null);
        });
    }
    public String status() { return status; }
    @Override public boolean enabled(VehicleButton button) {
        return button == VehicleButton.MEDIA ? mediaGesturesEnabled() : bool(button.key + ".enabled");
    }
    public boolean disabledDefault(VehicleButton button) { return Boolean.TRUE.equals(verifiedDefault.get(button)); }
    public String defaultStatus(VehicleButton button) {
        String detail = defaultDetails.get(button);
        if (detail != null) return detail;
        return bool(button.key + ".disable_default")
                ? "Запрос отключения сохранён; применение ещё не подтверждено"
                : "Штатный путь; состояние обработчика ещё не проверено";
    }
    @Override public boolean knobVolume() { return bool("knob.volume"); }
    @Override public boolean musicActive() {
        // Event-time predicate, only for a DM release. Never poll AudioManager or call it on MAIN.
        AudioManager audio = context.getSystemService(AudioManager.class);
        try { return audio != null && audio.isMusicActive(); }
        catch (RuntimeException unavailable) { return false; }
    }
    @Override public boolean driveMenuShowing() { return DriveSelectorController.isShowing() || driveMenu; }
    @Override public boolean stockMediaSource() { return MediaButtonController.get(context).isDefaultSource(); }
    @Override public int actionId(String group, String gesture) { return binding(group, gesture).action.id; }
    public int volumeSteps() { return integer("volume_steps", 1); }
    public boolean bool(String key) { return Boolean.TRUE.equals(values.get(key)); }
    /** Optional accessibility gestures reuse the same original Natro action dispatcher. */
    public void executeAdbGesture(ButtonAction action) {
        submit(() -> actionExecutor().execute(new ButtonBinding(action.id, "", "", "", "")), "adb-gesture");
    }
    public void callNumber(String number) {
        if (number != null) submit(() -> actionExecutor().callNumber(number), "phone");
    }
    public int integer(String key, int fallback) {
        Object value = values.get(key); return value instanceof Integer ? (Integer) value : fallback;
    }
    public String string(String key) { Object value = values.get(key); return value instanceof String ? (String) value : ""; }
    public ButtonBinding binding(String group, String gesture) {
        String key = "binding." + group + "." + gesture + ".";
        return new ButtonBinding(integer(key + "action", VehicleButton.defaultAction(group, gesture)), string(key + "app"),
                string(key + "command"), string(key + "package"), string(key + "shortcut"));
    }
    public void setEnabled(VehicleButton button, boolean enabled) { put(button.key + ".enabled", enabled); }
    public void setVolume(boolean enabled, int steps) {
        input.post(() -> save(true, "knob.volume", enabled,
                "volume_steps", Math.max(1, Math.min(20, steps))));
    }
    public void put(String key, Object value) {
        input.post(() -> {
            save(!(key.equals("drive.selected") || key.startsWith("temperature.")), key, value);
        });
    }
    public void saveBinding(String group, String gesture, ButtonBinding binding, Runnable done) {
        input.post(() -> {
            String key = "binding." + group + "." + gesture + ".";
            save(true, key + "action", binding.action.id, key + "app", binding.application,
                    key + "command", binding.command, key + "package", binding.packageName,
                    key + "shortcut", binding.shortcutJson);
            if (done != null) main.post(done);
        });
    }
    public java.util.List<ButtonBinding> driverMenuBindings() {
        java.util.List<ButtonBinding> result = new java.util.ArrayList<>();
        for (VehicleButton button : VehicleButton.values()) {
            if (!enabled(button)) continue;
            String[] groups = button == VehicleButton.MEDIA ? new String[]{"mediaPrevious", "mediaPlayPause", "mediaNext"}
                    : button == VehicleButton.DM ? new String[]{"knobLeft", "knobRight"} : new String[]{button.key};
            for (String group : groups) for (String gesture : new String[]{"1", "2", "3", "long"}) {
                if (gesture.equals("long") && !button.longPress) continue;
                ButtonBinding binding = binding(group, gesture);
                if (binding.action == ButtonAction.DRIVER_MENU) result.add(binding);
            }
        }
        return result;
    }
    private void save(boolean settingsChanged, Object... pairs) {
        Map<String, Object> next = new HashMap<>(values);
        Map<String, Object> changed = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            String key = (String) pairs[i]; Object value = pairs[i + 1];
            if (!java.util.Objects.equals(next.get(key), value)) { next.put(key, value); changed.put(key, value); }
        }
        if (changed.isEmpty()) return;
        values = Collections.unmodifiableMap(next);
        RuntimePreferenceWriter.put(storage, changed);
        if (!settingsChanged) return;
        generation++; inputEpoch.incrementAndGet(); resetInputState(); reconcile();
        if (executor != null || needed() || bool("drive.restore")) submit(() -> actionExecutor().settingsChanged(), null);
    }
    private boolean needed() {
        if (mediaGesturesEnabled() && (mediaConfigured("mediaPrevious") || mediaConfigured("mediaPlayPause")
                || mediaConfigured("mediaNext"))) return true;
        for (VehicleButton button : VehicleButton.values())
            if (button != VehicleButton.MEDIA && enabled(button)) return true;
        return knobVolume();
    }
    /** Recreate input ownership without replaying buffered pre-update events. */
    void reconnectAfterUpdate(String reason) {
        input.post(() -> {
            logGeneration++; listening = false; inputEpoch.incrementAndGet(); resetInputState();
            permissionAttempts = 0;
            Process old = logProcess; logProcess = null;
            if (old != null) old.destroy();
            DiagnosticJournal.infoAsync("vehicle-buttons", "input_reconnect reason=" + reason
                    + ", needed=" + needed() + ", permission_pending=" + permissionPending);
            reconcile();
        });
    }

    private void reconcile() {
        if (!needed()) {
            logGeneration++; listening = false; resetInputState();
            Process process = logProcess; logProcess = null; if (process != null) process.destroy();
            status = "Обработка дополнительных кнопок выключена"; return;
        }
        if (context.checkSelfPermission("android.permission.READ_LOGS") != PackageManager.PERMISSION_GRANTED) {
            if (permissionPending) return;
            permissionPending = true; permissionAttempts++; status = "Подключение кнопок…";
            PrivilegedShell.get(context).runCommand("pm grant " + MediaButtonController.quote(context.getPackageName())
                    + " android.permission.READ_LOGS", (output, error) -> input.post(() -> {
                        permissionPending = false;
                        if (context.checkSelfPermission("android.permission.READ_LOGS") == PackageManager.PERMISSION_GRANTED)
                            reconcile();
                        else {
                            status = "Не удалось подключить кнопки: проверьте встроенный ADB";
                            DiagnosticJournal.warn("vehicle-buttons", "input_permission_failed attempt=" + permissionAttempts);
                            if (permissionAttempts < 3) input.postDelayed(this::reconcile, 5000);
                        }
                    }));
            return;
        }
        if (!listening) {
            listening = true; long owner = ++logGeneration;
            new Thread(() -> readKeys(owner), "natro-button-log").start();
        }
    }
    private static final Pattern KEY = Pattern.compile("\\bkeyCode=([0-9]+)\\b");
    private static final Pattern LOG = Pattern.compile("^\\s*([0-9]+\\.[0-9]+)\\s+\\d+\\s+\\d+\\s+[VDIWEF]\\s+InputImpl\\s*:\\s*(.*)$");
    private void readKeys(long owner) {
        Process process = null;
        final double started = System.currentTimeMillis() / 1000d;
        try {
            process = new ProcessBuilder("logcat", "-b", "main", "-v", "epoch", "-T", "1",
                    "InputImpl:V", "*:S").redirectErrorStream(true).start();
            if (owner != logGeneration) return;
            logProcess = process; status = "Кнопки подключены";
            DiagnosticJournal.infoAsync("vehicle-buttons", "input_subscription_ready uptime_ms=" + SystemClock.uptimeMillis());
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (owner == logGeneration && (line = reader.readLine()) != null) {
                    if (line.length() > 2048) continue;
                    Matcher log = LOG.matcher(line);
                    if (!log.matches()) continue;
                    double eventSeconds = Double.parseDouble(log.group(1));
                    if (eventSeconds < started) continue; // Historical logcat tail is deliberately not a live input.
                    String body = log.group(2);
                    boolean down = body.contains("onKeyPressed"), up = body.contains("onKeyReleased");
                    if (down == up) continue;
                    Matcher key = KEY.matcher(body);
                    if (!key.find()) continue;
                    int code = Integer.parseInt(key.group(1));
                    if (VehicleButton.fromCode(code) == null) continue;
                    boolean mediaEdge = VehicleButton.fromCode(code) == VehicleButton.MEDIA;
                    // XSF owns cookie0. HMI's cookie1 copy must not become another click.
                    if (mediaEdge && (!body.matches(".*\\bcookie=0\\s.*")
                            || !mediaGesturesEnabled() || !mediaConfigured(VehicleButton.bindingGroup(code)))) continue;
                    String eventId = CausalDiagnostics.session() + "/input-" + inputSequence.incrementAndGet();
                    long eventAge = (long) (System.currentTimeMillis() - eventSeconds * 1000);
                    if (mediaEdge && eventAge < -5) { invalidateInput(); inputDrop("source_clock_changed", code, eventId); continue; }
                    DiagnosticJournal.infoAsync("vehicle-buttons", "input=" + eventId + ", phase=received, code=" + code
                            + ", down=" + down + ", source_age_ms=" + eventAge + ", log_owner=" + owner);
                    if (eventAge > 750) { inputDrop("source_stale", code, eventId); invalidateInput(); continue; }
                    if (down && code == 200085)
                        dezz.status.widget.instrument.InstrumentOemController.observeMediaEdge(false);
                    long received = SystemClock.uptimeMillis();
                    final long sourceUptime = received - Math.max(0, eventAge);
                    long epoch = inputEpoch.get();
                    if (pendingInputs.incrementAndGet() > 64) {
                        pendingInputs.decrementAndGet();
                        invalidateInput();
                        inputDrop("input_queue_full", code, eventId);
                        status = "Слишком много событий кнопок";
                        continue;
                    }
                    boolean accepted = input.post(() -> {
                        pendingInputs.decrementAndGet();
                        if (owner != logGeneration) { inputDrop("log_owner_changed", code, eventId); return; }
                        if (epoch != inputEpoch.get()) { inputDrop("epoch_changed", code, eventId); return; }
                        if (SystemClock.uptimeMillis() - received > 750) { inputDrop("input_queue_stale", code, eventId); invalidateInput(); return; }
                        lastInputAt = SystemClock.uptimeMillis();
                        String group = VehicleButton.bindingGroup(code);
                        if (down) gestureInputs.put(group, eventId);
                        currentInput = gestureInputs.getOrDefault(group, eventId);
                        try {
                            if (mediaEdge) {
                                if (!mediaGesturesEnabled() || !mediaConfigured(group)) return;
                                long now = SystemClock.uptimeMillis();
                                if (!MediaKeyPolicy.freshAt(sourceUptime, now)) { invalidateInput(); return; }
                                long pressedAt = mediaGestures.downAt(code);
                                long lastRelease = mediaGestures.lastRelease(code);
                                if (down && lastRelease > 0 && sourceUptime - lastRelease > ButtonGestureEngine.MULTI_CLICK_MS)
                                    engine.flushClicks(code);
                                if (mediaGestures.physical(code, down, sourceUptime, now))
                                    engine.input(code, down, down ? now - sourceUptime : Math.max(0, sourceUptime - pressedAt));
                            } else engine.input(code, down);
                        }
                        finally { currentInput = "none"; }
                        DiagnosticJournal.infoAsync("vehicle-buttons", "input=" + eventId + ", phase=processed, code=" + code
                                + ", down=" + down + ", queue_ms=" + (SystemClock.uptimeMillis() - received));
                    });
                    if (!accepted) { pendingInputs.decrementAndGet(); inputDrop("input_handler_rejected", code, eventId); }
                }
            }
        } catch (Exception failed) {
            if (owner == logGeneration) {
                DiagnosticJournal.warn("vehicle-buttons", "input_reader_failed owner=" + owner + ", error=" + CausalDiagnostics.failure(failed));
                CausalDiagnostics.capture("input_reader_failed", false);
                status = "События кнопок недоступны: " + failed.getClass().getSimpleName();
            } else {
                DiagnosticJournal.infoAsync("vehicle-buttons", "retired_reader_closed owner=" + owner
                        + ", current_owner=" + logGeneration + ", error=" + CausalDiagnostics.failure(failed));
            }
        } finally {
            if (process != null) process.destroy();
            input.post(() -> {
                if (owner != logGeneration) return;
                DiagnosticJournal.warn("vehicle-buttons", "input_reader_closed owner=" + owner + ", reconnect_ms=5000");
                logProcess = null; listening = false; inputEpoch.incrementAndGet(); resetInputState();
                status = "Ожидание подключения кнопок";
                input.postDelayed(() -> { if (owner == logGeneration) reconcile(); }, 5000);
            });
        }
    }
    private void invalidateInput() {
        inputEpoch.incrementAndGet();
        if (inputResetPending.compareAndSet(false, true)) input.postAtFrontOfQueue(() -> {
            resetInputState(); inputResetPending.set(false);
        });
    }
    private void inputDrop(String reason, int code, String eventId) {
        discardedInputs.incrementAndGet();
        DiagnosticJournal.warn("vehicle-buttons", "input=" + eventId + ", dropped=" + reason + ", code=" + code
                + ", epoch=" + inputEpoch.get() + ", total=" + discardedInputs.get());
    }
    private void submit(Runnable action, String detail) {
        long owner = generation, received = SystemClock.uptimeMillis();
        long epoch = inputEpoch.get();
        CausalDiagnostics.Span trace = CausalDiagnostics.begin("button-action", "assignment=" + detail
                + ", input=" + (android.os.Looper.myLooper()==input.getLooper()?currentInput:"independent") + ", generation=" + owner + ", epoch=" + epoch, 1500);
        try { actions.execute(trace.wrap(() -> {
            long wait = SystemClock.uptimeMillis() - received;
            if (owner != generation) { trace.finish("dropped_owner_changed", "queue_ms=" + wait); return; }
            if (detail != null && wait > 750) { trace.finish("dropped_expired", "queue_ms=" + wait); return; }
            if (detail != null && epoch != inputEpoch.get()) { trace.finish("dropped_epoch_changed", "queue_ms=" + wait); return; }
            trace.stage("worker_started", "queue_ms=" + wait);
            try {
                if (detail == null) action.run();
                else if (!ButtonActionDeadline.runIfValid(received + 750L,
                        () -> owner == generation && epoch == inputEpoch.get(), () -> { trace.stage("dispatch", "effect=unobserved"); action.run(); })) {
                    trace.finish("dropped_at_dispatch_boundary", "expired_or_owner_changed=true"); return;
                }
                trace.finish("handler_returned", "effect=unobserved; downstream_result_separate=true");
            } catch (Exception failed) {
                status = "Действие недоступно: " + failed.getClass().getSimpleName();
                trace.fail("dispatch_exception", failed);
            }
        })); } catch (java.util.concurrent.RejectedExecutionException full) {
            status = "Очередь действий занята"; trace.fail("action_queue_full", full);
        }
    }
    void beginStoredRestore(java.util.List<VehicleButton> buttons, Runnable ready) {
        input.post(() -> {
            buttons.removeIf(b -> b != VehicleButton.MEDIA
                    && (patching.contains(b) || !bool(b.key + ".disable_default")));
            for (VehicleButton b : buttons) if (b != VehicleButton.MEDIA) {
                patching.add(b); defaultDetails.put(b, "Восстановление штатного пути…");
            }
            ready.run();
        });
    }
    void finishStoredRestore(java.util.List<VehicleButton> buttons, String output, String error) {
        input.post(() -> {
            for (VehicleButton b : buttons) if (b != VehicleButton.MEDIA) {
                patching.remove(b);
                boolean ok = error == null && output != null && !output.contains("NATRO_MEDIA_ERROR=")
                        && output.contains("NATRO_MEDIA_ROUTE=" + b.name() + ":disabled");
                if (ok) verifiedDefault.put(b, true); else verifiedDefault.remove(b);
                String detail = ok ? "Маршрут записан и проверен; физический эффект ещё не подтверждён"
                        : "Штатный путь недоступен: " + (error != null ? error
                        : field(output, "NATRO_BUTTON_ERROR=" + b.name() + ":"));
                defaultDetails.put(b, detail);
                DiagnosticJournal.infoAsync("vehicle-buttons", "restore_route button=" + b
                        + ", applied=" + ok + ", detail=" + detail);
            }
        });
    }

    public interface Result { void finished(boolean success, String detail); }
    public void setDisableDefault(VehicleButton button, boolean disabled, Result callback) {
        input.post(() -> {
            if (!patching.add(button)) { result(callback, false, "Изменение уже выполняется"); return; }
            defaultDetails.put(button, "Проверка и применение штатного пути…");
            Result finish = (success, detail) -> input.post(() -> {
                patching.remove(button);
                String resolved = detail == null || detail.trim().isEmpty()
                        ? (success ? "Настройка ★ подтверждена ECARX; проверьте физическое нажатие"
                                : "Применение штатного пути не подтверждено") : detail;
                if (success) {
                    verifiedDefault.put(button, disabled);
                    dezz.status.widget.backup.BackupMaintenance.systemOperationVerified(context,button.name());
                    save(false, button.key + ".disable_default", disabled);
                } else verifiedDefault.remove(button);
                defaultDetails.put(button, resolved);
                DiagnosticJournal.infoAsync("vehicle-buttons", "default_route button=" + button.name()
                        + ", requested_disabled=" + disabled + ", applied=" + success
                        + ", physical_effect=unobserved, detail=" + resolved);
                status = resolved; result(callback, success, resolved);
            });
            if (button == VehicleButton.STAR) {
                try { actions.execute(() -> {
                    try { actionExecutor().setStarDefaultDisabled(disabled, finish); }
                    catch (Exception failed) { finish.finished(false, "Не удалось изменить штатное действие ★"); }
                }); } catch (java.util.concurrent.RejectedExecutionException full) { finish.finished(false, "Очередь действий занята"); }
                return;
            }
            String command = "CLASSPATH=" + MediaButtonController.quote(context.getApplicationInfo().sourceDir)
                    + " app_process /system/bin dezz.status.widget.media.MediaInputPatchMain "
                    + (disabled ? "on " : "off ") + button.name();
            PrivilegedShell.get(context).runCommand(MediaButtonController.rootCommand(command), (output, error) -> {
                String expected = "NATRO_MEDIA_ROUTE=" + button.name() + ":" + (disabled ? "disabled" : "stock");
                boolean success = error == null && output != null && output.contains(expected)
                        && !output.contains("NATRO_MEDIA_ERROR");
                String coverage = field(output, "NATRO_MEDIA_COVERAGE=");
                String restarted = field(output, "NATRO_MEDIA_RESTARTED=");
                finish.finished(success, success ? (disabled ? "Путь отключения записан и проверен" : "Штатный путь записан и проверен")
                        + "; варианты " + coverage + "; сигналов перезапуска XSF: " + restarted
                        + ". Проверьте физическое нажатие."
                        : "Применение не подтверждено: " + shortFailure(error, output));
            });
        });
    }
    private void result(Result callback, boolean success, String detail) {
        if (callback != null) main.post(() -> callback.finished(success, detail));
    }

    private static String field(String output, String prefix) {
        if (output != null) for (String line : output.split("[\\r\\n]+"))
            if (line.startsWith(prefix)) return line.substring(prefix.length()).trim();
        return "не подтверждено";
    }
    private static String shortFailure(String error, String output) {
        String value = error == null ? field(output, "NATRO_MEDIA_ERROR=") : error;
        return value.length() > 180 ? value.substring(0, 180) : value;
    }
}
