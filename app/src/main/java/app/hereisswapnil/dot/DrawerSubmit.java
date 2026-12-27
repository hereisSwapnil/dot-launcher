package app.hereisswapnil.dot;

import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;

final class DrawerSubmit {
    private DrawerSubmit() {}

    static boolean accepts(String query, int count, int imeAction, boolean hardware,
                           int keyCode, int keyAction, int repeat) {
        if (count == 0 || query.trim().isEmpty()) return false;
        if (!hardware) return imeAction == EditorInfo.IME_ACTION_GO;
        return (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                && keyAction == KeyEvent.ACTION_DOWN && repeat == 0;
    }
}
