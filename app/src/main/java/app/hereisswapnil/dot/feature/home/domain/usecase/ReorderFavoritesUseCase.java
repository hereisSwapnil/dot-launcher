package app.hereisswapnil.dot.feature.home.domain.usecase;

import java.util.List;

import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.repository.HomeRepository;

/**
 * Use-case: move a home-screen favourite to a new position.
 *
 * <p>Guards against out-of-range positions and no-op moves so callers
 * (ViewModels, drag-drop handlers) don't need to repeat those checks.
 */
public final class ReorderFavoritesUseCase {

    private final HomeRepository repository;

    public ReorderFavoritesUseCase(HomeRepository repository) {
        this.repository = repository;
    }

    /**
     * Moves {@code key} to {@code newPosition} in the favourites list.
     *
     * @param key         the app-key or shortcut-key to move
     * @param newPosition zero-based target index (clamped to valid range)
     * @return updated ordered list; unchanged if key is not found
     */
    public List<HomeFavorite> execute(String key, int newPosition) {
        if (key == null || key.isEmpty()) {
            return repository.getFavorites();
        }
        List<HomeFavorite> current = repository.getFavorites();
        int clamped = Math.max(0, Math.min(newPosition, current.size() - 1));
        return repository.reorderFavorite(key, clamped);
    }
}
