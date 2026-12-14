package app.hereisswapnil.dot.feature.drawer.domain.repository;

import java.util.List;
import java.util.Set;

import app.hereisswapnil.dot.core.model.InstalledApp;

public interface AppRepository {
    List<InstalledApp> getAllApps();

    Set<String> getHiddenKeys();
    void toggleHidden(String appKey);

    String getEffectiveLabel(InstalledApp app);
    void setCustomLabel(String appKey, String customLabel);
}
