package app.hereisswapnil.dot.feature.home.presentation;

import static app.hereisswapnil.dot.feature.home.presentation.HorizontalPagerController.releaseTarget;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HorizontalPagerControllerTest {
    @Test public void cancelIgnoresBothDistanceAndVelocity() {
        assertEquals(-1, releaseTarget(-1, 3, true, -800, 0, 900, -1200, 400));
        assertEquals(1, releaseTarget(1, 3, true, 800, 0, 900, 1200, 400));
    }

    @Test public void tappingDuringSettleKeepsDestination() {
        assertEquals(1, releaseTarget(1, 3, false, 650, 650, 900, 0, 400));
    }

    @Test public void newSwipeCountsMovementSinceInterruption() {
        assertEquals(2, releaseTarget(1, 3, false, 200, 650, 900, 0, 400));
    }

    @Test public void normalReleaseHonorsDistanceAndFling() {
        assertEquals(0, releaseTarget(-1, 3, false, -301, 0, 900, 0, 400));
        assertEquals(0, releaseTarget(1, 3, false, 50, 0, 900, 500, 400));
        assertEquals(1, releaseTarget(1, 3, false, -299, 0, 900, -399, 400));
    }

    @Test public void releaseCannotExceedPageBounds() {
        assertEquals(-1, releaseTarget(-1, 0, false, -500, 0, 900, -800, 400));
        assertEquals(-2, releaseTarget(-1, 2, false, 500, 0, 900, 800, 400));
        assertEquals(-2, releaseTarget(-2, 2, false, 500, 0, 900, 800, 400));
        assertEquals(-1, releaseTarget(-2, 0, false, -500, 0, 900, -800, 400));
        assertEquals(1, releaseTarget(1, 2, false, -500, 0, 900, -800, 400));
    }
}
