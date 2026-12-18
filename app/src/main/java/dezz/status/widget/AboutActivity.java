/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dezz.status.widget;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import dezz.status.widget.databinding.ActivityAboutBinding;
import dezz.status.widget.settings.SettingsActivity;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsDialogBuilder;
import dezz.status.widget.settings.SettingsStyle;

/** Local application identity and source attribution. No remote content loads on entry. */
public class AboutActivity extends SettingsActivity {
    @Override protected boolean usesEditorSections() { return false; }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityAboutBinding binding = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        SettingsBackNavigation.install(this, binding.getRoot(), "О Natro", this::finish);
        String version = VersionGetter.getAppVersionName(this);
        binding.appVersionText.setText("Natro · " + (version == null ? BuildConfig.VERSION_NAME : version));
        binding.appPackageText.setText(getPackageName());
        LinearLayout content = binding.contentLayout;
        Button updates = new Button(this);
        updates.setText("Проверить обновления");
        updates.setOnClickListener(v -> startActivity(new Intent(this, UpdateActivity.class)));
        content.addView(updates, content.indexOfChild(binding.appPackageText) + 1);
        component(content, "Natro", "Основано на Status Widget · © 2025–2026 Dezz",
                "https://github.com/AGKulikov/Status");
        component(content, "Режимы вождения и значки", "Monjaro Drive Mode Selector 1.0.0 · © 2026 Dezz",
                "https://github.com/DezzK/monjaro-selector/tree/2c6c8c010aae6a7eb47c886db4dbd7d76132e959");
        component(content, "Сервисный режим", "Stealth Mode · © 2025–2026 Dezz",
                "https://github.com/DezzK/stealth/tree/47ca7f6cc02f3edac5a3f4c220852b390f156b82");
        Button license = new Button(this);
        license.setText("Текст лицензии GNU GPL v3");
        license.setOnClickListener(v -> showLicense());
        content.addView(license);
    }

    private void component(LinearLayout content, String name, String attribution, String source) {
        int gap = SettingsStyle.dp(this, 12);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(gap, gap, gap, gap);
        row.setBackground(SettingsStyle.rounded(this, SettingsStyle.surface(this), 14));
        boolean narrow = getResources().getConfiguration().screenWidthDp < 760;
        if (narrow) row.setOrientation(LinearLayout.VERTICAL);
        TextView note = new TextView(this);
        note.setText(name + "\n" + attribution + " · GPL-3.0-or-later");
        note.setTextColor(SettingsStyle.ink(this));
        row.addView(note, narrow ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1f));
        Button link = new Button(this);
        link.setText("Исходный код");
        link.setContentDescription("Исходный код · " + name + " · GitHub");
        link.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(source)));
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                TextView address = new TextView(this);
                address.setText(source);
                address.setTextIsSelectable(true);
                address.setPadding(gap, gap, gap, gap);
                new SettingsDialogBuilder(this).plainContent().setTitle(name)
                        .setView(address).setPositiveButton("Закрыть", null).show();
            }
        });
        row.addView(link);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = gap;
        content.addView(row, params);
    }

    private void showLicense() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getResources().openRawResource(R.raw.natro_gpl_v3), StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) body.append(line).append('\n');
            NestedScrollView scroll = new NestedScrollView(this);
            TextView text = new TextView(this);
            int gap = SettingsStyle.dp(this, 18);
            text.setPadding(gap, gap, gap, gap);
            text.setText(body);
            text.setTextIsSelectable(true);
            scroll.addView(text);
            new SettingsDialogBuilder(this).plainContent().setTitle("GNU GPL v3")
                    .setView(scroll).setPositiveButton("Закрыть", null).show();
        } catch (IOException unavailable) {
            Toast.makeText(this, "Не удалось прочитать лицензию", Toast.LENGTH_LONG).show();
        }
    }
}
