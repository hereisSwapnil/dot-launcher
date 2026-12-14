package app.hereisswapnil.dot.feature.home.domain.usecase;

import java.util.List;

import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.repository.HomeRepository;

/**
 * Use-case: return the ordered home-screen favourites list.
 *
 * <p>Single-responsibility wrapper around {@link HomeRepository#getFavorites()}.
 * Having a dedicated class makes it easy to add caching, logging, or
 * business rules later without touching the repository or ViewModel.
 */
public final class GetFavoritesUseCase {

    private final HomeRepository repository;

    public GetFavoritesUseCase(HomeRepository repository) {
        this.repository = repository;
    }

    /**
     * @return Ordered (by position) snapshot of home-screen favourites.
     *         Returns an empty list when no favourites are saved.
     */
    public List<HomeFavorite> execute() {
        return repository.getFavorites();
    }
}
