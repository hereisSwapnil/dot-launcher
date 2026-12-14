package app.hereisswapnil.dot.feature.wellbeing.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.wellbeing.data.datasource.UsageStatsDataSource;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;

/**
 * UsageStatsManager + SharedPreferences-backed implementation of {@link WellbeingRepository}.
 */
public final class WellbeingRepositoryImpl implements WellbeingRepository {

    private static final String KEY_SCREENTIME   = "screentime";
    private static final String KEY_DELAY_SEC    = "delaySec";
    private static final String KEY_STRICT_DELAY = "strictDelay";
    private static final String KEY_DELAYED      = "delayed";

    private final UsageStatsDataSource dataSource;
    private final SharedPreferences prefs;
    private final PresetRegistry presets;

    public WellbeingRepositoryImpl(Context context, PresetRegistry presets) {
        Context app = context.getApplicationContext();
        this.dataSource = new UsageStatsDataSource(app);
        this.prefs = PrefKeys.prefs(app);
        this.presets = presets;
    }

    @Override
    public boolean isUsagePermissionGranted() {
        return dataSource.isGranted();
    }

    @Override
    public Map<String, Long> getUsageByPackage(int hours) {
        return dataSource.queryUsageMs(hours);
    }

    @Override
    public long getDailyScreenTimeMs() {
        return dataSource.todayMs();
    }

    @Override
    public boolean isMindfulDelayRequired(String appKey) {
        if (appKey == null || appKey.isEmpty()) return false;
        return getDelayedAppKeys().contains(appKey);
    }

    @Override
    public boolean isScreenTimeEnabled() {
        return prefs.getBoolean(KEY_SCREENTIME, presets.defaults().screenTime);
    }

    @Override
    public void setScreenTimeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SCREENTIME, enabled).apply();
    }

    @Override
    public int getDelaySeconds() {
        return prefs.getInt(KEY_DELAY_SEC, presets.defaults().delaySeconds);
    }

    @Override
    public void setDelaySeconds(int seconds) {
        prefs.edit().putInt(KEY_DELAY_SEC, seconds).apply();
    }

    @Override
    public boolean isStrictDelay() {
        return prefs.getBoolean(KEY_STRICT_DELAY, presets.defaults().strictDelay);
    }

    @Override
    public Set<String> getDelayedAppKeys() {
        return new HashSet<>(prefs.getStringSet(KEY_DELAYED, Collections.emptySet()));
    }

    @Override
    public void toggleDelayedApp(String appKey) {
        Set<String> s = getDelayedAppKeys();
        if (!s.remove(appKey)) s.add(appKey);
        prefs.edit().putStringSet(KEY_DELAYED, s).apply();
    }
}
