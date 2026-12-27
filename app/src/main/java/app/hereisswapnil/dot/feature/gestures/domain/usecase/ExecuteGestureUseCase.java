package app.hereisswapnil.dot.feature.gestures.domain.usecase;

import app.hereisswapnil.dot.core.action.ActionExecutor;
import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;
import app.hereisswapnil.dot.feature.gestures.domain.repository.GestureRepository;

/**
 * Use-case: given a recognized gesture, resolve the user's configured action
 * and execute it via the {@link ActionExecutor} port.
 *
 * <p>Domain-safe: depends only on the {@link ActionExecutor} <em>interface</em>
 * in {@code core/action} — never on {@code ActionExecutorImpl} or any
 * Android platform class.
 */
public final class ExecuteGestureUseCase {

    private final GestureRepository repository;
    private final ActionExecutor    executor;
    private final ActionExecutor.HostCallbacks host;

    /**
     * @param repository gesture→action binding store
     * @param executor   injected platform implementation
     * @param host       activity callbacks (openDrawer, zapBluetooth, openSettings)
     */
    public ExecuteGestureUseCase(GestureRepository repository,
                                 ActionExecutor executor,
                                 ActionExecutor.HostCallbacks host) {
        this.repository = repository;
        this.executor   = executor;
        this.host       = host;
    }

    /**
     * Resolve and execute the action bound to {@code gesture}.
     * No-op when gesture is null.
     */
    public void execute(GestureType gesture) {
        if (gesture == null) return;
        String actionId = repository.getActionId(gesture);
        executor.execute(actionId, host);
    }

    public void executeAction(String actionId) {
        if (actionId == null || actionId.trim().isEmpty()) return;
        executor.execute(actionId, host);
    }
}
