package app.hereisswapnil.dot.core.config;

import android.content.SharedPreferences;
import java.util.*;

/** Records section writes without touching live settings. */
final class ConfigPreview implements SharedPreferences.Editor {
    private final List<String> warnings = new ArrayList<>();
    void warn(String message) { warnings.add(message); }
    private final Map<String,Object> writes = new LinkedHashMap<>();
    private ConfigPreview put(String k, Object v) { writes.put(k,v); return this; }
    public ConfigPreview putString(String k,String v) { return put(k,v); }
    public ConfigPreview putStringSet(String k,Set<String> v) { return put(k,v); }
    public ConfigPreview putBoolean(String k,boolean v) { return put(k,v); }
    public ConfigPreview putInt(String k,int v) { return put(k,v); }
    public ConfigPreview putLong(String k,long v) { return put(k,v); }
    public ConfigPreview putFloat(String k,float v) { return put(k,v); }
    public ConfigPreview remove(String k) { return put(k,null); }
    public ConfigPreview clear() { throw new UnsupportedOperationException(); }
    public boolean commit() { throw new UnsupportedOperationException(); }
    public void apply() { throw new UnsupportedOperationException(); }

    String describe(Map<String,?> current) {
        List<String> changes = new ArrayList<>();
        writes.forEach((k,v) -> {
            if (Objects.equals(current.get(k), v)) return;
            if (k.equals("dock") || k.equals("favs") || k.equals("pages") || k.startsWith("icons")) {
                List<String> before = items(current.get(k)), after = items(v);
                int added = 0, removed = 0;
                for (String x : before) if (!after.contains(x)) removed++;
                for (String x : after) if (!before.contains(x)) added++;
                changes.add(k + (added + removed == 0 ? " reordered" : " +" + added + " -" + removed));
            } else changes.add(k);
        });
        if (Boolean.TRUE.equals(writes.get("matchSystemWallpaper")))
            changes.add("Replace home and lock wallpapers");
        changes.addAll(warnings);
        return changes.isEmpty() ? "No changes" : String.join(", ", changes);
    }

    private static List<String> items(Object v) {
        return v == null || v.equals("") ? Collections.emptyList() : Arrays.asList(v.toString().split("\n"));
    }
}
