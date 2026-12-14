package app.hereisswapnil.dot.feature.home.data.repository;

import java.util.ArrayList;
import java.util.List;

import app.hereisswapnil.dot.feature.home.data.datasource.HomeLocalDataSource;
import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import app.hereisswapnil.dot.feature.home.domain.repository.HomeRepository;

/**
 * SharedPreferences-backed implementation of {@link HomeRepository}.
 */
public final class HomeRepositoryImpl implements HomeRepository {

    private final HomeLocalDataSource dataSource;

    public HomeRepositoryImpl(HomeLocalDataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<HomeFavorite> getFavorites() {
        return toFavorites(dataSource.loadFavoriteKeys());
    }

    @Override
    public List<HomeFavorite> addFavorite(String key) {
        return toFavorites(dataSource.addKey(key));
    }

    @Override
    public List<HomeFavorite> removeFavorite(String key) {
        return toFavorites(dataSource.removeKey(key));
    }

    @Override
    public List<HomeFavorite> reorderFavorite(String key, int newPosition) {
        return toFavorites(dataSource.reorderKey(key, newPosition));
    }

    @Override
    public void saveFavoriteKeys(List<String> keys) {
        dataSource.saveFavoriteKeys(keys);
    }

    @Override
    public List<String> getDockEntries() {
        return dataSource.loadDockKeys();
    }

    @Override
    public void saveDockEntries(List<String> entries) {
        dataSource.saveDockKeys(entries);
    }

    @Override
    public List<IconPage> getIconPages() {
        List<String> ids = dataSource.loadPageIds();
        List<IconPage> pages = new ArrayList<>(ids.size());
        for (String id : ids) {
            String name = dataSource.loadPageName(id);
            List<String> appKeys = dataSource.loadKeyList(HomeLocalDataSource.pageListKey(id));
            pages.add(new IconPage(id, name, appKeys));
        }
        return pages;
    }

    @Override
    public void savePageApps(String pageId, List<String> appKeys) {
        dataSource.saveKeyList(HomeLocalDataSource.pageListKey(pageId), appKeys);
    }

    @Override
    public void renamePage(String pageId, String name) {
        dataSource.savePageName(pageId, name);
    }

    @Override
    public String createPageAfter(int index, String name) {
        List<String> ids = dataSource.loadPageIds();
        String nid = Long.toString(System.currentTimeMillis(), 36);
        int insertAt = Math.max(0, Math.min(index + 1, ids.size()));
        ids.add(insertAt, nid);
        dataSource.savePageName(nid, name);
        dataSource.savePageOrder(ids);
        return nid;
    }

    @Override
    public void movePageLeft(int index) {
        List<String> ids = dataSource.loadPageIds();
        if (index <= 0 || index >= ids.size()) return;
        String id = ids.remove(index);
        ids.add(index - 1, id);
        dataSource.savePageOrder(ids);
    }

    @Override
    public void deletePage(String pageId) {
        List<String> ids = dataSource.loadPageIds();
        if (ids.size() <= 1) return;
        ids.remove(pageId);
        dataSource.deletePageData(pageId, ids);
    }

    private static List<HomeFavorite> toFavorites(List<String> keys) {
        List<HomeFavorite> result = new ArrayList<>(keys.size());
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            if (key != null && !key.isEmpty()) {
                result.add(new HomeFavorite(key, i));
            }
        }
        return result;
    }
}
