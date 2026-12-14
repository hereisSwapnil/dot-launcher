package app.hereisswapnil.dot.feature.wellbeing.domain.repository;

import java.util.Map;
import java.util.Set;

/**
 * Contract for reading digital-wellbeing / screen-time and mindful-delay state.
 */
public interface WellbeingRepository {

    boolean isUsagePermissionGranted();

    Map<String, Long> getUsageByPackage(int hours);

    long getDailyScreenTimeMs();

    boolean isMindfulDelayRequired(String appKey);

    boolean isScreenTimeEnabled();
    void setScreenTimeEnabled(boolean enabled);

    int getDelaySeconds();
    void setDelaySeconds(int seconds);

    boolean isStrictDelay();
    Set<String> getDelayedAppKeys();
    void toggleDelayedApp(String appKey);
}
