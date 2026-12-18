/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import dezz.status.widget.R;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

/** Applies the settings theme to existing and newly inserted form controls, never to the user's preview. */
public final class SettingsAppearance {
    public static final String PREFS = "natro_settings_ui_v1";
    public static final String EXTRA_FOCUS = "dezz.status.widget.SETTINGS_FOCUS_TEXT";
    private static final Set<View> attached = Collections.newSetFromMap(new WeakHashMap<>());

    private SettingsAppearance() {}

    public static SharedPreferences preferences(Context context) {
        return dezz.status.widget.backup.BackupPreferences.open(context, PREFS, Context.MODE_PRIVATE);
    }

    public static void configure(AppCompatActivity activity) {
        int mode = preferences(activity).getInt("theme", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        if (mode != -1 && mode != 1 && mode != 2) mode = -1;
        activity.getDelegate().setLocalNightMode(mode);
    }

    public static void attach(AppCompatActivity activity) {
        View root = activity.findViewById(android.R.id.content);
        if (root == null || !attached.add(root)) return;
        observe(activity, root);
        root.post(() -> {
            if (!activity.isDestroyed()) SettingsSearchNavigator.open(activity, root);
        });
    }

    /** Global layout includes fields added by adapters, late catalog loads and dialog callbacks. */
    static void observe(Context context, View root) {
        int textSp = SettingsStyle.textSp(context);
        apply(context, root, textSp);
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> apply(context, root, textSp));
    }

    public static void apply(Context context, View view) {
        apply(context, view, SettingsStyle.textSp(context));
    }

    private static void apply(Context context, View view, int textSp) {
        if (SettingsEditorLayout.PREVIEW_TAG.equals(view.getTag()) || SettingsStyle.protectedTree(view)) return;
        if (!SettingsStyle.styled(view)) {
            String name = view.getClass().getName();
            if (name.startsWith("dezz.") && !name.contains("Settings") && !name.contains("OptionalColor")) return;
            SettingsStyle.keep(view);
            if (view instanceof TextView) {
                styleText(context, (TextView) view, textSp);
            } else if (view instanceof SeekBar) {
                SeekBar slider = (SeekBar) view;
                ColorStateList tint = SettingsStyle.label(context, SettingsStyle.accent(context));
                slider.setThumbTintList(tint);
                slider.setProgressTintList(tint);
                slider.setProgressBackgroundTintList(ColorStateList.valueOf(SettingsStyle.border(context)));
                slider.setMinimumHeight(SettingsStyle.dp(context, 52));
            } else if (view instanceof Spinner) {
                view.setMinimumHeight(SettingsStyle.dp(context, 52));
                view.setBackgroundTintList(ColorStateList.valueOf(SettingsStyle.accent(context)));
            } else if (view instanceof ViewGroup) {
                surface(context, (ViewGroup) view);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) apply(context, group.getChildAt(i), textSp);
        }
    }

    private static void surface(Context c, ViewGroup view) {
        // Preserve preview mattes, custom swatches, form dividers and app-specific artwork.
        if (view.getBackground() instanceof ColorDrawable) {
            int color = ((ColorDrawable) view.getBackground()).getColor();
            if (Color.alpha(color) == 255 && neutral(color) && color != SettingsStyle.surface(c)
                    && !(view instanceof FrameLayout && color == Color.BLACK)) {
                view.setBackgroundColor(SettingsStyle.background(c));
            }
        } else if (view instanceof LinearLayout && view.getBackground() instanceof GradientDrawable) {
            GradientDrawable shape = (GradientDrawable) view.getBackground();
            ColorStateList colors = shape.getColor();
            if (colors != null && !colors.isStateful()) {
                int color = colors.getDefaultColor();
                if (color == 0xFF202124 || color == 0xFFF5F5F5 || color == 0xFF1C1C1E) {
                    view.setBackground(SettingsStyle.rounded(c, SettingsStyle.surface(c), 16));
                }
            }
        }
    }

    private static void styleText(Context c, TextView text, int textSp) {
        int original = text.getCurrentTextColor();
        float sp = text.getTextSize() / c.getResources().getDisplayMetrics().scaledDensity;
        ViewGroup.LayoutParams params = text.getLayoutParams();
        boolean action = text instanceof Button && !(text instanceof CompoundButton);
        boolean control = action || text instanceof CompoundButton || text instanceof EditText;
        if (params != null && params.height > 0 && params.height < SettingsStyle.dp(c, control ? 52 : 40)) {
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            text.setLayoutParams(params);
        }
        if (action) {
            separateActions(text);
            int danger = ContextCompat.getColor(c, R.color.settings_destructive);
            boolean destructive = original == 0xFFFF453A || original == danger;
            SettingsStyle.action((Button) text, !destructive && text.getId() == android.R.id.button1,
                    false, false, textSp);
            if (destructive) text.setTextColor(SettingsStyle.label(c, danger));
            return;
        }
        if (sp < textSp) text.setTextSize(textSp);
        if (text instanceof EditText) {
            SettingsStyle.field((EditText) text);
        } else if (text instanceof CompoundButton) {
            CompoundButton toggle = (CompoundButton) text;
            toggle.setAllCaps(false);
            toggle.setTextColor(SettingsStyle.label(c, SettingsStyle.ink(c)));
            toggle.setMinHeight(SettingsStyle.dp(c, 52));
            toggle.setMinimumHeight(SettingsStyle.dp(c, 52));
            if (toggle instanceof Switch || toggle instanceof SwitchCompat) {
                ColorStateList track = ContextCompat.getColorStateList(c, R.color.settings_switch_track);
                ColorStateList thumb = ContextCompat.getColorStateList(c, R.color.settings_switch_thumb);
                if (toggle instanceof Switch) {
                    ((Switch) toggle).setTrackTintList(track);
                    ((Switch) toggle).setThumbTintList(thumb);
                } else {
                    ((SwitchCompat) toggle).setTrackTintList(track);
                    ((SwitchCompat) toggle).setThumbTintList(thumb);
                }
            } else if (toggle instanceof CheckBox || toggle instanceof RadioButton) {
                toggle.setButtonTintList(new ColorStateList(
                        new int[][]{{-android.R.attr.state_enabled}, {android.R.attr.state_checked}, {}},
                        new int[]{SettingsStyle.border(c), ContextCompat.getColor(c, R.color.settings_switch_track_on),
                                SettingsStyle.muted(c)}));
            }
        } else {
            text.setTextColor(semanticColor(c, original));
            if (text.isClickable()) text.setMinHeight(SettingsStyle.dp(c, 48));
        }
    }

    /** Adjacent toolbar actions need a visible gap, including when a previous item is hidden. */
    private static void separateActions(TextView button) {
        if (!(button.getParent() instanceof LinearLayout)
                || !(button.getLayoutParams() instanceof LinearLayout.LayoutParams)) return;
        LinearLayout parent = (LinearLayout) button.getParent();
        int previous = parent.indexOfChild(button) - 1;
        while (previous >= 0 && parent.getChildAt(previous).getVisibility() == View.GONE) previous--;
        if (previous < 0 || !(parent.getChildAt(previous) instanceof Button)) return;
        LinearLayout.LayoutParams before = (LinearLayout.LayoutParams) parent.getChildAt(previous).getLayoutParams();
        LinearLayout.LayoutParams current = (LinearLayout.LayoutParams) button.getLayoutParams();
        int gap = SettingsStyle.dp(button.getContext(), 6);
        if (parent.getOrientation() == LinearLayout.HORIZONTAL) {
            if (current.getMarginStart() + before.getMarginEnd() >= gap) return;
            current.setMarginStart(gap);
        } else {
            if (current.topMargin + before.bottomMargin >= gap) return;
            current.topMargin = gap;
        }
        button.setLayoutParams(current);
    }

    private static int semanticColor(Context c, int color) {
        switch (color) {
            case 0xFF81C784: case 0xFF66BB6A: case 0xFF30D158:
                return ContextCompat.getColor(c, R.color.settings_success);
            case 0xFFFFB74D: case 0xFFFF9F0A:
                return ContextCompat.getColor(c, R.color.settings_warning);
            case 0xFFFF6B6B: case 0xFFFF453A:
                return ContextCompat.getColor(c, R.color.settings_destructive);
            case 0xFF69A5FF: case 0xFF0A84FF: case 0xFF007AFF:
                return SettingsStyle.accent(c);
            default:
                if (color == SettingsStyle.ink(c)) return color;
                if (color == SettingsStyle.muted(c) || color == SettingsStyle.border(c)) return SettingsStyle.muted(c);
                if (!neutral(color)) return color;
                return Color.alpha(color) < 230 || (Color.green(color) > 72 && Color.green(color) < 218)
                        ? SettingsStyle.muted(c) : SettingsStyle.ink(c);
        }
    }

    private static boolean neutral(int color) {
        return Math.max(Color.red(color), Math.max(Color.green(color), Color.blue(color)))
                - Math.min(Color.red(color), Math.min(Color.green(color), Color.blue(color))) < 40;
    }

    public static boolean focus(View root, String query) {
        String normalized = normalize(query);
        if (normalized.isEmpty()) return false;
        // The heading, tab, preview or an earlier partial label must never steal the destination.
        View found = find(root, normalized, true);
        if (found == null) found = find(root, normalized, false);
        if (found == null) return false;
        boolean inEditor = false;
        for (ViewParent parent = found.getParent(); parent instanceof View; parent = parent.getParent()) {
            if (parent instanceof SettingsEditorLayout) {
                ((SettingsEditorLayout) parent).reveal(found);
                inEditor = true;
            }
        }
        found.requestFocus();
        if (!inEditor) scrollTo(found);
        found.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
        return true;
    }

    private static void scrollTo(View field) {
        for (ViewParent parent = field.getParent(); parent instanceof ViewGroup; parent = parent.getParent()) {
            if (parent instanceof ScrollView || parent instanceof NestedScrollView) {
                Rect bounds = new Rect();
                field.getDrawingRect(bounds);
                ((ViewGroup) parent).offsetDescendantRectToMyCoords(field, bounds);
                int y = Math.max(0, bounds.top - SettingsStyle.dp(field.getContext(), 24));
                if (parent instanceof ScrollView) ((ScrollView) parent).smoothScrollTo(0, y);
                else ((NestedScrollView) parent).smoothScrollTo(0, y);
                return;
            }
        }
    }

    private static String normalize(CharSequence text) {
        return text == null ? "" : text.toString().toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
    }

    private static View find(View root, String query, boolean exact) {
        if (root.getId() == R.id.settings_header || root.getId() == R.id.settings_back_button
                || SettingsEditorLayout.PREVIEW_TAG.equals(root.getTag()) || SettingsEditorLayout.isNavigation(root)
                || (root.getVisibility() != View.VISIBLE && !SettingsEditorLayout.FIELD_GROUP_TAG.equals(root.getTag()))) {
            return null;
        }
        if (root instanceof TextView) {
            TextView text = (TextView) root;
            String label = normalize(text.getText());
            String hint = normalize(text.getHint());
            if (exact ? label.equals(query) || hint.equals(query)
                    : label.contains(query) || hint.contains(query)) return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = find(group.getChildAt(i), query, exact);
                if (match != null) return match;
            }
        }
        return null;
    }
}
