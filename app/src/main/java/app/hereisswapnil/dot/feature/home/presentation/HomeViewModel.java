package app.hereisswapnil.dot.feature.home.presentation;

import java.util.List;

import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import app.hereisswapnil.dot.feature.home.domain.repository.HomeRepository;
import app.hereisswapnil.dot.feature.home.domain.usecase.GetFavoritesUseCase;
import app.hereisswapnil.dot.feature.home.domain.usecase.ReorderFavoritesUseCase;

/**
 * ViewModel for the home screen (favorites, dock, icon pages, and theme).
 */
public final class HomeViewModel {

    public interface Observer {
        void onStateChanged(HomeUiState state);
    }

    private HomeUiState currentState;
    private Observer    observer;

    private final GetFavoritesUseCase     getFavorites;
    private final ReorderFavoritesUseCase reorderFavorites;
    private final HomeRepository          repository;

    public HomeViewModel(HomeRepository repository) {
        this.repository       = repository;
        this.getFavorites     = new GetFavoritesUseCase(repository);
        this.reorderFavorites = new ReorderFavoritesUseCase(repository);
        this.currentState     = new HomeUiState.Builder().build();
    }

    public void setObserver(Observer observer) {
        this.observer = observer;
        if (observer != null) observer.onStateChanged(currentState);
    }

    public void load() {
        List<HomeFavorite> favs = getFavorites.execute();
        List<String> dock       = repository.getDockEntries();
        List<IconPage> pages    = repository.getIconPages();
        emit(currentState.toBuilder()
                .favorites(favs)
                .dockEntries(dock)
                .pages(pages)
                .build());
    }

    public void addFavorite(String key) {
        emit(currentState.withFavorites(repository.addFavorite(key)));
    }

    public void removeFavorite(String key) {
        emit(currentState.withFavorites(repository.removeFavorite(key)));
    }

    public void saveFavorites(List<String> keys) {
        repository.saveFavoriteKeys(keys);
        load();
    }

    public void reorderFavorite(String key, int newPosition) {
        emit(currentState.withFavorites(reorderFavorites.execute(key, newPosition)));
    }

    public void saveDockEntries(List<String> entries) {
        repository.saveDockEntries(entries);
        load();
    }

    public void savePageApps(String pageId, List<String> appKeys) {
        repository.savePageApps(pageId, appKeys);
        load();
    }

    public void renamePage(String pageId, String name) {
        repository.renamePage(pageId, name);
        load();
    }

    public String createPageAfter(int index, String name) {
        String id = repository.createPageAfter(index, name);
        load();
        return id;
    }

    public void movePageLeft(int index) {
        repository.movePageLeft(index);
        load();
    }

    public void deletePage(String pageId) {
        repository.deletePage(pageId);
        load();
    }

    public void applyTheme(int fgColor, int bgColor, int gravity, float scale) {
        emit(currentState.toBuilder()
                .fgColor(fgColor)
                .bgColor(bgColor)
                .gravity(gravity)
                .scale(scale)
                .build());
    }

    public HomeUiState getState() {
        return currentState;
    }

    private void emit(HomeUiState newState) {
        this.currentState = newState;
        if (observer != null) observer.onStateChanged(newState);
    }
}
