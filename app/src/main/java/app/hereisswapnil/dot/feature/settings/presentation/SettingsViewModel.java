package app.hereisswapnil.dot.feature.settings.presentation;

import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;
import app.hereisswapnil.dot.feature.settings.domain.usecase.ApplyThemeUseCase;
import app.hereisswapnil.dot.feature.settings.domain.usecase.ExportConfigUseCase;

/**
 * ViewModel for launcher appearance & settings.
 */
public final class SettingsViewModel implements SettingsRepository.Listener {

    public interface Observer {
        void onSettingsUpdated(String changedKey, SettingsRepository.AppearanceState state);
        default void onConfigExported(String json) {}
    }

    private final ApplyThemeUseCase   applyTheme;
    private final ExportConfigUseCase exportConfig;
    private final SettingsRepository  repository;
    private Observer observer;

    public SettingsViewModel(SettingsRepository repository) {
        this.repository   = repository;
        this.applyTheme   = new ApplyThemeUseCase(repository);
        this.exportConfig = new ExportConfigUseCase(repository);
        repository.addListener(this);
    }

    public void setObserver(Observer observer) {
        this.observer = observer;
        if (observer != null) {
            observer.onSettingsUpdated(null, repository.getAppearance());
        }
    }

    public SettingsRepository.AppearanceState getAppearance() {
        return repository.getAppearance();
    }

    public String  getThemeLabel()        { return repository.getThemeLabel(); }
    public String  getFontLabel()         { return repository.getFontLabel(); }
    public String  getAlignLabel()        { return repository.getAlignLabel(); }
    public int     getCurrentThemeBgColor() { return repository.getCurrentThemeBgColor(); }
    public boolean isWallpaperEnabled()   { return repository.isWallpaperEnabled(); }

    public void cycleTheme()      { repository.cycleTheme(); }
    public void cycleFont()       { repository.cycleFont(); }
    public void cycleAlign()      { repository.cycleAlign(); }
    public void toggleWallpaper() { repository.toggleWallpaper(); }

    public void applyTheme(int fgColor, int bgColor, int gravity, float scale) {
        applyTheme.execute(fgColor, bgColor, gravity, scale);
    }

    public void exportConfig() {
        String json = exportConfig.execute();
        if (observer != null) observer.onConfigExported(json);
    }

    public void destroy() {
        repository.removeListener(this);
        observer = null;
    }

    @Override
    public void onSettingsChanged(String key, SettingsRepository.AppearanceState state) {
        if (observer != null) observer.onSettingsUpdated(key, state);
    }
}
