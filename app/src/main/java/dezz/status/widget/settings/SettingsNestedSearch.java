/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dezz.status.widget.settings.SettingsDestinationCatalog.containsAll;
import static dezz.status.widget.settings.SettingsDestinationCatalog.normalize;

/** A field belongs to one editor, and may require a specific dialog or type of widget. */
public final class SettingsNestedSearch {
    private static final int MAX_RESULTS = 60;
    private static List<Match> entries;

    private SettingsNestedSearch() {}

    public static final class Match {
        public final SettingsDestinationCatalog.Destination destination;
        public final String activity;
        public final String label;
        public final String route;
        private final String resource;
        private final List<String> kinds;
        private final String owner;
        private final String ownerTerms;
        private final String labelTerms;

        Match(String activity, String label, String route, String resource, List<String> kinds) {
            this(activity, label, route, resource, kinds, SettingsDestinationCatalog.forActivity(activity));
        }

        private Match(String activity, String label, String route, String resource, List<String> kinds,
                      SettingsDestinationCatalog.Destination target) {
            this.destination = target;
            this.activity = activity;
            this.label = label;
            this.route = route;
            this.resource = resource;
            this.kinds = kinds;
            String title = target == null ? "Настройки" : target.title;
            owner = title + formTitle(route);
            ownerTerms = normalize(owner + " " + (target == null ? "" : aliases(target.id)));
            labelTerms = normalize(label);
        }

        public String owner() { return owner; }

        /** The menu uses Russian, but some screens use resources in the current device locale. */
        String focusText(Context context) {
            if (resource.isEmpty()) return label;
            int id = context.getResources().getIdentifier(resource, "string", context.getPackageName());
            return id == 0 ? label : context.getString(id);
        }

        boolean filtersKinds() { return !kinds.isEmpty(); }
        boolean accepts(String kind) { return kinds.isEmpty() || kinds.contains(kind); }

        private int score(String query, String[] words) {
            if (labelTerms.equals(query)) return 0;
            if (labelTerms.startsWith(query)) return 1;
            if (labelTerms.contains(query)) return 2;
            if (containsAll(labelTerms, words)) return 3;

            // A query such as "HUD между строками" must match the owner AND a field.
            // Typing just "HUD" must never flood the results with all fields of that editor.
            boolean fieldWord = false;
            for (String word : words) {
                if (labelTerms.contains(word)) fieldWord = true;
                else if (!ownerTerms.contains(word)) return -1;
            }
            return fieldWord ? 4 : -1;
        }
    }

    private static String aliases(String id) {
        switch (id) {
            case "panel_instrument_cluster": return "приборка экран водителя";
            case "panel_hud": return "худ";
            case "connector_phone":
            case "automation_phone_notifications": return "телефон айфон iphone";
            case "status_widget": return "статусная строка";
            default: return "";
        }
    }

    private static String formTitle(String route) {
        switch (route) {
            case "editElement":
            case "editSelected": return " · Элемент";
            case "editBackdrop": return " · Подложка";
            case "editHorizontalGroup": return " · Группа";
            case "editMapSurface":
            case "editMapPerformance": return " · Карта";
            case "editStockHudControls":
            case "editStockElements": return " · Штатные элементы";
            case "editBackground": return " · Фон";
            case "editAppearance": return " · Оформление";
            case "editInformationAppearance": return " · Информационная кнопка";
            case "showInformationGroupSettings": return " · Горизонтальный ряд";
            case "chooseInformationGroup": return " · Объединение в ряд";
            case "editColors": return " · Цвета кнопки";
            case "editItem": return " · Элемент";
            case "showEditor": return " · Редактор";
            case "editGlobalOptions": return " · Общие параметры";
            default: return "";
        }
    }

    private static synchronized List<Match> entries(Context context) {
        if (entries != null) return entries;
        List<Match> result = new ArrayList<>();
        try (InputStream input = context.getAssets().open("settings-search.json");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) out.write(buffer, 0, count);
            JSONArray array = new JSONArray(out.toString("UTF-8"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                String activity = item.getString("activity");
                String variant = item.optString("variant", "");
                SettingsDestinationCatalog.Destination destination = variant.isEmpty()
                        ? SettingsDestinationCatalog.forActivity(activity) : SettingsDestinationCatalog.byId(variant);
                if (destination == null || !activity.equals(destination.activityClassName)) continue;
                JSONArray types = item.optJSONArray("kinds");
                List<String> kinds = new ArrayList<>();
                if (types != null) {
                    for (int j = 0; j < types.length(); j++) kinds.add(types.getString(j));
                }
                result.add(new Match(activity, item.getString("text"), item.optString("route", ""),
                        item.optString("resource", ""), kinds, destination));
            }
        } catch (IOException | JSONException error) {
            Log.w("SettingsSearch", "Could not read settings-search.json", error);
            return Collections.emptyList();
        }
        entries = Collections.unmodifiableList(result);
        return entries;
    }

    static Match find(Context context, String activity, String label, String route) {
        for (Match item : entries(context)) {
            if (item.activity.equals(activity) && item.label.equals(label) && item.route.equals(route)) return item;
        }
        return null;
    }

    public static List<Match> search(Context context, String query) {
        String normalized = normalize(query);
        if (normalized.length() < 2) return Collections.emptyList();
        return ranked(entries(context), normalized);
    }

    static List<Match> ranked(List<Match> index, String query) {
        String[] words = query.split(" ");
        List<Match> matches = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Match item : index) {
            if (item.score(query, words) < 0) continue;
            if (seen.add(item.owner + "\n" + item.labelTerms)) matches.add(item);
        }
        matches.sort(Comparator.comparingInt(item -> item.score(query, words)));
        return matches.subList(0, Math.min(matches.size(), MAX_RESULTS));
    }
}
