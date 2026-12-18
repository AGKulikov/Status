/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import com.google.android.material.button.MaterialButton;
import dezz.status.widget.R;

/** Settings-only palette and interactive surfaces. Always resolve resources on the window's context. */
public final class SettingsStyle {
    private static final int[] DISABLED = {-android.R.attr.state_enabled};
    private static final int[] PRESSED = {android.R.attr.state_pressed};
    private static final int[] FOCUSED = {android.R.attr.state_focused};
    private static final int[] DEFAULT = {};
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private enum Scope { SELF, TREE }

    private SettingsStyle() {}

    /** Do not replace explicitly styled controls or recurse into custom rendering surfaces. */
    public static void keep(View view) { view.setTag(R.id.settings_style, Scope.SELF); }
    public static void keepTree(View view) { view.setTag(R.id.settings_style, Scope.TREE); }
    static boolean styled(View view) { return view.getTag(R.id.settings_style) != null; }
    static boolean protectedTree(View view) { return view.getTag(R.id.settings_style) == Scope.TREE; }

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
    public static int textSp(Context context) {
        return Math.max(18, Math.min(26, SettingsAppearance.preferences(context).getInt("textSp", 20)));
    }
    public static int background(Context c) { return ContextCompat.getColor(c, R.color.settings_background); }
    public static int surface(Context c) { return ContextCompat.getColor(c, R.color.settings_group_background); }
    public static int input(Context c) { return ContextCompat.getColor(c, R.color.settings_search_background); }
    public static int border(Context c) { return ContextCompat.getColor(c, R.color.settings_separator); }
    public static int ink(Context c) { return ContextCompat.getColor(c, R.color.settings_primary_text); }
    public static int muted(Context c) { return ContextCompat.getColor(c, R.color.settings_secondary_text); }
    public static int accent(Context c) { return ContextCompat.getColor(c, R.color.settings_accent); }
    public static int onAccent(Context c) { return ContextCompat.getColor(c, R.color.settings_on_accent); }
    public static int selected(Context c) { return ContextCompat.getColor(c, R.color.settings_selection); }

    public static GradientDrawable rounded(Context context, int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, radiusDp));
        return shape;
    }

    private static GradientDrawable outline(Context c, int fill, int stroke) {
        GradientDrawable shape = rounded(c, fill, 12);
        shape.setStroke(Math.max(1, dp(c, 2)), stroke);
        return shape;
    }

    public static Drawable row(Context c, boolean selected) {
        int fill = selected ? selected(c) : Color.TRANSPARENT;
        return interactive(c, fill, false);
    }

    private static Drawable interactive(Context c, int fill, boolean primary) {
        StateListDrawable states = new StateListDrawable();
        states.addState(DISABLED, rounded(c, input(c), 12));
        int pressed = primary ? ColorUtils.blendARGB(fill, onAccent(c), .14f)
                : ColorUtils.compositeColors(ContextCompat.getColor(c, R.color.settings_pressed),
                        fill == Color.TRANSPARENT ? surface(c) : fill);
        states.addState(PRESSED, rounded(c, pressed, 12));
        states.addState(FOCUSED, outline(c, fill, primary ? onAccent(c) : accent(c)));
        states.addState(DEFAULT, rounded(c, fill, 12));
        return states;
    }

    static ColorStateList label(Context c, int foreground) {
        return new ColorStateList(new int[][]{DISABLED, DEFAULT}, new int[]{muted(c), foreground});
    }

    public static void button(Button button, boolean primary) {
        action(button, primary, false, false, textSp(button.getContext()));
    }

    /** Square actions for editable rows, with a spoken label specific to the selected item. */
    public static MaterialButton iconButton(Context c, @DrawableRes int drawable, String description) {
        MaterialButton action = new MaterialButton(c);
        button(action, false);
        action.setIconResource(drawable);
        action.setIconTint(label(c, accent(c)));
        action.setIconPadding(0);
        action.setIconSize(dp(c, 24));
        action.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        action.setContentDescription(description);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(c, 52), dp(c, 52));
        params.setMarginStart(dp(c, 6));
        action.setLayoutParams(params);
        return action;
    }

    public static void tab(Button button, boolean selected) {
        button.setSelected(selected);
        button.setSingleLine(true);
        action(button, false, true, selected, textSp(button.getContext()));
    }

    static void action(Button view, boolean primary, boolean tab, boolean active, int textSp) {
        Context c = view.getContext();
        int fill = tab ? (active ? selected(c) : Color.TRANSPARENT)
                : (primary ? accent(c) : input(c));
        int foreground = primary ? onAccent(c) : (tab && !active ? muted(c) : accent(c));
        keep(view);
        view.setAllCaps(false);
        view.setTextSize(textSp);
        view.setTypeface(MEDIUM);
        view.setLetterSpacing(0);
        view.setTextColor(label(c, foreground));
        view.setMinHeight(dp(c, 52));
        view.setMinimumHeight(dp(c, 52));
        view.setMinWidth(dp(c, 52));
        view.setMinimumWidth(dp(c, 52));
        view.setStateListAnimator(null);
        view.setElevation(0);
        if (view instanceof MaterialButton) {
            // Retain MaterialButton's own drawable so colour samples and compound icons survive.
            MaterialButton material = (MaterialButton) view;
            material.setCornerRadius(dp(c, 12));
            material.setInsetTop(0);
            material.setInsetBottom(0);
            material.setStrokeWidth(0);
            material.setBackgroundTintList(new ColorStateList(new int[][]{DISABLED, DEFAULT},
                    new int[]{input(c), fill}));
            material.setRippleColor(ColorStateList.valueOf(ContextCompat.getColor(c, R.color.settings_pressed)));
            if (material.getIconTint() != null) material.setIconTint(label(c, foreground));
        } else {
            view.setBackgroundTintList(null);
            view.setBackground(interactive(c, fill, primary));
        }
        view.setPaddingRelative(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
    }

    static void field(EditText field) {
        Context c = field.getContext();
        field.setTextColor(label(c, ink(c)));
        field.setHintTextColor(muted(c));
        field.setMinHeight(dp(c, 52));
        field.setMinimumHeight(dp(c, 52));
        // TextInputLayout manages its own outline and floating label.
        if (field instanceof com.google.android.material.textfield.TextInputEditText) return;
        StateListDrawable states = new StateListDrawable();
        states.addState(FOCUSED, outline(c, surface(c), accent(c)));
        states.addState(DEFAULT, rounded(c, input(c), 12));
        field.setBackgroundTintList(null);
        field.setBackground(states);
        field.setPaddingRelative(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
    }
}
