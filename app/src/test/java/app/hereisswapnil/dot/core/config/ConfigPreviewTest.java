package app.hereisswapnil.dot.core.config;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class ConfigPreviewTest {
    @Test public void noWritesAndWallpaperWarning() {
        ConfigPreview preview = new ConfigPreview();
        preview.putBoolean("matchSystemWallpaper",true);
        preview.putString("favs","b\na");
        String text = preview.describe(Map.of("favs","a\nb","matchSystemWallpaper",true));
        assertTrue(text.contains("reordered"));
        assertTrue(text.contains("lock wallpapers"));
        assertThrows(UnsupportedOperationException.class,preview::commit);
    }

    @Test public void reportsAddRemoveAndWarnings() {
        ConfigPreview preview = new ConfigPreview();
        preview.putString("icons","x\ny");
        ConfigValues.warn(preview,"missing");
        String text = preview.describe(Map.of("icons","z"));
        assertTrue(text.contains("+2 -1"));
        assertTrue(text.contains("missing"));
    }

    @Test public void offlineWorkComponentKeepsIdentity() {
        AppKeyResolver resolver = new AppKeyResolver(Collections.emptyList());
        String key = "org.example/org.example.Main#12";
        assertEquals(key,resolver.resolveAppKey(resolver.toExportIdentifier(key)));
        assertNull(resolver.resolveAppKey("org.example#work"));
    }
}
