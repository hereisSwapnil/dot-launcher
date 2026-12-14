package app.hereisswapnil.dot.feature.settings.domain.usecase;

import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;

/**
 * Use-case: export all launcher configuration as a JSON string.
 *
 * <p>No Android API touches here — JSON serialisation is in the data layer.
 */
public final class ExportConfigUseCase {

    private final SettingsRepository repository;

    public ExportConfigUseCase(SettingsRepository repository) {
        this.repository = repository;
    }

    /**
     * @return Pretty-printed JSON of all launcher prefs.
     *         Returns {@code "{}"} on failure.
     */
    public String execute() {
        return repository.exportConfigJson();
    }
}
