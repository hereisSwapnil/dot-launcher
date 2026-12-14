package app.hereisswapnil.dot.feature.gestures.presentation;

import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;

/**
 * Bridges {@link CanvasGestureDetector} events to {@link GestureViewModel}.
 */
public class GestureDispatcher implements CanvasGestureDetector.Callback {
    private final GestureViewModel viewModel;

    public GestureDispatcher(GestureViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void onGesture(GestureType gesture) {
        viewModel.onGesture(gesture);
    }
}
