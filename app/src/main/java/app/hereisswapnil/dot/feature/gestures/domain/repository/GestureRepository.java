package app.hereisswapnil.dot.feature.gestures.domain.repository;

import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;

/** Contract: map a gesture to its configured action id. */
public interface GestureRepository {
    /** Returns the canonical action id bound to {@code gesture}, or the default if none set. */
    String getActionId(GestureType gesture);

    /** Persist a new action id for {@code gesture}. */
    void setActionId(GestureType gesture, String actionId);
}
