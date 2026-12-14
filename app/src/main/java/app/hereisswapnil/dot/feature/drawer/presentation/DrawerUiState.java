package app.hereisswapnil.dot.feature.drawer.presentation;

import java.util.Collections;
import java.util.List;

import app.hereisswapnil.dot.core.model.InstalledApp;

/**
 * Immutable UI state for the app drawer screen.
 * The ViewModel emits a new instance every time something changes.
 */
public final class DrawerUiState {
    public final String query;
    public final List<InstalledApp> apps;   // filtered & sorted
    public final boolean isVisible;

    public DrawerUiState(String query, List<InstalledApp> apps, boolean isVisible) {
        this.query     = query;
        this.apps      = Collections.unmodifiableList(apps);
        this.isVisible = isVisible;
    }

    public static DrawerUiState empty() {
        return new DrawerUiState("", Collections.emptyList(), false);
    }
}
