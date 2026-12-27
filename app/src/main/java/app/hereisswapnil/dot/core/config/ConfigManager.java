package app.hereisswapnil.dot.core.config;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Slim orchestrator for declarative launcher configuration.
 *
 * <p>Owns no feature parsing logic and imports no feature packages. Each feature
 * registers its {@link ConfigSection} implementation via {@link #ConfigManager(List)}
 * (wired in {@code core/di/AppContainer}) or {@link #register(ConfigSection)}.
 */
public final class ConfigManager {

    private static final String TAG = "DotConfig";

    private final List<ConfigSection> sections = new ArrayList<>();

    public ConfigManager() {}

    public ConfigManager(List<ConfigSection> initialSections) {
        if (initialSections != null) {
            sections.addAll(initialSections);
        }
    }

    /** Register an additional feature config section. */
    public void register(ConfigSection section) {
        if (section != null) sections.add(section);
    }

    public List<ConfigSection> getSections() {
        return Collections.unmodifiableList(sections);
    }

    public enum ApplyResult { APPLIED, REJECTED, SAVE_FAILED, EFFECT_FAILED }

    /** Parse and apply a JSON config file from disk. */
    public ApplyResult applyFile(Context context, File file) {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return apply(context, sb.toString());
        } catch (Exception e) {
            Log.e(TAG, "Failed reading config file: " + file.getAbsolutePath(), e);
            return ApplyResult.REJECTED;
        }
    }

    /** Parse and apply a raw JSON string (may contain // and /* comments). */
    public ApplyResult apply(Context context, String jsonStr) {
        try {
            return apply(context, new JSONObject(stripComments(jsonStr)));
        } catch (Exception e) {
            Log.e(TAG, "Invalid config JSON", e);
            return ApplyResult.REJECTED;
        }
    }

    public synchronized String preview(Context context, File file) throws Exception {
        return preview(context,new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }

    public synchronized String preview(Context context, String text) throws Exception {
        JSONObject root = new JSONObject(stripComments(text));
        ConfigPreview changes = new ConfigPreview();
        stage(context, root, changes);
        return changes.describe(PrefKeys.prefs(context).getAll());
    }

    /** Serialize imports so an effect always observes the settings from its own transaction. */
    public synchronized ApplyResult apply(Context context, JSONObject root) {
        try {
            return apply(context, root, PrefKeys.prefs(context).edit());
        } catch (IllegalArgumentException e) {
            Log.e(TAG, "Config rejected", e);
            return ApplyResult.REJECTED;
        }
    }

    ApplyResult apply(Context context, JSONObject root, SharedPreferences.Editor ed) {
        stage(context, root, ed);
        if (context != null && !PreferenceSnapshot.save(context)) return ApplyResult.SAVE_FAILED;
        return finish(context, ed);
    }

    public synchronized boolean restore(Context context) {
        return PreferenceSnapshot.restore(context);
    }

    private void stage(Context context, JSONObject root, SharedPreferences.Editor ed) {
        for (ConfigSection section : sections) {
            try {
                section.apply(root, ed, context);
            } catch (Exception e) {
                throw new IllegalArgumentException("Rejected config section '" + section.sectionKey() + "'", e);
            }
        }

    }

    private ApplyResult finish(Context context, SharedPreferences.Editor ed) {
        // AdbReceiver runs on a worker thread. Wait for disk before acknowledging the import.
        if (!ed.commit()) return ApplyResult.SAVE_FAILED;
        for (ConfigSection section : sections) {
            try {
                section.afterCommit(context);
            } catch (Exception e) {
                Log.e(TAG, "Config saved but effect failed in '" + section.sectionKey() + "'", e);
                return ApplyResult.EFFECT_FAILED;
            }
        }
        return ApplyResult.APPLIED;
    }

    /** Export the active launcher config by merging all registered sections. */
    public synchronized JSONObject export(Context context) {
        JSONObject root = new JSONObject();
        for (ConfigSection section : sections) {
            try {
                JSONObject slice = section.export(context);
                if (slice == null) throw new IllegalStateException("Missing section");
                for (Iterator<String> it = slice.keys(); it.hasNext(); ) {
                    String key = it.next();
                    root.put(key, slice.get(key));
                }
            } catch (Exception e) {
                throw new IllegalStateException("Failed export of " + section.sectionKey(), e);
            }
        }
        return root;
    }

    /** Export the active launcher config to a JSON file on disk. */
    public boolean exportFile(Context context, File file) {
        try {
            JSONObject root = export(context);
            if (file.getParentFile() != null && !file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed exporting config to file: " + file.getAbsolutePath(), e);
            return false;
        }
    }

    /** Strip {@code //} and {@code /* … *}{@code /} comments so users can annotate configs. */
    public static String stripComments(String json) {
        if (json == null) return "";
        StringBuilder out = new StringBuilder(json.length());
        int i = 0, len = json.length();
        boolean inStr = false;
        while (i < len) {
            char c = json.charAt(i);
            if (c == '\\' && inStr && i + 1 < len) { out.append(c); out.append(json.charAt(++i)); i++; continue; }
            if (c == '"') inStr = !inStr;
            if (!inStr && c == '/' && i + 1 < len) {
                char n = json.charAt(i + 1);
                if (n == '/') { while (i < len && json.charAt(i) != '\n') i++; continue; }
                if (n == '*') {
                    i += 2;
                    while (i + 1 < len && !(json.charAt(i) == '*' && json.charAt(i + 1) == '/')) i++;
                    i += 2; continue;
                }
            }
            out.append(c); i++;
        }
        return out.toString();
    }
}
