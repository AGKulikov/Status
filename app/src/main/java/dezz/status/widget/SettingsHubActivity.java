/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.SeekBar;
import dezz.status.widget.settings.SettingsSeekBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dezz.status.widget.automation.AutomationStateStore;
import dezz.status.widget.climate.ClimatePanelService;
import dezz.status.widget.climate.ScreenReservationStateStore;
import dezz.status.widget.ha.api.HaApiController;
import dezz.status.widget.launcher.information.InformationPanelConfigStore;
import dezz.status.widget.mqtt.MqttController;
import dezz.status.widget.settings.SettingsDestinationCatalog;
import dezz.status.widget.settings.SettingsDestinationCatalog.Destination;
import dezz.status.widget.settings.SettingsDestinationCatalog.Group;
import dezz.status.widget.settings.SettingsResponsiveLayoutPolicy;
import dezz.status.widget.sprut.SprutHubController;
import dezz.status.widget.systemui.SystemStatusBarContentPolicy;

import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsDialogBuilder;
import dezz.status.widget.settings.SettingsNestedSearch;
import dezz.status.widget.settings.SettingsSearchNavigator;
import dezz.status.widget.settings.SettingsAppearance;
import dezz.status.widget.launcher.LauncherLayoutStore;
import androidx.activity.OnBackPressedCallback;

/** The hub owns navigation only. All editable values belong to the linked screens. */
public final class SettingsHubActivity extends dezz.status.widget.settings.SettingsActivity {
    @Override protected boolean usesEditorSections() { return false; }
    public static final String EXTRA_GROUP = "dezz.status.widget.extra.SETTINGS_GROUP";
    public static final String EXTRA_SHOW_BACK = "dezz.status.widget.extra.SETTINGS_SHOW_BACK";
    private static final String TAG = "SettingsHub";
    private static final String EXPORT_FILE_PREFIX = "status-widget-settings-";
    private static final String EXPORT_MIME = "application/json";

    private static final class CategoryViews {
        final LinearLayout row;
        final TextView title;
        final ImageView icon;
        CategoryViews(LinearLayout row, TextView title, ImageView icon) {
            this.row = row;
            this.title = title;
            this.icon = icon;
        }
    }

    private Preferences preferences;
    private LinearLayout root, content, searchBox;
    private EditText search;
    private ImageView clearSearch;
    private ScrollView contentScroll, categoryScroll;
    private final Map<Group,Integer> scrollPositions = new EnumMap<>(Group.class);
    private final Map<Group, CategoryViews> categoryViews = new EnumMap<>(Group.class);
    @Nullable private AlertDialog permissionsDialog;
    private Group selectedGroup;
    private boolean splitPane, detailOpen, hasResumed, searching;
    private int textSize;
    private int resultScroll;
    private int generation;
    private String activeQuery = "";
    private final Runnable refreshSearch = () -> {
        renderContent();
        positionContent();
    };

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null || isFinishing() || isDestroyed()) return;
                // Read and validate first. The single confirmation below includes the actual changes.
                importSettings(uri);
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        RuntimeSnapshotPreferences.openingSettings();
        preferences = new Preferences(this);
        textSize = SettingsStyle.textSp(this);
        selectedGroup = Group.fromId(savedInstanceState == null
                ? getIntent().getStringExtra(EXTRA_GROUP) : savedInstanceState.getString("settings.group"));
        splitPane = SettingsResponsiveLayoutPolicy.useSplitPane(getResources().getConfiguration().screenWidthDp);
        detailOpen = savedInstanceState == null ? getIntent().hasExtra(EXTRA_GROUP)
                : savedInstanceState.getBoolean("settings.open");
        setContentView(buildScreen());
        SettingsBackNavigation.install(this, root, "Настройки Natro", this::navigateBack, splitPane ? searchBox : null);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { navigateBack(); }
        });
        root.getViewTreeObserver().addOnDrawListener(
                new android.view.ViewTreeObserver.OnDrawListener() {
                    private boolean recorded;

                    @Override public void onDraw() {
                        if (recorded) return;
                        recorded = true;
                        root.post(() -> {
                            if (root != null && root.getViewTreeObserver().isAlive()) {
                                root.getViewTreeObserver().removeOnDrawListener(this);
                            }
                            StatusWidgetApplication.notifyFirstUsefulSurface(
                                    SettingsHubActivity.this);
                        });
                    }
                });
        if (savedInstanceState != null) {
            for (Group g : Group.values()) scrollPositions.put(g, savedInstanceState.getInt("settings.scroll." + g.id));
            search.setText(savedInstanceState.getString("settings.search", ""));
            search.setSelection(search.length());
            resultScroll = savedInstanceState.getInt("settings.results");
            categoryScroll.post(() -> categoryScroll.scrollTo(0, savedInstanceState.getInt("settings.index")));
        } else if (splitPane) {
            categoryScroll.post(this::showSelection);
        }
        showPage();
        AppRuntimeBootstrap.run(this, preferences);
    }

    @Override protected void onResume() {
        super.onResume();
        if (hasResumed) {
            AppRuntimeBootstrap.reconcileServices(this, preferences);
            if (textSize != SettingsStyle.textSp(this)) {
                recreate();
                return;
            }
            SettingsAppearance.configure(this);
            showPage();
        }
        hasResumed = true;
        if (permissionsDialog != null && permissionsDialog.isShowing()) showPermissions();
    }

    private void rememberPosition() {
        if (contentScroll == null || !contentScroll.isShown()) return;
        if (searching) resultScroll = contentScroll.getScrollY();
        else scrollPositions.put(selectedGroup, contentScroll.getScrollY());
    }

    @Override protected void onPause() {
        rememberPosition();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        rememberPosition();
        state.putString("settings.group", selectedGroup.id);
        state.putString("settings.search", search.getText().toString());
        state.putBoolean("settings.open", detailOpen);
        state.putInt("settings.index", categoryScroll.getScrollY());
        state.putInt("settings.results", resultScroll);
        for (Group g : Group.values()) state.putInt("settings.scroll." + g.id, scrollPositions.getOrDefault(g, 0));
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        generation++;
        if (root != null) root.removeCallbacks(refreshSearch);
        AlertDialog dialog = permissionsDialog;
        permissionsDialog = null;
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        super.onDestroy();
    }

    @Override protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra(EXTRA_GROUP)) selectGroup(Group.fromId(intent.getStringExtra(EXTRA_GROUP)));
    }

    private void navigateBack() {
        hideKeyboard();
        if (search.length() > 0) {
            search.setText("");
        } else if (!splitPane && detailOpen) {
            rememberPosition();
            detailOpen = false;
            showPage();
            categoryScroll.post(this::showSelection);
        } else {
            finish();
        }
    }

    @NonNull
    public static Intent intent(@NonNull android.content.Context context, @NonNull Group group) {
        return new Intent(context, SettingsHubActivity.class)
                .putExtra(EXTRA_GROUP, group.id)
                .putExtra(EXTRA_SHOW_BACK, true);
    }

    private View buildScreen() {
        root = new LinearLayout(this);
        root.setOrientation(splitPane ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(SettingsStyle.background(this));
        SettingsStyle.keepTree(root);
        int width = getResources().getConfiguration().screenWidthDp;
        searchBox = buildSearch();
        SettingsStyle.keepTree(searchBox);
        if (splitPane) {
            searchBox.setLayoutParams(new LinearLayout.LayoutParams(dp(Math.min(560, width * 2 / 5)), wrap()));
        } else {
            LinearLayout.LayoutParams box = matchWrap();
            box.setMargins(dp(12), dp(2), dp(12), dp(8));
            root.addView(searchBox, box);
        }
        categoryScroll = new ScrollView(this);
        categoryScroll.setScrollbarFadingEnabled(true);
        LinearLayout categories = column();
        categories.setPadding(dp(12), dp(4), dp(12), dp(8));
        categoryScroll.addView(categories, new ScrollView.LayoutParams(match(), wrap()));
        for (Group group : Group.values()) categories.addView(categoryRow(group), matchWrap());
        root.addView(categoryScroll, splitPane
                ? new LinearLayout.LayoutParams(dp(SettingsResponsiveLayoutPolicy.sidebarWidthDp(width)), match())
                : new LinearLayout.LayoutParams(match(), 0, 1));
        contentScroll = new ScrollView(this);
        contentScroll.setFillViewport(true);
        content = column();
        content.setPadding(dp(splitPane ? 20 : 12), dp(6), dp(splitPane ? 22 : 12), dp(24));
        contentScroll.addView(content, new ScrollView.LayoutParams(match(), wrap()));
        root.addView(contentScroll, splitPane ? new LinearLayout.LayoutParams(0, match(), 1)
                : new LinearLayout.LayoutParams(match(), 0, 1));
        return root;
    }

    private LinearLayout buildSearch() {
        LinearLayout box = row();
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(SettingsStyle.rounded(this, SettingsStyle.surface(this), 14));
        ImageView glass = icon(R.drawable.ic_fluent_search, SettingsStyle.muted(this));
        box.addView(glass, new LinearLayout.LayoutParams(dp(48), dp(48)));
        search = new EditText(this);
        search.setBackground(null);
        search.setSingleLine(true);
        search.setTextSize(Math.max(18, textSize - 2));
        search.setTextColor(SettingsStyle.ink(this));
        search.setHintTextColor(SettingsStyle.muted(this));
        search.setHint("Поиск по настройкам");
        search.setPadding(0, 0, 0, 0);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, action, event) -> { hideKeyboard(); showPage(); return true; });
        box.addView(search, new LinearLayout.LayoutParams(0, dp(52), 1));
        clearSearch = icon(R.drawable.ic_fluent_dismiss, SettingsStyle.muted(this));
        clearSearch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        clearSearch.setFocusable(true);
        clearSearch.setContentDescription("Очистить поиск");
        clearSearch.setBackground(SettingsStyle.row(this, false));
        clearSearch.setVisibility(View.GONE);
        clearSearch.setOnClickListener(v -> { search.setText(""); hideKeyboard(); });
        box.addView(clearSearch, new LinearLayout.LayoutParams(dp(52), dp(52)));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearSearch.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                String next = s.toString().trim();
                if (next.equals(activeQuery)) return;
                if (!searching) rememberPosition();
                activeQuery = next;
                searching = !next.isEmpty();
                resultScroll = 0;
                generation++;
                root.removeCallbacks(refreshSearch);
                renderNavigationSelection();
                content.removeAllViews();
                if (searching) root.postDelayed(refreshSearch, 120);
                else showPage();
            }
        });
        return box;
    }

    private ImageView icon(int drawable, int tint) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(drawable);
        icon.setColorFilter(tint);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }

    private View categoryRow(Group group) {
        LinearLayout item = row();
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(14), dp(5), dp(10), dp(5));
        item.setMinimumHeight(dp(splitPane ? 50 : 64));
        item.setFocusable(true);
        item.setOnClickListener(v -> selectGroup(group));
        ImageView icon = icon(groupIcon(group), SettingsStyle.muted(this));
        item.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(32)));
        TextView title = text(group.title, Math.max(18, textSize - 1), Typeface.NORMAL);
        title.setPadding(dp(14), 0, 0, 0);
        item.addView(title, new LinearLayout.LayoutParams(0, wrap(), 1));
        if (!splitPane) item.addView(chevron());
        categoryViews.put(group, new CategoryViews(item, title, icon));
        return item;
    }

    private void selectGroup(Group group) {
        rememberPosition();
        selectedGroup = group;
        detailOpen = true;
        hideKeyboard();
        if (search.length() != 0) search.setText("");
        showPage();
        if (splitPane) showSelection();
    }

    private void showSelection() {
        View item = categoryViews.get(selectedGroup).row;
        if (item.getHeight() == 0) return;
        item.requestRectangleOnScreen(new android.graphics.Rect(0,0,item.getWidth(),item.getHeight()), true);
    }

    private void renderNavigationSelection() {
        boolean index = !splitPane && !detailOpen && !searching;
        categoryScroll.setVisibility(splitPane || index ? View.VISIBLE : View.GONE);
        contentScroll.setVisibility(index ? View.GONE : View.VISIBLE);
        for (Map.Entry<Group, CategoryViews> entry : categoryViews.entrySet()) {
            CategoryViews v = entry.getValue();
            boolean selected = splitPane && !searching && entry.getKey() == selectedGroup;
            v.row.setSelected(selected);
            v.row.setContentDescription(entry.getKey().title);
            v.row.setBackground(SettingsStyle.row(this, selected));
            v.title.setTextColor(selected ? SettingsStyle.accent(this) : SettingsStyle.ink(this));
            v.title.setTypeface(Typeface.create(selected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            v.icon.setColorFilter(selected ? SettingsStyle.accent(this) : SettingsStyle.muted(this));
        }
    }

    private void positionContent() {
        int request = ++generation;
        int y = searching ? resultScroll : scrollPositions.getOrDefault(selectedGroup, 0);
        contentScroll.post(() -> {
            if (request == generation) contentScroll.scrollTo(0, y);
        });
    }

    private void showPage() {
        root.removeCallbacks(refreshSearch);
        renderNavigationSelection();
        renderContent();
        positionContent();
    }

    private void heading(String label) {
        TextView title = text(label, textSize + 5, Typeface.BOLD);
        title.setPadding(dp(4), dp(6), 0, dp(14));
        ViewCompat.setAccessibilityHeading(title, true);
        content.addView(title, matchWrap());
    }

    private void renderContent() {
        content.removeAllViews();
        if (contentScroll.getVisibility() != View.VISIBLE) return;
        if (!searching) {
            heading(selectedGroup.title);
            List<Destination> entries = SettingsDestinationCatalog.forGroup(selectedGroup);
            for (int first = 0; first < entries.size();) {
                String section = entries.get(first).section;
                int end = first + 1;
                while (end < entries.size() && section.equals(entries.get(end).section)) end++;
                if (!section.isEmpty() && !section.equals(selectedGroup.title)) {
                    TextView caption = text(section, Math.max(18, textSize - 2), Typeface.BOLD);
                    caption.setTextColor(SettingsStyle.accent(this));
                    caption.setPadding(dp(5), first == 0 ? 0 : dp(20), 0, dp(9));
                    ViewCompat.setAccessibilityHeading(caption, true);
                    content.addView(caption, matchWrap());
                }
                content.addView(destinationCard(entries.subList(first, end), false), matchWrap());
                first = end;
            }
            return;
        }
        List<Destination> matches = SettingsDestinationCatalog.search(activeQuery);
        List<SettingsNestedSearch.Match> fields = SettingsNestedSearch.search(this, activeQuery);
        if (matches.isEmpty() && fields.isEmpty()) {
            heading("Ничего не найдено");
            content.addView(secondary("Попробуйте другое название или выберите раздел.", textSize), matchWrap());
            return;
        }
        if (!matches.isEmpty()) {
            heading("Разделы и экраны");
            content.addView(destinationCard(matches, true), matchWrap());
        }
        if (!fields.isEmpty()) {
            heading("Параметры");
            LinearLayout rows = listSurface();
            for (SettingsNestedSearch.Match field : fields) {
                if (rows.getChildCount() > 0) rows.addView(separator(), separatorLp());
                View item = listRow(field.label, field.owner(), "", false);
                item.setOnClickListener(v -> {
                    hideKeyboard();
                    try {
                        startActivity(editorIntent(field.destination)
                                .putExtra(SettingsAppearance.EXTRA_FOCUS, field.label)
                                .putExtra(SettingsSearchNavigator.EXTRA_ROUTE, field.route));
                    } catch (RuntimeException error) {
                        Toast.makeText(this, "Не удалось открыть редактор", Toast.LENGTH_SHORT).show();
                    }
                });
                rows.addView(item, matchWrap());
            }
            content.addView(rows, matchWrap());
        }
    }

    private LinearLayout listSurface() {
        LinearLayout rows = column();
        rows.setBackground(SettingsStyle.rounded(this, SettingsStyle.surface(this), 18));
        rows.setPadding(dp(4), dp(4), dp(4), dp(4));
        return rows;
    }

    private View destinationCard(List<Destination> destinations, boolean showGroup) {
        LinearLayout rows = listSurface();
        for (Destination d : destinations) {
            if (rows.getChildCount() != 0) rows.addView(separator(), separatorLp());
            if (!showGroup && SettingsDestinationCatalog.ACTION_APPEARANCE.equals(d.action)) {
                View controls = appearanceControls();
                controls.setTag(d.id);
                rows.addView(controls, matchWrap());
                continue;
            }
            View item = listRow(d.title, (showGroup ? d.group.title + "  ·  " : "") + d.subtitle,
                    summary(d.id), SettingsDestinationCatalog.ACTION_RESET.equals(d.action));
            item.setTag(d.id);
            item.setOnClickListener(v -> { hideKeyboard(); open(d); });
            rows.addView(item, matchWrap());
        }
        return rows;
    }

    private View listRow(String name, String description, String summary, boolean destructive) {
        LinearLayout item = row();
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setMinimumHeight(dp(82));
        item.setContentDescription(name + ". " + description + (summary.isEmpty() ? "" : ". " + summary));
        item.setPadding(dp(18), dp(12), dp(12), dp(12));
        item.setBackground(SettingsStyle.row(this, false));
        item.setFocusable(true);
        LinearLayout labels = column();
        TextView title = text(name, textSize, Typeface.NORMAL);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (destructive) title.setTextColor(color(R.color.settings_destructive));
        labels.addView(title, matchWrap());
        int secondarySize = Math.max(16, textSize - 3);
        if (!description.isEmpty()) labels.addView(secondary(description, secondarySize), topMargin(3));
        item.addView(labels, new LinearLayout.LayoutParams(0, wrap(), 1));
        if (!summary.isEmpty()) {
            TextView value = secondary(summary, secondarySize);
            if (getResources().getConfiguration().screenWidthDp < 1040) {
                value.setTextColor(SettingsStyle.accent(this));
                labels.addView(value, topMargin(3));
            } else {
                value.setMaxWidth(dp(300));
                value.setGravity(Gravity.END);
                value.setPadding(dp(14), 0, dp(14), 0);
                item.addView(value);
            }
        }
        if (!destructive) item.addView(chevron());
        return item;
    }

    private View chevron() {
        ImageView icon = icon(R.drawable.ic_settings_forward, SettingsStyle.muted(this));
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(40)));
        return icon;
    }

    /** Construct from the reviewed catalog only. Never forward incoming intent data or extras. */
    @NonNull Intent editorIntent(@NonNull Destination destination) {
        if (destination.activityClassName == null) throw new IllegalArgumentException(destination.id);
        Intent intent = new Intent().setClassName(this, destination.activityClassName);
        switch (destination.id) {
            case "home_clock": return intent.putExtra(PanelElementSettingsActivity.EXTRA_PANEL_ID, LauncherLayoutStore.CLOCK);
            case "home_elements": return intent.putExtra(PanelElementSettingsActivity.EXTRA_PANEL_ID, LauncherLayoutStore.APPS);
            case "home_climate": return intent.putExtra(ClimatePanelSettingsActivity.EXTRA_LAUNCHER_ONLY, true);
            case "navigator_map": return intent.putExtra(NavigatorWindowSettingsActivity.EXTRA_MAP, true);
            case "music_player": return intent.putExtra(MediaPanelSettingsActivity.EXTRA_PLAYER, true);
            case "builtin_styles": return intent.putExtra(PresetsActivity.EXTRA_BUILTIN_STYLES, true);
            default: return intent;
        }
    }

    private void open(@NonNull Destination destination) {
        if (destination.activityClassName != null) {
            try {
                startActivity(editorIntent(destination));
            } catch (RuntimeException error) {
                Log.e(TAG, "Cannot open " + destination.activityClassName, error);
                Toast.makeText(this, "Не удалось открыть раздел", Toast.LENGTH_LONG).show();
            }
            return;
        }
        String action = destination.action;
        if (SettingsDestinationCatalog.ACTION_APPEARANCE.equals(action)) {
            // Search can edit appearance in place without replacing its results.
            new SettingsDialogBuilder(this).plainContent().setTitle(destination.title)
                    .setView(appearanceControls()).setNegativeButton("Готово", null).show();
        } else if (SettingsDestinationCatalog.ACTION_PERMISSIONS.equals(action)) {
            showPermissions();
        } else if (SettingsDestinationCatalog.ACTION_EXPORT.equals(action)) {
            exportSettings();
        } else if (SettingsDestinationCatalog.ACTION_IMPORT.equals(action)) {
            importLauncher.launch(new String[]{EXPORT_MIME, "*/*"});
        } else if (SettingsDestinationCatalog.ACTION_RESET.equals(action)) {
            confirmReset();
        }
    }

    private View appearanceControls() {
        android.content.SharedPreferences prefs = SettingsAppearance.preferences(this);
        LinearLayout appearance = column();
        int gap = dp(18);
        appearance.setPadding(gap, dp(10), gap, dp(8));
        appearance.addView(text("Тема меню", textSize, Typeface.BOLD));
        RadioGroup modes = new RadioGroup(this);
        boolean compact = getResources().getConfiguration().screenWidthDp < 1140;
        modes.setOrientation(compact ? RadioGroup.VERTICAL : RadioGroup.HORIZONTAL);
        String[] labels = {"Как в системе", "Светлая", "Тёмная"};
        int[] values = {-1, 1, 2};
        for (int i = 0; i < values.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setId(4100 + i);
            option.setSaveEnabled(false);
            option.setText(labels[i]);
            option.setPaddingRelative(gap/2, 0, gap, 0);
            modes.addView(option);
            if (prefs.getInt("theme", -1) == values[i]) option.setChecked(true);
        }
        modes.setOnCheckedChangeListener((group, id) -> {
            if (id < 4100 || id > 4102 || prefs.getInt("theme",-1) == values[id - 4100]) return;
            prefs.edit().putInt("theme", values[id - 4100]).apply();
            recreate();
        });
        appearance.addView(modes);
        LinearLayout type = appearance;
        type.addView(text("Размер текста меню", textSize, Typeface.BOLD));
        SettingsSeekBar slider = new SettingsSeekBar(this, 18, 1, " sp");
        slider.setMax(8);
        slider.setProgress(SettingsStyle.textSp(this) - 18);
        type.addView(slider, new LinearLayout.LayoutParams(-1, SettingsStyle.dp(this, 56)));
        TextView sample = new TextView(this);
        sample.setText("Применяется сразу. Размер текста на HUD, приборной панели и виджетах не изменится.");
        sample.setTextSize(SettingsStyle.textSp(this));
        sample.setTextColor(SettingsStyle.muted(this));
        sample.setPadding(0, gap/2, 0, gap/2);
        SettingsStyle.keep(sample);
        type.addView(sample);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar, int n, boolean user) { sample.setTextSize(18+n); }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                int value = 18 + bar.getProgress();
                if (SettingsStyle.textSp(SettingsHubActivity.this) == value) return;
                prefs.edit().putInt("textSp", value).apply();
                recreate();
            }
        });
        SettingsAppearance.apply(this, appearance);
        return appearance;
    }

    private void showPermissions() {
        AlertDialog previous = permissionsDialog;
        permissionsDialog = null;
        if (previous != null && previous.isShowing()) previous.dismiss();

        LinearLayout page = column();
        page.setPadding(dp(20), dp(4), dp(20), 0);
        TextView explanation = secondary(
                "Зелёная отметка означает, что функция уже доступна. Нажмите на строку, "
                        + "чтобы открыть нужный системный экран.", 14);
        page.addView(explanation, bottomMargin(10));

        addPermissionButton(page, "Отображение поверх приложений",
                Permissions.checkOverlayPermission(this),
                () -> safeStart(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));
        addPermissionButton(page, "Доступ к уведомлениям",
                Permissions.isNotificationAccessGranted(this),
                () -> safeStart(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addPermissionButton(page, "Статистика использования приложений",
                Permissions.isUsageAccessGranted(this),
                () -> {
                    if (!SettingsLauncher.openUsageAccessSettings(this)) {
                        Toast.makeText(this, R.string.system_settings_not_available,
                                Toast.LENGTH_LONG).show();
                    }
                });
        boolean location = Permissions.checkForMissingForegroundPermissions(this).isEmpty()
                && Permissions.isBackgroundLocationGranted(this);
        addPermissionButton(page, "Местоположение, включая фон", location,
                () -> safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
        String component = new ComponentName(this, WidgetAccessibilityService.class)
                .flattenToString();
        addPermissionButton(page, "Служба специальных возможностей",
                Permissions.isAccessibilityServiceEnabled(this, component),
                () -> safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page, new ScrollView.LayoutParams(match(), wrap()));
        AlertDialog dialog = new SettingsDialogBuilder(this).plainContent()
                .setTitle("Доступы приложения")
                .setView(scroll)
                .setNegativeButton("Готово", (ignored, which) -> renderContent())
                .create();
        dialog.setOnDismissListener(ignored -> {
            if (permissionsDialog == dialog) permissionsDialog = null;
        });
        permissionsDialog = dialog;
        dialog.show();
    }

    private void addPermissionButton(@NonNull LinearLayout parent, @NonNull String title,
                                     boolean granted, @NonNull Runnable action) {
        MaterialButton button = new MaterialButton(this);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setText((granted ? "✓  " : "○  ") + title);
        SettingsStyle.button(button, false);
        button.setTextColor(granted ? color(R.color.settings_success) : themeTextColor());
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), wrap());
        lp.topMargin = dp(4);
        parent.addView(button, lp);
    }

    private void exportSettings() {
        try {
            String json = preferences.exportToJson();
            File exports = new File(getCacheDir(), "exports");
            if (!exports.exists() && !exports.mkdirs()) throw new IOException("mkdir");
            String fileName = EXPORT_FILE_PREFIX
                    + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date())
                    + ".json";
            File file = new File(exports, fileName);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(json.getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = androidx.core.content.FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", file);
            Intent send = new Intent(Intent.ACTION_SEND)
                    .setType(EXPORT_MIME)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_SUBJECT, fileName)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, getString(R.string.export_chooser_title)));
        } catch (Exception error) {
            Log.e(TAG, "Export failed", error);
            Toast.makeText(this, R.string.export_failed_toast, Toast.LENGTH_LONG).show();
        }
    }

    private boolean importingSettings;

    private void importSettings(@NonNull Uri uri) {
        if (importingSettings) return;
        importingSettings = true;
        new Thread(() -> {
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IOException("open");
                    dezz.status.widget.backup.BackupFiles.copy(input, bytes, 16L * 1024 * 1024);
                }
                String json = StandardCharsets.UTF_8.newDecoder()
                        .decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
                LegacySettingsImport plan = preferences.previewLegacyImport(json);
                runOnUiThread(() -> confirmLegacyImport(plan));
            } catch (Exception error) {
                runOnUiThread(() -> {
                    importingSettings = false;
                    if (isDestroyed() || isFinishing()) return;
                    Toast.makeText(this, "Не удалось проверить старый JSON. Настройки не изменены. "
                            + "Для файла .natrobackup откройте полную копию.", Toast.LENGTH_LONG).show();
                });
            }
        }, "natro-import-preview").start();
    }

    private void confirmLegacyImport(LegacySettingsImport plan) {
        importingSettings = false;
        if (isDestroyed() || isFinishing()) return;
        AlertDialog.Builder prompt = new SettingsDialogBuilder(this).plainContent()
                .setTitle("Импорт старого JSON")
                .setMessage("Новых параметров — " + plan.added + ", изменятся — " + plan.changed
                        + ", без изменений — " + plan.unchanged + ", защищённых пропущено — " + plan.excluded
                        + ".\n\nНастройки, которых нет в файле, останутся на месте. "
                        + "Секреты и привязки устройств не изменятся. "
                        + "Старый JSON не содержит пользовательских файлов."
                        + (plan.hasChanges() ? "\n\nДля возврата к прежним значениям сначала создайте полную копию." : ""));
        if (plan.hasChanges()) {
            prompt.setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton("Применить", (dialog, which) -> applyLegacyImport(plan));
        } else {
            prompt.setPositiveButton(android.R.string.ok, null);
        }
        prompt.show();
    }

    private void applyLegacyImport(LegacySettingsImport plan) {
        importingSettings = true;
        new Thread(() -> {
            boolean applied = plan.apply();
            runOnUiThread(() -> {
                importingSettings = false;
                if (isFinishing() || isDestroyed()) return;
                if (applied) refreshImportedSettings();
                else Toast.makeText(this, "Импорт не завершён. Проверьте настройки и откройте файл заново.",
                        Toast.LENGTH_LONG).show();
            });
        }, "natro-import-apply").start();
    }

    private void refreshImportedSettings() {
        WidgetService running = WidgetService.getInstance();
        if (running != null) {
            running.applyPreferences();
        } else {
            WidgetServiceStarter.startIfNeeded(this);
        }
        dezz.status.widget.driver.DriverPanelService.apply(this);
        dezz.status.widget.driver.PassengerPanelService.apply(this);
        dezz.status.widget.dim.DimMenuPanelService.apply(this);
        ClimatePanelService.apply(this);
        Toast.makeText(this, R.string.import_success_toast, Toast.LENGTH_SHORT).show();
        recreate();
    }

    private void confirmReset() {
        new SettingsDialogBuilder(this).plainContent()
                .setTitle(R.string.reset_settings_title)
                .setMessage(R.string.reset_settings_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.reset_settings_confirm,
                        (dialog, which) -> resetAllSettings())
                .show();
    }

    private void resetAllSettings() {
        SystemStatusBarContentPolicy.restoreBeforeReset(this, (success, detail) -> {
            if (!success) {
                String reason = detail == null || detail.trim().isEmpty()
                        ? getString(R.string.system_settings_not_available)
                        : detail.trim();
                Toast.makeText(this,
                        getString(R.string.stock_system_content_apply_failed, reason),
                        Toast.LENGTH_LONG).show();
                return;
            }
            finishResetAllSettings();
        });
    }

    private void finishResetAllSettings() {
        if (WidgetService.isRunning()) stopService(new Intent(this, WidgetService.class));
        dezz.status.widget.dim.DimMenuPanelService.stop(this);
        if (preferences.climatePanelEnabled.get()
                || new ScreenReservationStateStore(this).hasManagedReservation()) {
            ClimatePanelService.stopAndRestore(this);
        }
        preferences.resetAll();
        new AutomationStateStore(this).clearAll();
        Intent restart = new Intent(this, SettingsHubActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(restart);
        finish();
    }

    @NonNull
    private String summary(@NonNull String id) {
        switch (id) {
            case "status_widget":
                return preferences.widgetEnabled.get() ? "Включена" : "Выключена";
            case "status_smart_elements":
                return countLabel(jsonCount(preferences.haMainBricksJson.get()), "элемент");
            case "home_behavior":
                return isDefaultHome() ? "По умолчанию" : "Другой лаунчер";
            case "panel_floating_climate":
                return enabledLabel(preferences.climatePanelEnabled.get());
            case "panel_dim_menu":
                return enabledLabel(preferences.dimMenuPanelEnabled.get());
            case "panel_popup":
                return enabledLabel(preferences.popupEnabled.get());
            case "connector_ha": {
                HaApiController controller = HaApiController.active();
                return exactConnectorLabel(preferences.haApiEnabled.get(),
                        controller != null && controller.isOnline());
            }
            case "connector_sprut":
                return exactConnectorLabel(preferences.sprutEnabled.get(),
                        SprutHubController.isSynced());
            case "connector_mqtt":
                return preferences.mqttEnabled.get()
                        ? (MqttController.isConnected() ? "Подключено" : "Включено")
                        : "Выключено";
            case "connector_phone": {
                if (!preferences.phoneConnectorEnabled.get()) return "Выключено";
                String address = preferences.phoneDeviceAddress.get().trim();
                return address.isEmpty() ? "Выберите iPhone"
                        : "Включено · " + PhoneConnectorSettingsActivity.maskedAddress(address);
            }
            case "automation_visual":
                return countLabel(jsonCount(preferences.localScenariosJson.get()), "сценарий");
            case "automation_intent":
                return countLabel(jsonCount(preferences.intentActionRulesJson.get()), "команда");
            case "app_permissions":
                int missing = missingPermissionCount();
                return missing == 0 ? "Всё настроено" : "Не настроено: " + missing;
            case "app_about":
                return VersionGetter.getAppVersionName(this);
            default:
                return "";
        }
    }

    private int visiblePanelCount() {
        int count = 0;
        if (preferences.launcherAppsVisible.get()) count++;
        if (preferences.launcherMediaVisible.get()) count++;
        if (preferences.launcherClockVisible.get()) count++;
        if (preferences.launcherNavigationVisible.get()
                || preferences.launcherFavoriteRoutesVisible.get()) count++;
        if (preferences.launcherActionsVisible.get()) count++;
        if (preferences.launcherClimateVisible.get()) count++;
        if (preferences.launcherVehicleInfoVisible.get()) count++;
        if (preferences.launcherInformationVisible.get()
                && new InformationPanelConfigStore(preferences).load().hasEnabledItems()) {
            count++;
        }
        return count;
    }

    /**
     * Keeps the actions card honest about both visibility layers: the outer HOME panel can be
     * hidden while all of its saved shortcuts remain intact, and individual shortcuts can be
     * disabled without being deleted.
     */
    @NonNull
    static String actionsPanelSummary(boolean panelVisible, @Nullable String raw) {
        if (!panelVisible) return "Скрыта";
        int enabled = 0;
        int total = 0;
        if (raw != null && !raw.trim().isEmpty()) {
            try {
                JSONArray items = new JSONObject(raw).optJSONArray("items");
                if (items != null) {
                    for (int index = 0; index < items.length(); index++) {
                        JSONObject item = items.optJSONObject(index);
                        if (item == null) continue;
                        total++;
                        if (item.optBoolean("enabled", true)) enabled++;
                    }
                }
            } catch (Exception ignored) {
                // A broken/imported document is reported as an empty set; the shortcut store owns
                // recovery and must remain the only component allowed to change persisted data.
            }
        }
        return "Включено: " + enabled + " из " + total;
    }

    private int missingPermissionCount() {
        int count = 0;
        if (!Permissions.checkOverlayPermission(this)) count++;
        if (!Permissions.isNotificationAccessGranted(this)) count++;
        if (!Permissions.isUsageAccessGranted(this)) count++;
        if (!Permissions.checkForMissingForegroundPermissions(this).isEmpty()
                || !Permissions.isBackgroundLocationGranted(this)) count++;
        String component = new ComponentName(this, WidgetAccessibilityService.class)
                .flattenToString();
        if (!Permissions.isAccessibilityServiceEnabled(this, component)) count++;
        return count;
    }

    private boolean isDefaultHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo result = getPackageManager().resolveActivity(
                    home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return result != null && result.activityInfo != null
                    && getPackageName().equals(result.activityInfo.packageName);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static int jsonCount(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) return 0;
        try {
            String value = raw.trim();
            if (value.startsWith("[")) return new JSONArray(value).length();
            JSONObject object = new JSONObject(value);
            String[] arrays = {"items", "rules", "routes", "overlays", "scenarios"};
            for (String key : arrays) {
                JSONArray array = object.optJSONArray(key);
                if (array != null) return array.length();
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    @NonNull
    private static String countLabel(int count, @NonNull String singular) {
        if (count == 0) return "Не настроено";
        if ("элемент".equals(singular)) return count + " элем.";
        if ("приложение".equals(singular)) return count + " прил.";
        if ("сценарий".equals(singular)) return count + " сцен.";
        if ("команда".equals(singular)) return count + " ком.";
        return count + " шт.";
    }

    @NonNull
    private static String enabledLabel(boolean enabled) {
        return enabled ? "Показывается" : "Скрыта";
    }

    @NonNull
    private static String exactConnectorLabel(boolean enabled, boolean connected) {
        if (!enabled) return "Выключено";
        return connected ? "Подключено" : "Включено";
    }

    private void safeStart(@NonNull Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException error) {
            Toast.makeText(this, R.string.system_settings_not_available,
                    Toast.LENGTH_LONG).show();
        }
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (manager != null) manager.hideSoftInputFromWindow(focused.getWindowToken(), 0);
        focused.clearFocus();
    }

    @DrawableRes
    private int groupIcon(@NonNull Group group) {
        switch (group) {
            case HOME: return R.drawable.ic_fluent_home;
            case HUD: return R.drawable.ic_settings_projection;
            case DRIVER: return R.drawable.ic_settings_gauge;
            case PANELS: return R.drawable.ic_fluent_panel_left;
            case NAVIGATION_MEDIA: return R.drawable.ic_fluent_navigation;
            case VEHICLE: return R.drawable.ic_fluent_vehicle_car;
            case PHONE: return R.drawable.ic_fluent_phone;
            case SMART_HOME: return R.drawable.ic_fluent_home_heart;
            case PASSENGER: return R.drawable.ic_fluent_home_person;
            default: return R.drawable.ic_fluent_settings;
        }
    }

    @NonNull
    private View separator() {
        View value = new View(this);
        value.setBackgroundColor(color(R.color.settings_separator));
        return value;
    }

    @NonNull
    private LinearLayout.LayoutParams separatorLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(match(), dp(1));
        lp.leftMargin = lp.rightMargin = dp(18);
        return lp;
    }

    @NonNull
    private TextView text(@NonNull String value, float size, int style) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(themeTextColor());
        view.setTypeface(view.getTypeface(), style);
        return view;
    }

    @NonNull
    private TextView secondary(@NonNull String value, float size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color(R.color.settings_secondary_text));
        return view;
    }

    @NonNull private LinearLayout column() {
        LinearLayout value = new LinearLayout(this);
        value.setOrientation(LinearLayout.VERTICAL);
        return value;
    }

    @NonNull private LinearLayout row() {
        LinearLayout value = new LinearLayout(this);
        value.setOrientation(LinearLayout.HORIZONTAL);
        return value;
    }

    @NonNull
    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(match(), wrap());
    }

    @NonNull
    private LinearLayout.LayoutParams topMargin(int dp) {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = this.dp(dp);
        return lp;
    }

    @NonNull
    private LinearLayout.LayoutParams bottomMargin(int dp) {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = this.dp(dp);
        return lp;
    }

    private int color(int id) {
        return ContextCompat.getColor(this, id);
    }

    private int themeTextColor() {
        return SettingsStyle.ink(this);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int match() {
        return ViewGroup.LayoutParams.MATCH_PARENT;
    }

    private static int wrap() {
        return ViewGroup.LayoutParams.WRAP_CONTENT;
    }
}
