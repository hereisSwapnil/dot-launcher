package app.hereisswapnil.dot.feature.gestures.presentation;

import app.hereisswapnil.dot.core.action.ActionExecutor;
import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;
import app.hereisswapnil.dot.feature.gestures.domain.repository.GestureRepository;
import app.hereisswapnil.dot.feature.gestures.domain.usecase.ExecuteGestureUseCase;

/**
 * ViewModel for the gesture subsystem.
 *
 * <p>Bridges raw gesture recognition (from {@link CanvasGestureDetector} and
 * {@link GestureDispatcher}) to {@link ExecuteGestureUseCase}.
 */
public final class GestureViewModel {

    private final GestureRepository repository;
    private final ActionExecutor    executor;
    private ExecuteGestureUseCase   executeGesture;

    public GestureViewModel(GestureRepository repository,
                            ActionExecutor executor,
                            ActionExecutor.HostCallbacks host) {
        this.repository     = repository;
        this.executor       = executor;
        this.executeGesture = new ExecuteGestureUseCase(repository, executor, host);
    }

    /** Called by {@link GestureDispatcher} when a gesture is recognized. */
    public void onGesture(GestureType gesture) {
        executeGesture.execute(gesture);
    }

    public void onAction(String actionId) {
        executeGesture.executeAction(actionId);
    }

    /** Update the host callbacks (e.g. after Activity recreation). */
    public void updateHost(ActionExecutor.HostCallbacks host) {
        this.executeGesture = new ExecuteGestureUseCase(repository, executor, host);
    }
}
