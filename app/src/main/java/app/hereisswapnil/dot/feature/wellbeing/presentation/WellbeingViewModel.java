package app.hereisswapnil.dot.feature.wellbeing.presentation;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.hereisswapnil.dot.feature.wellbeing.data.datasource.UsageStatsDataSource;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;
import app.hereisswapnil.dot.feature.wellbeing.domain.usecase.CheckMindfulDelayUseCase;

/**
 * ViewModel for digital-wellbeing features (screen time + mindful delay).
 */
public final class WellbeingViewModel {

    public interface Observer {
        void onStateChanged(WellbeingUiState state);
    }

    public static final class WellbeingUiState {
        public final boolean enabled;
        public final boolean permissionGranted;
        public final String  formattedScreenTime;

        public WellbeingUiState(boolean enabled, boolean permissionGranted, String formattedScreenTime) {
            this.enabled             = enabled;
            this.permissionGranted   = permissionGranted;
            this.formattedScreenTime = formattedScreenTime;
        }
    }

    private static final long REFRESH_INTERVAL_MS = 60_000L;

    private final WellbeingRepository      repository;
    private final CheckMindfulDelayUseCase checkMindfulDelay;
    private final Handler                  main = new Handler(Looper.getMainLooper());
    private final ExecutorService          executor = Executors.newSingleThreadExecutor();

    private Observer         observer;
    private WellbeingUiState currentState = new WellbeingUiState(true, false, "");
    private volatile long    lastRefresh  = 0L;

    public WellbeingViewModel(WellbeingRepository repository) {
        this.repository        = repository;
        this.checkMindfulDelay = new CheckMindfulDelayUseCase(repository);
    }

    public void setObserver(Observer observer) {
        this.observer = observer;
        if (observer != null) observer.onStateChanged(currentState);
    }

    public void destroy() {
        this.observer = null;
        executor.shutdownNow();
    }

    public void refreshIfStale() {
        boolean enabled = repository.isScreenTimeEnabled();
        if (!enabled) {
            emit(new WellbeingUiState(false, false, ""));
            return;
        }
        if (!repository.isUsagePermissionGranted()) {
            emit(new WellbeingUiState(true, false, "Tap to show screen time"));
            return;
        }
        if (System.currentTimeMillis() - lastRefresh < REFRESH_INTERVAL_MS && !currentState.formattedScreenTime.isEmpty()) {
            emit(new WellbeingUiState(true, true, currentState.formattedScreenTime));
            return;
        }

        lastRefresh = System.currentTimeMillis();
        executor.execute(() -> {
            long ms = repository.getDailyScreenTimeMs();
            String text = UsageStatsDataSource.format(ms) + " screen time today";
            main.post(() -> emit(new WellbeingUiState(true, true, text)));
        });
    }

    public boolean isPermissionGranted() {
        return repository.isUsagePermissionGranted();
    }

    public boolean shouldDelayLaunch(String appKey) {
        return checkMindfulDelay.execute(appKey);
    }

    public int getDelaySeconds() {
        return repository.getDelaySeconds();
    }

    public boolean isStrictDelay() {
        return repository.isStrictDelay();
    }

    public void toggleDelayedApp(String appKey) {
        repository.toggleDelayedApp(appKey);
    }

    private void emit(WellbeingUiState state) {
        this.currentState = state;
        if (observer != null) observer.onStateChanged(state);
    }
}
