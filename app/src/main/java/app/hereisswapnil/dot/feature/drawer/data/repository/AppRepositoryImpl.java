package app.hereisswapnil.dot.feature.drawer.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.drawer.data.datasource.AppsLocalDataSource;
import app.hereisswapnil.dot.feature.drawer.domain.repository.AppRepository;

public final class AppRepositoryImpl implements AppRepository {

    private static final String KEY_HIDDEN       = "hidden";
    private static final String KEY_LABEL_PREFIX = "label:";

    private final AppsLocalDataSource dataSource;
    private final SharedPreferences prefs;

    public AppRepositoryImpl(Context context, AppsLocalDataSource dataSource) {
        this.dataSource = dataSource;
        this.prefs = PrefKeys.prefs(context.getApplicationContext());
    }

    @Override
    public List<InstalledApp> getAllApps() {
        return dataSource.load();
    }

    @Override
    public Set<String> getHiddenKeys() {
        return new HashSet<>(prefs.getStringSet(KEY_HIDDEN, Collections.emptySet()));
    }

    @Override
    public void toggleHidden(String appKey) {
        Set<String> s = getHiddenKeys();
        if (!s.remove(appKey)) s.add(appKey);
        prefs.edit().putStringSet(KEY_HIDDEN, s).apply();
    }

    @Override
    public String getEffectiveLabel(InstalledApp app) {
        return prefs.getString(KEY_LABEL_PREFIX + app.key, app.label);
    }

    @Override
    public void setCustomLabel(String appKey, String customLabel) {
        if (customLabel == null || customLabel.trim().isEmpty()) {
            prefs.edit().remove(KEY_LABEL_PREFIX + appKey).apply();
        } else {
            prefs.edit().putString(KEY_LABEL_PREFIX + appKey, customLabel.trim()).apply();
        }
    }
}
