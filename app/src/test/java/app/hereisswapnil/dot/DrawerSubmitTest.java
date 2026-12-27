package app.hereisswapnil.dot;

import static org.junit.Assert.*;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import org.junit.Test;

public class DrawerSubmitTest {
    @Test public void goRequiresTextAndResults() {
        assertFalse(DrawerSubmit.accepts("  ", 12, EditorInfo.IME_ACTION_GO, false, 0, 0, 0));
        assertFalse(DrawerSubmit.accepts("xx", 0, EditorInfo.IME_ACTION_GO, false, 0, 0, 0));
        assertFalse(DrawerSubmit.accepts("map", 2, EditorInfo.IME_ACTION_DONE, false, 0, 0, 0));
        assertTrue(DrawerSubmit.accepts("map", 2, EditorInfo.IME_ACTION_GO, false, 0, 0, 0));
    }

    @Test public void hardwareEnterOnlyOnce() {
        int key = KeyEvent.KEYCODE_ENTER;
        assertTrue(DrawerSubmit.accepts("map", 2, 0, true, key, KeyEvent.ACTION_DOWN, 0));
        assertFalse(DrawerSubmit.accepts("map", 2, 0, true, key, KeyEvent.ACTION_UP, 0));
        assertFalse(DrawerSubmit.accepts("map", 2, 0, true, key, KeyEvent.ACTION_DOWN, 1));
    }
}
