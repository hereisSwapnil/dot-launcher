package app.hereisswapnil.dot.core.ui;

import android.view.View;

/**
 * Contract for any self-contained widget that can be hosted on the home canvas.
 *
 * <p>Lives in {@code core/ui} so that any feature ({@code audio}, {@code orders},
 * {@code wellbeing}) can implement it without importing the {@code home} feature.
 * {@code HomeActivity} hosts widgets and renders them; it doesn't know their
 * concrete types.
 *
 * <p>Widget lifecycle mirrors Activity lifecycle:
 * <ol>
 *   <li>Constructed (injected into the host)
 *   <li>{@link #onResume()} — start updates, subscribe to data
 *   <li>{@link #onPause()} — pause updates, unsubscribe
 *   <li>{@link #onDestroy()} — release all resources
 * </ol>
 */
public interface HomeWidget {

    /** The View that represents this widget in the home canvas. Never null. */
    View getView();

    /** Called when the host Activity resumes. Start timers / subscriptions. */
    void onResume();

    /** Called when the host Activity pauses. Stop timers / subscriptions. */
    void onPause();

    /** Called when the host Activity is destroyed. Release all resources. */
    void onDestroy();

    /**
     * @return true when this widget has content worth showing.
     *         The host may hide the widget's view when this is false.
     */
    boolean isVisible();

    /**
     * Push a new visual theme down to the widget so it can re-render.
     *
     * @param fgColor ARGB foreground colour
     * @param bgColor ARGB background colour
     * @param gravity {@link android.view.Gravity} alignment constant
     * @param scale   text/icon scale multiplier
     */
    void applyTheme(int fgColor, int bgColor, int gravity, float scale);
}
