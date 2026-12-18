/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.settings;

import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import dezz.status.widget.R;
import dezz.status.widget.WidgetService;

/** One fixed navigation row outside the scrolling form, its tabs and the draft footer. */
public final class SettingsBackNavigation {
    private static final int BACK_SIZE_DP = 52;
    private static final int HEADER_HEIGHT_DP = 64;

    private SettingsBackNavigation() {}

    public static void install(@NonNull AppCompatActivity activity, @NonNull View content) {
        SettingsDestinationCatalog.Destination destination =
                SettingsDestinationCatalog.forActivity(activity.getClass().getName());
        String title = destination != null ? destination.title : String.valueOf(activity.getTitle());
        install(activity, content, title, activity::finish);
    }

    public static void install(@NonNull AppCompatActivity activity, @NonNull View content,
                               @NonNull String title, @NonNull Runnable onBack) {
        install(activity, content, title, onBack, null);
    }

    /** Use the Activity's own finish path, including its draft prompt, or the hub's navigation. */
    public static void install(@NonNull AppCompatActivity activity, @NonNull View content,
                               @NonNull String title, @NonNull Runnable onBack,
                               @Nullable View accessory) {
        ViewGroup host = activity.findViewById(android.R.id.content);
        if (host == null || host.getChildCount() == 0 || content.getParent() == null) return;
        View previous = host.findViewById(R.id.settings_header);
        if (previous != null) host.removeView(previous);

        LinearLayout header = new LinearLayout(activity);
        header.setId(R.id.settings_header);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(activity, 14), 0, dp(activity, 22), 0);
        header.setBackgroundColor(SettingsStyle.background(activity));
        ImageButton back = new ImageButton(activity);
        back.setId(R.id.settings_back_button);
        back.setImageResource(R.drawable.ic_arrow_back);
        back.setColorFilter(SettingsStyle.ink(activity));
        int inset = dp(activity, 12);
        back.setPadding(inset, inset, inset, inset);
        back.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        back.setContentDescription("Назад");
        back.setBackground(SettingsStyle.row(activity, false));
        back.setOnClickListener(view -> onBack.run());
        int side = dp(activity, BACK_SIZE_DP);
        header.addView(back, new LinearLayout.LayoutParams(side, side));

        TextView heading = new TextView(activity);
        heading.setText(title);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setTextSize(Math.max(23, SettingsStyle.textSp(activity)));
        heading.setTextColor(SettingsStyle.ink(activity));
        heading.setSingleLine(true);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        ViewCompat.setAccessibilityHeading(heading, true);
        LinearLayout.LayoutParams label = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        label.setMarginStart(dp(activity, 16));
        label.setMarginEnd(dp(activity, 16));
        header.addView(heading, label);
        SettingsStyle.keepTree(header);
        if (accessory != null) {
            if (accessory instanceof android.widget.Button) {
                SettingsStyle.button((android.widget.Button) accessory, false);
            }
            ViewGroup.LayoutParams params = accessory.getLayoutParams();
            int width = params == null ? ViewGroup.LayoutParams.WRAP_CONTENT : params.width;
            header.addView(accessory, new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // The first child stays the document. Both section grouping and draft wrapping may
        // replace it, so reserve space on its outer layout params, never the scroll padding.
        int height = dp(activity, HEADER_HEIGHT_DP);
        host.addView(header, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                height, Gravity.TOP));
        trackSafeArea(activity, host, header, height);
    }

    /** Immediately re-evaluate the live status overlay while its size is being edited. */
    public static void refreshInsets(@NonNull AppCompatActivity activity) {
        View header = activity.findViewById(R.id.settings_header);
        if (header != null) ViewCompat.requestApplyInsets(header);
    }

    private static void trackSafeArea(AppCompatActivity activity, ViewGroup host,
                                      View header, int height) {
        final int[] location = new int[2];
        Runnable layout = () -> {
            if (header.getParent() != host || host.getChildCount() < 2) return;
            WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(header);
            Insets bars = insets == null ? Insets.NONE : insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            host.getLocationInWindow(location);
            // Some activities draw edge to edge, others already start below the system bars.
            // The live status row covers the same pixels as the top bar on the primary display.
            int systemTop = bars.top;
            int extra = activity.getWindowManager().getDefaultDisplay().getDisplayId() == 0
                    ? Math.max(0, statusOverlayHeight() - systemTop) : 0;
            int top = Math.max(0, systemTop + extra - location[1]);
            int left = Math.max(0, bars.left - location[0]);
            View window = host.getRootView();
            int right = Math.max(0, bars.right - Math.max(0,
                    window.getWidth() - host.getWidth() - location[0]));
            int bottom = Math.max(0, bars.bottom - Math.max(0,
                    window.getHeight() - host.getHeight() - location[1]));
            margins(header, left, top, right, 0);
            margins(host.getChildAt(0), left, top + height, right, bottom);
        };
        layout.run();
        ViewCompat.setOnApplyWindowInsetsListener(header, (view, insets) -> {
            layout.run();
            return insets;
        });
        header.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> layout.run());

        // WidgetService may start or resize after the window insets were dispatched.
        final Runnable[] updater = new Runnable[1];
        updater[0] = () -> {
            if (!header.isAttachedToWindow() || activity.isDestroyed() || activity.isFinishing()) return;
            layout.run();
            header.postDelayed(updater[0], 750L);
        };
        header.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                view.removeCallbacks(updater[0]);
                view.post(updater[0]);
            }

            @Override public void onViewDetachedFromWindow(View view) {
                view.removeCallbacks(updater[0]);
            }
        });
        if (header.isAttachedToWindow()) header.post(updater[0]);
    }

    private static void margins(View view, int left, int top, int right, int bottom) {
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        if (params.leftMargin == left && params.topMargin == top
                && params.rightMargin == right && params.bottomMargin == bottom) return;
        params.setMargins(left, top, right, bottom);
        view.setLayoutParams(params);
    }

    private static int statusOverlayHeight() {
        WidgetService service = WidgetService.getInstance();
        return service == null ? 0 : service.getStatusBarOverlayHeight();
    }

    private static int dp(@NonNull AppCompatActivity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
