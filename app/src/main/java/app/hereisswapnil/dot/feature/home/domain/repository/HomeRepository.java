package app.hereisswapnil.dot.feature.home.domain.repository;

import java.util.List;

import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;

/**
 * Contract for reading and mutating home-screen favourites, dock entries, and icon pages.
 */
public interface HomeRepository {

    List<HomeFavorite> getFavorites();
    List<HomeFavorite> addFavorite(String key);
    List<HomeFavorite> removeFavorite(String key);
    List<HomeFavorite> reorderFavorite(String key, int newPosition);
    void saveFavoriteKeys(List<String> keys);

    List<String> getDockEntries();
    void saveDockEntries(List<String> entries);

    List<IconPage> getIconPages();
    void savePageApps(String pageId, List<String> appKeys);
    void renamePage(String pageId, String name);
    String createPageAfter(int index, String name);
    void movePageLeft(int index);
    void deletePage(String pageId);
}
