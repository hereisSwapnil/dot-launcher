package app.hereisswapnil.dot.feature.gestures.data.datasource;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;

/**
 * Loads gesture definitions, preference keys, and defaults from {@code assets/gestures.json}.
 */
public final class GestureCatalog {

    private static final String ASSET_FILE = "gestures.json";

    public static final class Entry {
        public final GestureType  type;
        public final String       configKey;
        public final String       prefKey;
        public final String       defaultAction;
        public final String       boolTrueAction;
        public final List<String> topLevelAliases;
        public final List<String> nestedAliases;

        Entry(GestureType type,
              String configKey,
              String prefKey,
              String defaultAction,
              String boolTrueAction,
              List<String> topLevelAliases,
              List<String> nestedAliases) {
            this.type            = type;
            this.configKey       = configKey;
            this.prefKey         = prefKey;
            this.defaultAction   = defaultAction;
            this.boolTrueAction  = boolTrueAction;
            this.topLevelAliases = topLevelAliases;
            this.nestedAliases   = nestedAliases;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<GestureType, Entry> byType = new EnumMap<>(GestureType.class);

    public GestureCatalog(Context context) {
        load(context.getApplicationContext());
    }

    private void load(Context context) {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(context.getAssets().open(ASSET_FILE), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                GestureType type = GestureType.valueOf(o.getString("type"));
                Entry entry = new Entry(
                        type,
                        o.getString("config_key"),
                        o.getString("pref_key"),
                        o.getString("default_action"),
                        o.getString("bool_true_action"),
                        readList(o.optJSONArray("top_level_aliases")),
                        readList(o.optJSONArray("nested_aliases"))
                );
                entries.add(entry);
                byType.put(type, entry);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed loading " + ASSET_FILE, e);
        }
    }

    private static List<String> readList(JSONArray arr) throws Exception {
        if (arr == null || arr.length() == 0) return Collections.emptyList();
        List<String> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            out.add(arr.getString(i));
        }
        return Collections.unmodifiableList(out);
    }

    public List<Entry> all() {
        return Collections.unmodifiableList(entries);
    }

    public Entry byType(GestureType type) {
        return byType.get(type);
    }
}
