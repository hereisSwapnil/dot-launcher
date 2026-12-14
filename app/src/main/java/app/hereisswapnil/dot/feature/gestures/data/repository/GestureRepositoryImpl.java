package app.hereisswapnil.dot.feature.gestures.data.repository;

import app.hereisswapnil.dot.feature.gestures.data.datasource.GestureCatalog;
import app.hereisswapnil.dot.feature.gestures.data.datasource.GestureLocalDataSource;
import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;
import app.hereisswapnil.dot.feature.gestures.domain.repository.GestureRepository;

/**
 * Implementation of {@link GestureRepository} backed by {@link GestureLocalDataSource}
 * and {@link GestureCatalog}.
 */
public final class GestureRepositoryImpl implements GestureRepository {

    private final GestureLocalDataSource dataSource;
    private final GestureCatalog         catalog;

    public GestureRepositoryImpl(GestureLocalDataSource dataSource, GestureCatalog catalog) {
        this.dataSource = dataSource;
        this.catalog    = catalog;
    }

    @Override
    public String getActionId(GestureType gesture) {
        GestureCatalog.Entry e = catalog.byType(gesture);
        if (e == null) return "none";
        return dataSource.getString(e.prefKey, e.defaultAction);
    }

    @Override
    public void setActionId(GestureType gesture, String actionId) {
        GestureCatalog.Entry e = catalog.byType(gesture);
        if (e != null) dataSource.putString(e.prefKey, actionId);
    }
}
