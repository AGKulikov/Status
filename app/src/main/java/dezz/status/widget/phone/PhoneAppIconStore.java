package dezz.status.widget.phone;

import android.Manifest;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Path;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Environment;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.PathParser;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Persistent catalog and icon cache for iOS applications observed through ANCS.
 *
 * <p>Live catalog updates are serialized away from the controller. Icon retrieval is
 * asynchronous; the next notification can therefore switch to the independently configured icon
 * layout. With storage permission, files live in {@code /sdcard/StatusWidget/ANCS-icons}, which
 * Android 9 does not delete on app update or uninstall.</p>
 */
public final class PhoneAppIconStore {
    private static final String TAG = "PhoneAppIconStore";
    private static final String DIRECTORY = "StatusWidget/ANCS-icons";
    private static final String CATALOG = "catalog.json";
    private static final long MAX_ICON_BYTES = 1_500_000L;
    private static final Pattern PATH_DATA = Pattern.compile(
            "<path[^>]*\\sd\\s*=\\s*[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VIEW_BOX = Pattern.compile(
            "viewBox\\s*=\\s*[\"']\\s*[-.0-9]+\\s+[-.0-9]+\\s+"
                    + "([.0-9]+)\\s+([.0-9]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Map<String, String> SIMPLE_ICONS = createSimpleIcons();

    private static volatile PhoneAppIconStore instance;

    public static PhoneAppIconStore get(@NonNull Context context) {
        PhoneAppIconStore local = instance;
        if (local == null) {
            synchronized (PhoneAppIconStore.class) {
                local = instance;
                if (local == null) {
                    local = new PhoneAppIconStore(context.getApplicationContext());
                    instance = local;
                }
            }
        }
        return local;
    }

    public static final class Observation {
        public final boolean iconWasCached;
        @NonNull public final String appIdentifier;

        Observation(boolean iconWasCached, @NonNull String appIdentifier) {
            this.iconWasCached = iconWasCached;
            this.appIdentifier = appIdentifier;
        }
    }

    public static final class App {
        @NonNull public final String identifier;
        @NonNull public final String name;
        public final int categoryId;
        public final long firstSeen;
        public final long lastSeen;
        public final int notifications;
        public final boolean iconCached;
        public boolean customIcon;
        public boolean customIconAvailable;

        App(Record record, boolean iconCached) {
            identifier = record.identifier;
            name = record.name;
            categoryId = record.categoryId;
            firstSeen = record.firstSeen;
            lastSeen = record.lastSeen;
            notifications = record.notifications;
            this.iconCached = iconCached;
        }
    }

    private static final class Record {
        String identifier = "";
        String name = "";
        int categoryId;
        long firstSeen;
        long lastSeen;
        int notifications;
        String iconFile = "";
        String iconType = "";
        String sourceUrl = "";
        long iconRevision;

        Record() { }
        Record(Record source) {
            identifier = source.identifier;
            name = source.name;
            categoryId = source.categoryId;
            firstSeen = source.firstSeen;
            lastSeen = source.lastSeen;
            notifications = source.notifications;
            iconFile = source.iconFile;
            iconType = source.iconType;
            sourceUrl = source.sourceUrl;
            iconRevision = source.iconRevision;
        }
    }

    private static final class Download {
        final byte[] bytes;
        final String type;
        final String sourceUrl;

        Download(byte[] bytes, String type, String sourceUrl) {
            this.bytes = bytes;
            this.type = type;
            this.sourceUrl = sourceUrl;
        }
    }

    private static final class IconSnapshot {
        final Record owner;
        final String fileName, type;
        final long revision;

        IconSnapshot(Record owner) {
            this.owner = owner;
            fileName = owner == null ? "" : owner.iconFile;
            type = owner == null ? "" : owner.iconType;
            revision = owner == null ? 0 : owner.iconRevision;
        }
    }

    private final Context context;
    private final PhoneIconOverrides overrides;
    interface IconDecoder {
        Drawable decode(File file, String type) throws Exception;
    }
    private final IconDecoder iconDecoder;
    private final OkHttpClient http = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build();
    private final java.util.concurrent.ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(() -> {
            try {
                android.os.Process.setThreadPriority(
                        android.os.Process.THREAD_PRIORITY_BACKGROUND);
            } catch (RuntimeException ignored) {
                // Icon downloads remain best-effort when an OEM rejects priority changes.
            }
            runnable.run();
        }, "phone-app-icons");
        thread.setDaemon(true);
        return thread;
    });
    private final LinkedHashMap<String, Record> records = new LinkedHashMap<>();
    // Published only after merge or a completed image write. Never wait for the catalog
    // monitor to choose the icon layout for an arriving notification.
    private final Map<String, String> liveIconFiles = new ConcurrentHashMap<>();
    // Names loaded from disk or published after a completed catalog save. This RAM index lets
    // repeated ANCS App DisplayName replies bypass unrelated icon IO holding the store monitor.
    // Invalidate BEFORE mutating a name; a failed write must never admit a false no-op.
    private final Map<String, String> savedNames = new ConcurrentHashMap<>();
    private final Set<String> downloads =
            Collections.newSetFromMap(new ConcurrentHashMap<>());

    private PhoneAppIconStore(Context context) {
        this(context, null);
    }

    PhoneAppIconStore(Context context, @Nullable IconDecoder decoder) {
        this.context = context;
        iconDecoder = decoder == null ? this::decodeIcon : decoder;
        overrides = new PhoneIconOverrides(new File(context.getFilesDir(), PhoneIconOverrides.DIRECTORY));
        synchronized (this) {
            mergeCatalog(privateDirectory());
            File external = externalDirectory(false);
            if (external != null) {
                mergeCatalog(external);
                migrateToExternalLocked();
            }
        }
        // Catalog is the durable desired list, including entries restored before first notification.
        worker.scheduleWithFixedDelay(this::retryMissingIcons, 0, 15, TimeUnit.MINUTES);
    }

    public PhoneIconOverrides overrides() { return overrides; }

    /** Desired download list for the future full archive, not a replacement for custom files. */
    public synchronized JSONObject automaticDownloadManifest() throws org.json.JSONException {
        JSONArray apps = new JSONArray();
        for (Record record : records.values()) {
            apps.put(new JSONObject().put("id", record.identifier).put("name", record.name)
                    .put("source_url", record.sourceUrl).put("icon_type", record.iconType));
        }
        return new JSONObject().put("schema", 1).put("apps", apps);
    }


    public synchronized void requestAutomaticIcon(String identifier, String name) {
        String id = normalizeIdentifier(identifier);
        if (id.isEmpty()) return;
        if (!records.containsKey(id)) {
            Record record = new Record(); record.identifier = id; record.name = clean(name, 256);
            record.firstSeen = System.currentTimeMillis(); record.lastSeen = record.firstSeen;
            records.put(id, record); saveCatalogLocked();
        }
        retryMissingIcons();
    }

    private File customIcon(String identifier) {
        try { return overrides.icon(identifier); }
        catch (IOException error) { Log.w(TAG, "Cannot read custom icon catalog", error); return null; }
    }

    public synchronized void retryMissingIcons() {
        for (Record record : records.values()) {
            if (customIcon(record.identifier) == null && iconFile(record) == null
                    && downloads.add(record.identifier)) {
                String identifier = record.identifier;
                worker.execute(() -> downloadIcon(identifier));
            }
        }
    }

    @NonNull
    Observation observeIncoming(@Nullable String identifier, @Nullable String name, int categoryId) {
        String id = normalizeIdentifier(identifier);
        if (id.isEmpty()) return new Observation(false, "");
        String label = clean(name, 256);
        String file = liveIconFiles.get(id);
        boolean cached = customIcon(id) != null || (file != null && iconFile(file) != null);
        queueCatalogUpdate(() -> observe(id, label, categoryId));
        return new Observation(cached, id);
    }

    void updateIncomingName(@Nullable String identifier, @Nullable String name) {
        String id = normalizeIdentifier(identifier), label = clean(name, 256);
        // Even an apparently unchanged name may follow a queued observation with a
        // different label. Recheck savedNames inside the FIFO, never before enqueue.
        if (!id.isEmpty() && !label.isEmpty()) queueCatalogUpdate(() -> updateName(id, label));
    }

    private void queueCatalogUpdate(Runnable update) {
        long queuedAt = android.os.SystemClock.elapsedRealtime();
        try {
            AncsCatalogWrites.execute(() -> {
                long started = android.os.SystemClock.elapsedRealtime();
                try {
                    update.run();
                } catch (RuntimeException failure) {
                    PhoneConnectionJournal.append("ancs-catalog", "update_failed");
                } finally {
                    long work = android.os.SystemClock.elapsedRealtime() - started;
                    if (work >= 250L || started - queuedAt >= 250L) {
                        PhoneConnectionJournal.append("ancs-catalog", "queue_ms="
                                + (started - queuedAt) + ", work_ms=" + work);
                    }
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException full) {
            // Optional metadata only. Never run file IO inline or evict a live notification.
            PhoneConnectionJournal.append("ancs-catalog", "metadata_queue_full");
        }
    }

    @NonNull
    public synchronized Observation observe(@Nullable String identifier,
                                            @Nullable String name,
                                            int categoryId) {
        String normalized = normalizeIdentifier(identifier);
        if (normalized.isEmpty()) return new Observation(false, "");
        maybeMigrateLocked();
        long now = System.currentTimeMillis();
        Record record = records.get(normalized);
        if (record == null) {
            record = new Record();
            record.identifier = normalized;
            record.firstSeen = now;
            records.put(normalized, record);
        }
        String safeName = clean(name, 256);
        // Notification attributes often precede the separate App DisplayName response. Do not
        // replace an already learned/restored name with a fallback and then synchronously write
        // the identical learned name again when that response arrives.
        if (!safeName.isEmpty() && !safeName.equals(record.name)) {
            savedNames.remove(normalized);
            record.name = safeName;
        } else if (record.name.isEmpty()) {
            savedNames.remove(normalized);
            record.name = PhoneAppCatalog.displayNameFallback(normalized);
        }
        record.categoryId = PhoneNotificationFilter.normalizeCategoryId(categoryId);
        record.lastSeen = now;
        record.notifications = Math.min(Integer.MAX_VALUE, record.notifications + 1);
        boolean cached = customIcon(normalized) != null || iconFile(record) != null;
        saveCatalogLocked();
        if (!cached && downloads.add(normalized)) {
            Record captured = record;
            worker.execute(() -> downloadIcon(captured.identifier));
        }
        return new Observation(cached, normalized);
    }

    public void updateName(@Nullable String identifier, @Nullable String name) {
        String id = normalizeIdentifier(identifier), safeName = clean(name, 256);
        if (nameAlreadySaved(id, safeName)) return;
        synchronized (this) { updateNameLocked(id, safeName); }
    }

    private boolean nameAlreadySaved(String id, String name) {
        return id.isEmpty() || name.isEmpty() || name.equals(savedNames.get(id));
    }

    /** Changed/unsaved names retain synchronous persistence and the original timing stages. */
    void updateName(@Nullable String identifier, @Nullable String name,
                    AncsControllerWorkDiagnostics.Work trace) {
        String id = normalizeIdentifier(identifier), safeName = clean(name, 256);
        if (nameAlreadySaved(id, safeName)) return;
        try (AncsControllerWorkDiagnostics.Span waiting =
                     trace.stage(AncsControllerWorkDiagnostics.Stage.STORE_LOCK_WAIT)) {
            synchronized (this) {
                waiting.close();
                try (AncsControllerWorkDiagnostics.Span ignored =
                             trace.stage(AncsControllerWorkDiagnostics.Stage.CATALOG_UPDATE)) {
                    updateNameLocked(id, safeName);
                }
            }
        }
    }

    private void updateNameLocked(@Nullable String identifier, @Nullable String name) {
        Record record = records.get(normalizeIdentifier(identifier));
        String safeName = clean(name, 256);
        if (record != null && !safeName.isEmpty()
                && (!safeName.equals(record.name) || !safeName.equals(savedNames.get(record.identifier)))) {
            savedNames.remove(record.identifier);
            record.name = safeName;
            saveCatalogLocked();
        }
    }

    @NonNull
    public List<App> catalog() {
        // A list read must not migrate/copy/rewrite the catalog or hold up ANCS name updates.
        // Constructor, permission promotion and observation retain the existing migration path.
        Map<String, Record> snapshot = new LinkedHashMap<>();
        synchronized (this) {
            for (Record record : records.values()) {
                snapshot.put(record.identifier, new Record(record));
            }
        }
        List<App> apps = new ArrayList<>();
        for (Record record : snapshot.values()) {
            apps.add(new App(record, iconFile(record) != null));
        }
        try {
            for (PhoneIconOverrides.Entry entry : overrides.entries().values()) {
                Record record = snapshot.get(entry.identifier);
                if (record == null) { record = new Record(); record.identifier = entry.identifier; }
                Record display = new Record();
                display.identifier = record.identifier; display.name = entry.name;
                display.categoryId = record.categoryId; display.firstSeen = record.firstSeen;
                display.lastSeen = record.lastSeen; display.notifications = record.notifications;
                App custom = new App(display, customIcon(entry.identifier) != null || iconFile(record) != null);
                custom.customIcon = !entry.file.isEmpty();
                custom.customIconAvailable = customIcon(entry.identifier) != null;
                apps.removeIf(app -> app.identifier.equals(entry.identifier));
                apps.add(custom);
            }
        } catch (IOException error) { Log.w(TAG, "Cannot list custom icons", error); }
        apps.sort(Comparator.comparing(app -> app.name, String.CASE_INSENSITIVE_ORDER));
        return Collections.unmodifiableList(apps);
    }

    public boolean hasIcon(@Nullable String identifier) {
        String id = normalizeIdentifier(identifier);
        String fileName;
        synchronized (this) {
            Record record = records.get(id);
            fileName = record == null ? "" : record.iconFile;
        }
        return customIcon(id) != null || iconFile(fileName) != null;
    }

    @Nullable
    public Drawable drawable(@Nullable String identifier) {
        String id = normalizeIdentifier(identifier);
        // Only copy RAM metadata here. File selection, override catalog access, reads and
        // SVG/bitmap decoding must not hold the controller's updateName/observe monitor.
        IconSnapshot snapshot;
        synchronized (this) {
            snapshot = new IconSnapshot(records.get(id));
        }
        try {
            // Capture the fallback generation before lookup: a successful concurrent import
            // after a failed lookup must still invalidate an automatic-image result.
            PhoneIconOverrides.IconSelection selection = overrides.unavailableIcon();
            try { selection = overrides.selectIcon(id); }
            catch (IOException unavailable) {
                // Preserve the previous automatic-cache fallback for an unreadable custom catalog.
                Log.w(TAG, "Cannot read custom icon catalog", unavailable);
            }
            boolean custom = selection.file != null && selection.file.isFile();
            File icon = custom ? selection.file : iconFile(snapshot.fileName);
            if (icon == null) return null;
            long size = icon.length();
            long modified = icon.lastModified();
            Drawable decoded = iconDecoder.decode(icon, custom ? "png" : snapshot.type);
            if (decoded == null || !icon.isFile() || icon.length() != size
                    || icon.lastModified() != modified
                    || (!custom && selection.file != null && selection.file.isFile())) return null;
            synchronized (this) {
                // RAM-only checks: reset/replacement cannot publish an old decoded image.
                if (!overrides.isCurrent(selection)) return null;
                if (!custom && (records.get(id) != snapshot.owner
                        || snapshot.owner.iconRevision != snapshot.revision)) return null;
                return decoded;
            }
        } catch (Exception error) {
            Log.w(TAG, "Could not read cached icon", error);
            return null;
        }
    }

    @Nullable
    private Drawable decodeIcon(File icon, String type) throws Exception {
        if ("svg".equals(type)) {
            String xml = new String(readBounded(icon), StandardCharsets.UTF_8);
            Matcher pathMatcher = PATH_DATA.matcher(xml);
            if (!pathMatcher.find()) return null;
            Path path = PathParser.createPathFromPathData(pathMatcher.group(1));
            if (path == null) return null;
            float width = 24f;
            float height = 24f;
            Matcher viewBox = VIEW_BOX.matcher(xml);
            if (viewBox.find()) {
                width = Float.parseFloat(viewBox.group(1));
                height = Float.parseFloat(viewBox.group(2));
            }
            return new PhoneAppIconDrawable(path, width, height);
        }
        byte[] bytes = readBounded(icon);
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        return bitmap == null ? null : new BitmapDrawable(context.getResources(), bitmap);
    }

    public synchronized void promoteToExternalStorage() {
        migrateToExternalLocked();
    }

    private void downloadIcon(String identifier) {
        try {
            Record snapshot;
            synchronized (this) {
                snapshot = records.get(identifier);
                if (snapshot == null) return;
            }
            Download downloaded = null;
            if (!snapshot.iconType.isEmpty() && trustedSource(snapshot.sourceUrl)) {
                byte[] cachedSource = download(snapshot.sourceUrl);
                if (cachedSource != null) downloaded = new Download(cachedSource, snapshot.iconType, snapshot.sourceUrl);
            }
            if (downloaded == null) downloaded = downloadSimpleIcon(identifier, snapshot.name);
            if (downloaded == null) downloaded = downloadAppleArtwork(identifier);
            if (downloaded == null) return;
            saveDownloadedIcon(identifier, downloaded);
        } catch (Exception error) {
            Log.w(TAG, "Icon download failed for " + identifier, error);
        } finally {
            downloads.remove(identifier);
        }
    }

    private synchronized void saveDownloadedIcon(String identifier, Download downloaded)
            throws Exception {
        Record current = records.get(identifier);
        if (current == null) return;
        maybeMigrateLocked();
        File directory = writableDirectory();
        if (!directory.exists() && !directory.mkdirs()) return;
        String fileName = sha256(identifier) + "." + downloaded.type;
        File file = new File(directory, fileName);
        // Invalidate readers before an in-place write, including failed partial writes.
        current.iconRevision++;
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            output.write(downloaded.bytes);
            output.flush();
        }
        current.iconFile = fileName;
        liveIconFiles.put(identifier, fileName);
        current.iconType = downloaded.type;
        current.sourceUrl = downloaded.sourceUrl;
        saveCatalogLocked();
    }

    @Nullable
    private Download downloadSimpleIcon(String identifier, String name) throws IOException {
        String slug = simpleIconSlug(identifier, name);
        if (slug.isEmpty()) return null;
        String url = "https://cdn.jsdelivr.net/npm/simple-icons@16/icons/" + slug + ".svg";
        byte[] bytes = download(url);
        if (bytes == null
                || !PATH_DATA.matcher(new String(bytes, StandardCharsets.UTF_8)).find()) {
            return null;
        }
        return new Download(bytes, "svg", url);
    }

    @Nullable
    private Download downloadAppleArtwork(String identifier) throws Exception {
        String lookup = "https://itunes.apple.com/lookup?bundleId="
                + URLEncoder.encode(identifier, "UTF-8") + "&country=us";
        byte[] response = download(lookup);
        if (response == null) return null;
        JSONArray results = new JSONObject(new String(response, StandardCharsets.UTF_8))
                .optJSONArray("results");
        if (results == null || results.length() == 0) return null;
        JSONObject result = results.optJSONObject(0);
        if (result == null) return null;
        String url = result.optString(
                "artworkUrl512", result.optString("artworkUrl100", "")).trim();
        byte[] bytes = url.isEmpty() ? null : download(url);
        return bytes == null ? null : new Download(bytes, "png", url);
    }

    @Nullable
    private byte[] download(String url) throws IOException {
        try (Response response = http.newCall(
                new Request.Builder().url(url).get().build()).execute()) {
            if (!response.isSuccessful()) return null;
            ResponseBody body = response.body();
            if (body == null || body.contentLength() > MAX_ICON_BYTES) return null;
            try (java.io.InputStream input = body.byteStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192]; int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > MAX_ICON_BYTES) return null;
                    output.write(buffer, 0, count);
                }
                return output.size() == 0 ? null : output.toByteArray();
            }
        }
    }

    private static boolean trustedSource(String url) {
        try {
            java.net.URI uri = new java.net.URI(url);
            String host = uri.getHost();
            return "https".equals(uri.getScheme()) && uri.getUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443) && host != null
                    && (("cdn.jsdelivr.net".equals(host) && uri.getPath().startsWith("/npm/simple-icons@"))
                    || host.endsWith(".mzstatic.com"));
        } catch (Exception invalid) { return false; }
    }

    private synchronized void mergeCatalog(@Nullable File directory) {
        if (directory == null) return;
        File catalog = new File(directory, CATALOG);
        if (!catalog.isFile()) return;
        try {
            JSONArray apps = new JSONObject(
                    new String(readBounded(catalog), StandardCharsets.UTF_8))
                    .optJSONArray("apps");
            if (apps == null) return;
            for (int index = 0; index < apps.length(); index++) {
                JSONObject json = apps.optJSONObject(index);
                if (json == null) continue;
                String identifier = normalizeIdentifier(json.optString("id"));
                if (identifier.isEmpty()) continue;
                Record value = new Record();
                value.identifier = identifier;
                value.name = clean(json.optString("name"), 256);
                value.categoryId = PhoneNotificationFilter.normalizeCategoryId(
                        json.optInt("category", 0));
                value.firstSeen = Math.max(0L, json.optLong("first_seen", 0L));
                value.lastSeen = Math.max(value.firstSeen,
                        json.optLong("last_seen", value.firstSeen));
                value.notifications = Math.max(0, json.optInt("notifications", 0));
                value.iconFile = safeFileName(json.optString("icon_file"));
                value.iconType = normalizeType(json.optString("icon_type"));
                value.sourceUrl = json.optString("source_url", "");
                Record old = records.get(identifier);
                if (old == null || value.lastSeen >= old.lastSeen) {
                    records.put(identifier, value);
                    if (value.iconFile.isEmpty()) liveIconFiles.remove(identifier);
                    else liveIconFiles.put(identifier, value.iconFile);
                    savedNames.put(identifier, value.name);
                }
            }
        } catch (Exception error) {
            Log.w(TAG, "Could not read " + catalog, error);
        }
    }

    private void saveCatalogLocked() {
        saveCatalogTo(writableDirectory());
    }

    private void saveCatalogTo(File directory) {
        try {
            if (!directory.exists() && !directory.mkdirs()) return;
            JSONArray apps = new JSONArray();
            for (Record record : records.values()) {
                apps.put(new JSONObject()
                        .put("id", record.identifier)
                        .put("name", record.name)
                        .put("category", record.categoryId)
                        .put("first_seen", record.firstSeen)
                        .put("last_seen", record.lastSeen)
                        .put("notifications", record.notifications)
                        .put("icon_file", record.iconFile)
                        .put("icon_type", record.iconType)
                        .put("source_url", record.sourceUrl));
            }
            byte[] bytes = new JSONObject().put("schema", 1).put("apps", apps)
                    .toString(2).getBytes(StandardCharsets.UTF_8);
            File temp = new File(directory, CATALOG + ".tmp");
            try (FileOutputStream output = new FileOutputStream(temp, false)) {
                output.write(bytes);
                output.flush();
            }
            File target = new File(directory, CATALOG);
            if (!temp.renameTo(target)) {
                try (FileOutputStream output = new FileOutputStream(target, false)) {
                    output.write(bytes);
                }
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
            // All callers serialize catalog publication with the store monitor. Publish only
            // after the write attempt has completed successfully, never on its failure path.
            for (Record record : records.values()) savedNames.put(record.identifier, record.name);
        } catch (Exception error) {
            Log.w(TAG, "Could not save app catalog", error);
        }
    }

    private void maybeMigrateLocked() {
        if (externalDirectory(false) != null) migrateToExternalLocked();
    }

    private void migrateToExternalLocked() {
        File external = externalDirectory(true);
        if (external == null) return;
        File[] privateFiles = privateDirectory().listFiles();
        if (privateFiles != null) {
            for (File source : privateFiles) {
                if (!source.isFile() || CATALOG.equals(source.getName())) continue;
                File destination = new File(external, source.getName());
                if (!destination.exists()) copy(source, destination);
            }
        }
        saveCatalogTo(external);
    }

    @Nullable
    private File iconFile(Record record) {
        return iconFile(record.iconFile);
    }

    @Nullable
    private File iconFile(String fileName) {
        String name = safeFileName(fileName);
        if (name.isEmpty()) return null;
        File external = externalDirectory(false);
        if (external != null) {
            File candidate = new File(external, name);
            if (candidate.isFile() && candidate.length() > 0 && candidate.length() <= MAX_ICON_BYTES) return candidate;
        }
        File candidate = new File(privateDirectory(), name);
        return candidate.isFile() && candidate.length() > 0 && candidate.length() <= MAX_ICON_BYTES ? candidate : null;
    }

    private File writableDirectory() {
        File external = externalDirectory(true);
        return external == null ? privateDirectory() : external;
    }

    private File privateDirectory() {
        return new File(context.getFilesDir(), "ANCS-icons");
    }

    @Nullable
    private File externalDirectory(boolean create) {
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())
                || ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        File directory = new File(Environment.getExternalStorageDirectory(), DIRECTORY);
        if (create && !directory.exists() && !directory.mkdirs()) return null;
        return directory.isDirectory() ? directory : null;
    }

    private static void copy(File source, File destination) {
        try (FileInputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(destination, false)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) output.write(buffer, 0, read);
        } catch (IOException error) {
            Log.w(TAG, "Could not migrate " + source, error);
        }
    }

    private static byte[] readBounded(File file) throws IOException {
        if (!file.isFile() || file.length() <= 0L || file.length() > MAX_ICON_BYTES) {
            throw new IOException("Invalid icon file");
        }
        try (FileInputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (output.size() + read > MAX_ICON_BYTES) throw new IOException("Too large");
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static String normalizeIdentifier(@Nullable String value) {
        return PhoneNotificationFilter.normalizeAppKey(value == null ? "" : value);
    }

    private static String clean(@Nullable String value, int maximum) {
        String result = value == null ? "" : value.trim();
        return result.length() <= maximum ? result : result.substring(0, maximum);
    }

    private static String safeFileName(@Nullable String value) {
        String result = value == null ? "" : value.trim();
        return result.matches("[a-f0-9]{64}\\.(svg|png)") ? result : "";
    }

    private static String normalizeType(@Nullable String value) {
        return "svg".equals(value) || "png".equals(value) ? value : "";
    }

    private static String sha256(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder(64);
        for (byte item : digest) {
            result.append(String.format(Locale.ROOT, "%02x", item & 0xFF));
        }
        return result.toString();
    }

    private static String simpleIconSlug(String identifier, String name) {
        String known = SIMPLE_ICONS.get(identifier);
        if (known != null) return known;
        String derived = name == null ? "" : name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
        return derived.length() >= 2 && derived.length() <= 64 ? derived : "";
    }

    private static Map<String, String> createSimpleIcons() {
        Map<String, String> icons = new LinkedHashMap<>();
        icons.put("net.whatsapp.whatsapp", "whatsapp");
        icons.put("ph.telegra.telegraph", "telegram");
        icons.put("org.telegram.telegram", "telegram");
        icons.put("org.whispersystems.signal", "signal");
        icons.put("com.viber", "viber");
        icons.put("com.vk.vkclient", "vk");
        icons.put("com.vk.vk", "vk");
        icons.put("com.burbn.instagram", "instagram");
        icons.put("com.facebook.facebook", "facebook");
        icons.put("com.facebook.messenger", "messenger");
        icons.put("com.google.gmail", "gmail");
        icons.put("com.microsoft.office.outlook", "microsoftoutlook");
        icons.put("ru.yandex.mobile.music", "yandexmusic");
        icons.put("com.yandex.mobile.music", "yandexmusic");
        icons.put("ru.yandex.mobile.maps", "yandexmaps");
        icons.put("com.yandex.mobile.maps", "yandexmaps");
        icons.put("com.google.maps", "googlemaps");
        icons.put("com.google.ios.youtube", "youtube");
        icons.put("com.zhiliaoapp.musically", "tiktok");
        icons.put("com.ss.iphone.ugc.aweme", "tiktok");
        icons.put("com.tinyspeck.chatlyio", "slack");
        icons.put("com.microsoft.skype.teams", "microsoftteams");
        icons.put("com.microsoft.teams", "microsoftteams");
        icons.put("com.hammerandchisel.discord", "discord");
        return Collections.unmodifiableMap(icons);
    }
}
