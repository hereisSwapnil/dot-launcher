package app.hereisswapnil.dot.core.config;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ConfigManagerTest {
    private final List<String> events = new ArrayList<>();
    private final ConfigManager manager = new ConfigManager();

    private SharedPreferences.Editor editor(boolean save) {
        return (SharedPreferences.Editor) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{SharedPreferences.Editor.class}, (proxy, method, args) -> {
                    events.add(method.getName());
                    return method.getName().equals("commit") ? save : proxy;
                });
    }

    private void register(String key) {
        manager.register(new ConfigSection() {
            public String sectionKey() { return key; }
            public void apply(JSONObject root, SharedPreferences.Editor ed, Context context) {
                ed.putInt(key, ConfigValues.seconds(root, key));
            }
            public void afterCommit(Context context) { events.add("effect " + key); }
            public JSONObject export(Context context) { return new JSONObject(); }
        });
    }

    @Test public void invalidLastSectionDiscardsStagedSettingsAndEffects() throws Exception {
        register("first");
        register("last");
        JSONObject root = new JSONObject("{\"first\":5,\"last\":-1}");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> manager.apply(null, root, editor(true)));
        assertEquals("Rejected config section 'last'", e.getMessage());
        assertEquals(List.of("putInt"), events);
    }

    @Test public void successfulImportCommitsOnceBeforeEffects() throws Exception {
        register("first");
        register("last");
        JSONObject root = new JSONObject("{\"first\":5,\"last\":0}");
        assertEquals(ConfigManager.ApplyResult.APPLIED, manager.apply(null, root, editor(true)));
        assertEquals(List.of("putInt", "putInt", "commit", "effect first", "effect last"), events);
    }

    @Test public void failedSaveDoesNotChangeWallpaper() throws Exception {
        register("first");
        JSONObject root = new JSONObject("{\"first\":5}");
        assertEquals(ConfigManager.ApplyResult.SAVE_FAILED, manager.apply(null, root, editor(false)));
        assertEquals(List.of("putInt", "commit"), events);
    }

    @Test public void malformedListsAndDurationsAreRejected() throws Exception {
        for (String value : List.of("null", "false", "1.25", "\"3\"", "2147483648")) {
            JSONObject root = new JSONObject("{\"delay_seconds\":" + value + "}");
            assertThrows(IllegalArgumentException.class, () -> ConfigValues.seconds(root, "delay_seconds"));
        }
        for (String value : List.of("null", "true", "[3]", "[\"app\",null]", "[\" \"]")) {
            JSONObject root = new JSONObject("{\"favorites\":" + value + "}");
            assertThrows(IllegalArgumentException.class, () -> ConfigValues.strings(root, "favorites"));
        }
    }
}
