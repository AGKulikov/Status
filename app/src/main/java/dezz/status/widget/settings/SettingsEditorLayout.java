/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.*;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import dezz.status.widget.R;
import java.util.*;

/** One scrollable form. Section navigation is always above it, never another side menu. */
public final class SettingsEditorLayout extends LinearLayout {
    public static final String CONTROL_ROW_TAG = "natro.settings.numeric.row";
    public static final String PREVIEW_TAG = "natro.settings.preview";
    public static final String FIELD_GROUP_TAG = "natro.settings.field.group";
    private static final String FORM_TAG = "natro.settings.form";
    private static final String NAVIGATION_TAG = "natro.settings.tabs";
    private final View scroll;
    private final LinearLayout form;
    private final String owner;
    private final String screen;
    private final LinearLayout navigation;
    private final LinearLayout bar;
    private final HorizontalScrollView tabs;
    private final View previewPane;
    private final Button previewButton;
    private final Map<SettingsSection, Button> buttons = new EnumMap<>(SettingsSection.class);
    private final Map<SettingsSection, String> titles = new EnumMap<>(SettingsSection.class);
    private final List<FieldGroup> groups = new ArrayList<>();
    private final Map<SettingsSection, Integer> positions = new EnumMap<>(SettingsSection.class);
    private final EnumSet<SettingsSection> available = EnumSet.noneOf(SettingsSection.class);
    private SettingsSection selected;
    private boolean inlinePreview, revealTab, restorePosition;
    private View target;

    private static final class Anchor {
        final SettingsSection section;
        final String title;
        Anchor(SettingsSection section, String title) { this.section = section; this.title = title; }
    }

    /** Explicit boundaries keep dependent controls together regardless of language. */
    public static <T extends View> T section(T view, SettingsSection section) {
        return section(view, section, section.title);
    }

    public static <T extends View> T section(T view, SettingsSection section, String title) {
        view.setTag(R.id.settings_editor_section, new Anchor(section, title));
        return view;
    }

    /** Empty lists need the full width. Keep the live canvas attached for subsequent additions. */
    public static void setPreviewAvailable(View preview, boolean available) {
        if (preview == null) return;
        boolean wasAvailable = !Boolean.FALSE.equals(preview.getTag(R.id.settings_editor_preview_available));
        if (available == wasAvailable) return;
        preview.setTag(R.id.settings_editor_preview_available, available);
        preview.requestLayout();
    }

    public static boolean isNavigation(View view) {
        return NAVIGATION_TAG.equals(view.getTag());
    }

    private static final class FieldGroup extends LinearLayout {
        final SettingsSection section;
        FieldGroup(Context context, SettingsSection section) {
            super(context);
            this.section = section;
            setOrientation(VERTICAL);
            setTag(FIELD_GROUP_TAG);
        }

        boolean populated() {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() != VISIBLE) continue;
                // An empty dynamic list will rejoin its section after its rows load.
                if (child instanceof LinearLayout && ((LinearLayout) child).getChildCount() == 0
                        && !child.isClickable() && child.getMinimumHeight() == 0) continue;
                return true;
            }
            return false;
        }
    }

    private SettingsEditorLayout(Context context, View scroll, LinearLayout form, String owner) {
        super(context);
        this.scroll = scroll;
        this.form = form;
        this.owner = owner;
        // Only the root editor follows the screen policy. A nested editor has its own anchors.
        screen = owner.contains(":") ? "" : owner.replaceFirst("(?:\\.[0-9]+)+$", "")
                .replace("dezz.status.widget.", "").replace("shade.", "");
        setOrientation(VERTICAL);
        setTag(FORM_TAG);
        setBackgroundColor(SettingsStyle.background(context));
        try {
            selected = SettingsSection.valueOf(SettingsAppearance.preferences(context)
                    .getString("editor." + owner + ".section", "MAIN"));
        } catch (IllegalArgumentException ignored) { selected = SettingsSection.MAIN; }

        bar = new LinearLayout(context);
        bar.setTag(NAVIGATION_TAG);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(4), dp(8), dp(6));
        tabs = new HorizontalScrollView(context);
        tabs.setHorizontalScrollBarEnabled(true);
        tabs.setScrollbarFadingEnabled(false);
        tabs.setHorizontalFadingEdgeEnabled(true);
        tabs.setFadingEdgeLength(dp(14));
        navigation = new LinearLayout(context);
        navigation.setGravity(Gravity.CENTER_VERTICAL);
        navigation.setPadding(0, 0, 0, dp(4));
        for (SettingsSection section : SettingsSection.values()) {
            Button button = new Button(context);
            LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            params.setMarginEnd(dp(6));
            navigation.addView(button, params);
            buttons.put(section, button);
            button.setOnClickListener(v -> select(section));
        }
        tabs.addView(navigation);
        bar.addView(tabs, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        previewPane = takePreview(form);
        previewButton = new Button(context);
        SettingsStyle.button(previewButton, false);
        previewButton.setSingleLine();
        previewButton.setOnClickListener(v -> {
            if (previewPane instanceof SettingsPreviewView) previewPane.performClick();
            else {
                // A real interactive preview must be attached and measured before it can draw.
                inlinePreview = !inlinePreview;
                requestLayout();
            }
        });
        bar.addView(previewButton, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout body = new LinearLayout(context);
        body.addView(scroll, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        if (previewPane != null) body.addView(previewPane, new LayoutParams(0, LayoutParams.MATCH_PARENT));
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        organize();
        restorePosition = true;
    }

    /** Expand the actual, interactive preview instead of taking a snapshot of it. */
    public static void showExpandedPreview(android.app.Activity activity) {
        expand(activity.findViewById(android.R.id.content));
    }

    private static boolean expand(View current) {
        if (current instanceof SettingsEditorLayout) {
            SettingsEditorLayout editor = (SettingsEditorLayout) current;
            if (editor.previewPane != null && !Boolean.FALSE.equals(
                    editor.previewPane.getTag(R.id.settings_editor_preview_available))) {
                if (editor.previewPane instanceof SettingsPreviewView) return editor.previewPane.performClick();
                editor.inlinePreview = true;
                editor.requestLayout();
                return true;
            }
        }
        if (current instanceof ViewGroup && current.getVisibility() == VISIBLE) {
            ViewGroup group = (ViewGroup) current;
            for (int i = 0; i < group.getChildCount(); i++) if (expand(group.getChildAt(i))) return true;
        }
        return false;
    }

    private static View takePreview(LinearLayout form) {
        for (int i = 0; i < form.getChildCount(); i++) {
            View child = form.getChildAt(i);
            if (!PREVIEW_TAG.equals(child.getTag())) continue;
            form.removeViewAt(i);
            return child;
        }
        return null;
    }

    private boolean withinSplit() {
        for (ViewParent p = getParent(); p instanceof View; p = p.getParent()) {
            if (((View) p).getId() == android.R.id.content) break;
            if (p instanceof LinearLayout && ((LinearLayout) p).getOrientation() == HORIZONTAL
                    && ((LinearLayout) p).getChildCount() > 1) return true;
        }
        return false;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        // Forms may replace their children on selection or change conditional visibility.
        // Observe the form here, avoiding a window-global listener retained after a rebuild.
        if (needsOrganization()) organize();
        else refreshSections(false);
        int width = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
        int widthDp = (int) (width / getResources().getDisplayMetrics().density);
        boolean hasPreview = previewPane != null
                && !Boolean.FALSE.equals(previewPane.getTag(R.id.settings_editor_preview_available));
        int previewWidth = !hasPreview ? 0 : dp(SettingsResponsiveLayoutPolicy
                .editorPreviewWidthDp(widthDp, withinSplit()));
        if (previewWidth > 0) {
            // Direct-manipulation canvases can ask for a wider stage than a passive sample.
            previewWidth = Math.max(previewWidth, Math.min(width - dp(640), previewPane.getMinimumWidth()));
        }
        boolean compact = hasPreview && previewWidth == 0;
        if (!hasPreview) inlinePreview = false;
        if (previewPane != null) {
            previewPane.getLayoutParams().width = inlinePreview ? LayoutParams.MATCH_PARENT : previewWidth;
            previewPane.setVisibility(previewWidth > 0 || inlinePreview ? VISIBLE : GONE);
            scroll.setVisibility(inlinePreview ? GONE : VISIBLE);
            if (compact || inlinePreview) updatePreviewButton(widthDp);
        }
        previewButton.setVisibility(compact || inlinePreview ? VISIBLE : GONE);
        tabs.setVisibility(available.size() > 1 ? VISIBLE : GONE);
        bar.setVisibility(available.size() > 1 || compact || inlinePreview ? VISIBLE : GONE);
        super.onMeasure(widthSpec, heightSpec);
    }

    private void updatePreviewButton(int widthDp) {
        String label = inlinePreview ? "К настройкам" : "Открыть предпросмотр";
        boolean icon = widthDp < 700 && available.size() > 1;
        String text = icon ? "" : label;
        if (label.equals(previewButton.getContentDescription()) && text.contentEquals(previewButton.getText())) return;
        previewButton.setText(text);
        previewButton.setContentDescription(label);
        previewButton.setTooltipText(label);
        Drawable eye = icon ? ContextCompat.getDrawable(getContext(),
                inlinePreview ? R.drawable.ic_fluent_eye_off : R.drawable.ic_fluent_eye) : null;
        if (eye != null) eye.mutate().setTint(SettingsStyle.accent(getContext()));
        previewButton.setCompoundDrawablesRelativeWithIntrinsicBounds(eye, null, null, null);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if ((revealTab || changed) && tabs.getVisibility() == VISIBLE) {
            Button tab = buttons.get(selected);
            tabs.scrollTo(tab.getLeft() - (tabs.getWidth() - tab.getWidth()) / 2, 0);
            revealTab = false;
        }
        if (inlinePreview) return;
        if (target != null) {
            // GONE pages have no reliable rectangle until the newly selected page is laid out.
            if (isDescendant(form, target)) {
                Rect rect = new Rect();
                target.getDrawingRect(rect);
                form.offsetDescendantRectToMyCoords(target, rect);
                scroll.scrollTo(0, Math.max(0, form.getTop() + rect.top - dp(16)));
            }
            target = null;
        } else if (restorePosition) {
            Integer position = positions.get(selected);
            scroll.scrollTo(0, position != null ? position : SettingsAppearance.preferences(getContext())
                    .getInt("editor." + owner + "." + selected.name(), 0));
        }
        restorePosition = false;
    }

    private static boolean isDescendant(View ancestor, View child) {
        for (ViewParent p = child.getParent(); p != null; p = p.getParent()) if (p == ancestor) return true;
        return false;
    }

    /** Only explicit vertical forms are transformed. Existing canvases and navigation stay intact. */
    public static View wrap(Context context, View content, String owner) {
        LinearLayout form = formOf(content);
        return form == null ? content : new SettingsEditorLayout(context, content, form, owner);
    }

    private static LinearLayout formOf(View content) {
        if (!(content instanceof ScrollView) && !(content instanceof NestedScrollView)) return null;
        ViewGroup scroller = (ViewGroup) content;
        if (scroller.getChildCount() != 1 || !(scroller.getChildAt(0) instanceof LinearLayout)) return null;
        LinearLayout form = (LinearLayout) scroller.getChildAt(0);
        if (form.getOrientation() != VERTICAL || PREVIEW_TAG.equals(form.getTag())) return null;
        if (form.getChildCount() >= 4) return form;
        for (int i = 0; i < form.getChildCount(); i++)
            if (form.getChildAt(i).getTag(R.id.settings_editor_section) instanceof Anchor) return form;
        return null;
    }

    public static void install(View root, String owner) {
        if (!(root instanceof ViewGroup) || root instanceof SettingsEditorLayout
                || PREVIEW_TAG.equals(root.getTag()) || isNavigation(root)
                || root.getClass().getName().startsWith("dezz.")
                && !root.getClass().getName().contains("Settings")) return;
        ViewGroup parent = (ViewGroup) root;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (PREVIEW_TAG.equals(child.getTag())) continue;
            LinearLayout form = formOf(child);
            String key = owner + "." + i;
            if (form == null) {
                install(child, key);
                continue;
            }
            ViewGroup.LayoutParams params = child.getLayoutParams();
            parent.removeViewAt(i);
            parent.addView(new SettingsEditorLayout(root.getContext(), child, form, key), i, params);
        }
    }

    private boolean needsOrganization() {
        if (form.getChildCount() != groups.size()) return true;
        for (int i = 0; i < groups.size(); i++) if (form.getChildAt(i) != groups.get(i)) return true;
        return false;
    }

    /** Fold short workflows into a continuous form. Preserve the actual controls, draft and preview. */
    private SettingsSection pageFor(SettingsSection raw) {
        switch (screen) {
            case "LauncherSettingsActivity": case "PassengerLauncherSettingsActivity":
            case "DriverFavoritesSettingsActivity": case "PassengerFavoritesSettingsActivity":
            case "SystemShadeSettingsActivity": case "FavoriteRoutesSettingsActivity":
            case "ScenarioSettingsActivity": case "IntentScenarioSettingsActivity":
            case "LiveActivityApnsSettingsActivity": case "MqttSettingsActivity":
                return SettingsSection.MAIN;
            case "DriverPanelSettingsActivity": case "PassengerPanelSettingsActivity":
            case "ClimatePanelSettingsActivity": case "NavigationPanelSettingsActivity":
            case "LauncherShortcutSettingsActivity":
                return raw == SettingsSection.CONTENT ? SettingsSection.MAIN : raw;
            case "DimMenuPanelSettingsActivity":
                if (raw == SettingsSection.POSITION) return SettingsSection.APPEARANCE;
                if (raw == SettingsSection.CONTENT) return SettingsSection.MAIN;
                break;
            case "MediaPanelSettingsActivity":
                if (raw == SettingsSection.CONTENT) return SettingsSection.MAIN;
                if (raw == SettingsSection.ADVANCED) return SettingsSection.APPEARANCE;
                break;
            case "VisualBrickEditorActivity":
                if (raw == SettingsSection.CONTENT || raw == SettingsSection.ADVANCED) return SettingsSection.MAIN;
                break;
        }
        return raw;
    }

    private String pageTitle(SettingsSection page) {
        if (page == SettingsSection.MAIN) {
            switch (screen) {
                case "DriverPanelSettingsActivity": case "PassengerPanelSettingsActivity":
                case "ClimatePanelSettingsActivity": return "Кнопки";
                case "DimMenuPanelSettingsActivity": return "Пункты";
                case "LauncherShortcutSettingsActivity": return "Плитки";
                case "NavigationPanelSettingsActivity": return "Элементы";
                case "MediaPanelSettingsActivity": return "Содержимое";
                case "VisualBrickEditorActivity": return "Данные и правила";
                case "PhoneConnectorSettingsActivity": return "Подключение";
            }
        }
        if (page == SettingsSection.BEHAVIOR && "DimMenuPanelSettingsActivity".equals(screen)) return "Управление";
        if (page == SettingsSection.BEHAVIOR && "PhoneConnectorSettingsActivity".equals(screen)) return "Заряд и передача данных";
        if (page == SettingsSection.ADVANCED && "PhoneConnectorSettingsActivity".equals(screen)) return "Диагностика и APNs";
        if (page == SettingsSection.POSITION && "LauncherShortcutSettingsActivity".equals(screen)) return "Раскладка";
        return titles.getOrDefault(page, page.title);
    }

    private void organize() {
        List<View> controls = new ArrayList<>();
        for (int i = 0; i < form.getChildCount(); i++) {
            View child = form.getChildAt(i);
            if (child instanceof FieldGroup) {
                FieldGroup group = (FieldGroup) child;
                while (group.getChildCount() > 0) {
                    View field = group.getChildAt(0);
                    group.removeViewAt(0);
                    controls.add(field);
                }
            } else controls.add(child);
        }
        form.removeAllViews();
        groups.clear();
        titles.clear();
        SettingsSection section = SettingsSection.MAIN;
        Anchor explicit = null;
        FieldGroup last = null;
        for (View control : controls) {
            Object anchor = control.getTag(R.id.settings_editor_section);
            if (anchor instanceof Anchor) {
                explicit = (Anchor) anchor;
                titles.put(explicit.section, explicit.title);
            }
            boolean input = control instanceof EditText || control instanceof Spinner
                    || control instanceof SeekBar || CONTROL_ROW_TAG.equals(control.getTag());
            if (last == null || !input || anchor != null) {
                section = explicit != null ? explicit.section
                        : SettingsEditorCatalog.section(getContext(), label(control), section);
                last = new FieldGroup(getContext(), pageFor(section));
                LayoutParams row = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                row.bottomMargin = dp(8);
                form.addView(last, row);
                groups.add(last);
            }
            ViewGroup.LayoutParams params = control.getLayoutParams();
            if (params instanceof LayoutParams) {
                LayoutParams lp = (LayoutParams) params;
                if (lp.height == 0 && lp.weight > 0) { lp.height = LayoutParams.WRAP_CONTENT; lp.weight = 0; }
            }
            last.addView(control, params == null
                    ? new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT) : params);
        }
        for (FieldGroup group : groups) {
            View child = group.getChildAt(0);
            // Do not put another card around a card, an action button or a standalone heading.
            if (group.getChildCount() > 1 || child instanceof CompoundButton
                    || (child instanceof ViewGroup && child.getBackground() == null)) {
                group.setPadding(dp(14), dp(8), dp(14), dp(8));
                group.setBackground(SettingsStyle.rounded(getContext(), SettingsStyle.surface(getContext()), 14));
            }
        }
        refreshSections(true);
    }

    private void refreshSections(boolean force) {
        EnumSet<SettingsSection> next = EnumSet.noneOf(SettingsSection.class);
        for (FieldGroup group : groups) if (group.populated()) next.add(group.section);
        if (!next.contains(selected) && !next.isEmpty()) {
            positions.put(selected, scroll.getScrollY());
            selected = next.iterator().next();
            restorePosition = true;
        }
        if (force || !available.equals(next)) {
            available.clear();
            available.addAll(next);
            for (Map.Entry<SettingsSection, Button> entry : buttons.entrySet()) {
                SettingsSection section = entry.getKey();
                Button button = entry.getValue();
                button.setVisibility(available.contains(section) ? VISIBLE : GONE);
                button.setText(pageTitle(section));
                SettingsStyle.tab(button, section == selected);
            }
            revealTab = true;
        }
        for (FieldGroup group : groups)
            group.setVisibility(group.section == selected && group.populated() ? VISIBLE : GONE);
    }

    private void select(SettingsSection section) {
        inlinePreview = false;
        target = null;
        if (section != selected) {
            positions.put(selected, scroll.getScrollY());
            selected = section;
            restorePosition = true;
            refreshSections(true);
        }
        revealTab = true;
        requestLayout();
    }

    public static void showField(View field) {
        for (ViewParent p = field.getParent(); p != null; p = p.getParent()) {
            if (p instanceof SettingsEditorLayout) {
                ((SettingsEditorLayout) p).reveal(field);
                return;
            }
        }
    }

    public void reveal(View field) {
        if (needsOrganization()) organize();
        for (ViewParent p = field.getParent(); p != null; p = p.getParent()) {
            if (p instanceof FieldGroup) {
                select(((FieldGroup) p).section);
                target = field;
                return;
            }
        }
    }

    @Override protected void onDetachedFromWindow() {
        positions.put(selected, scroll.getScrollY());
        SharedPreferences.Editor editor = SettingsAppearance.preferences(getContext()).edit();
        editor.putString("editor." + owner + ".section", selected.name());
        for (Map.Entry<SettingsSection, Integer> position : positions.entrySet())
            editor.putInt("editor." + owner + "." + position.getKey().name(), position.getValue());
        editor.apply();
        super.onDetachedFromWindow();
    }

    private static String label(View view) {
        if (view instanceof EditText || view instanceof Spinner || view instanceof SeekBar
                || CONTROL_ROW_TAG.equals(view.getTag()) || PREVIEW_TAG.equals(view.getTag())) return "";
        if (view instanceof TextView) return ((TextView) view).getText().toString();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                String text = label(group.getChildAt(i));
                if (!text.isEmpty()) return text;
            }
        }
        return "";
    }

    private int dp(int value) { return SettingsStyle.dp(getContext(), value); }
}
