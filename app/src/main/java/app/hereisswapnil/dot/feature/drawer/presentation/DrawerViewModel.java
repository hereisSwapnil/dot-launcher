package app.hereisswapnil.dot.feature.drawer.presentation;

import android.os.Handler;
import android.os.Looper;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.feature.drawer.domain.repository.AppRepository;
import app.hereisswapnil.dot.feature.drawer.domain.usecase.SearchAppsUseCase;

/**
 * ViewModel for installed apps and the app drawer.
 */
public class DrawerViewModel {
    private final AppRepository     appRepository;
    private final SearchAppsUseCase searchUseCase;
    private final Handler           main = new Handler(Looper.getMainLooper());
    private final ExecutorService   executor = Executors.newSingleThreadExecutor();

    private DrawerUiState           state = DrawerUiState.empty();
    private Consumer<DrawerUiState> listener;
    private Runnable                onAppsReloaded;

    private List<InstalledApp> cachedApps = Collections.emptyList();
    private final Map<String, InstalledApp> byKey = new HashMap<>();

    public DrawerViewModel(AppRepository repo, SearchAppsUseCase search) {
        this.appRepository = repo;
        this.searchUseCase = search;
    }

    public void setListener(Consumer<DrawerUiState> l) {
        this.listener = l;
        if (l != null) l.accept(state);
    }

    public void setOnAppsReloaded(Runnable callback) {
        this.onAppsReloaded = callback;
    }

    public void destroy() {
        this.listener = null;
        this.onAppsReloaded = null;
        executor.shutdownNow();
    }

    public void reload() {
        executor.execute(() -> {
            List<InstalledApp> all = appRepository.getAllApps();
            main.post(() -> {
                cachedApps = new ArrayList<>(all);
                byKey.clear();
                for (InstalledApp a : cachedApps) byKey.put(a.key, a);
                sortAndFilter(state.query);
                if (onAppsReloaded != null) onAppsReloaded.run();
            });
        });
    }

    public void refreshSortAndFilter() {
        sortAndFilter(state.query);
    }

    public void onQueryChanged(String query) {
        applyFilter(query == null ? "" : query);
    }

    public void setVisible(boolean visible) {
        emit(new DrawerUiState(state.query, state.apps, visible));
    }

    public List<InstalledApp> getAllApps() {
        return Collections.unmodifiableList(cachedApps);
    }

    public InstalledApp getByKey(String key) {
        return byKey.get(key);
    }

    public String label(InstalledApp app) {
        return appRepository.getEffectiveLabel(app);
    }

    public void rename(String appKey, String customLabel) {
        appRepository.setCustomLabel(appKey, customLabel);
        sortAndFilter(state.query);
    }

    public void toggleHidden(String appKey) {
        appRepository.toggleHidden(appKey);
        applyFilter(state.query);
    }

    private void sortAndFilter(String query) {
        Collator c = Collator.getInstance();
        cachedApps.sort((x, y) -> c.compare(label(x), label(y)));
        applyFilter(query);
    }

    private void applyFilter(String query) {
        Set<String> hiddenKeys = appRepository.getHiddenKeys();
        List<InstalledApp> filtered = searchUseCase.execute(cachedApps, query, hiddenKeys, this::label);
        emit(new DrawerUiState(query, filtered, state.isVisible));
    }

    private void emit(DrawerUiState next) {
        state = next;
        if (listener != null) listener.accept(state);
    }
}
