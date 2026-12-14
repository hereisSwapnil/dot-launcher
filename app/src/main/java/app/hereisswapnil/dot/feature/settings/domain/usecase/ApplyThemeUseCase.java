package app.hereisswapnil.dot.feature.settings.domain.usecase;

import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;

/**
 * Use-case: apply a visual theme atomically via the settings repository.
 *
 * <p>No Android API touches here — SharedPreferences is in the data layer.
 */
public final class ApplyThemeUseCase {

    private final SettingsRepository repository;

    public ApplyThemeUseCase(SettingsRepository repository) {
        this.repository = repository;
    }

    /**
     * @param fgColor ARGB foreground colour
     * @param bgColor ARGB background colour
     * @param gravity {@link android.view.Gravity} constant
     * @param scale   text/icon scale multiplier
     */
    public void execute(int fgColor, int bgColor, int gravity, float scale) {
        repository.saveTheme(fgColor, bgColor, gravity, scale);
    }
}
