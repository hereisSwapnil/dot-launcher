package app.hereisswapnil.dot.feature.home.presentation;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PageOverviewTest {
    @Test public void homeIsFixedAndCannotBeDisplaced() {
        assertEquals(0, PageOverview.destination(0,3,210,100));
        assertEquals(1, PageOverview.destination(1,3,-210,100));
        assertEquals(1, PageOverview.destination(1,1,210,100));
    }

    @Test public void moveOnePageInEitherDirection() {
        assertEquals(3, PageOverview.destination(2,4,300,100));
        assertEquals(1, PageOverview.destination(2,4,-300,100));
        assertEquals(4, PageOverview.destination(4,4,300,100));
    }

    @Test public void slightMovementAndReversalPreserveSelection() {
        assertEquals(2, PageOverview.destination(2,3,-99,100));
        assertEquals(2, PageOverview.destination(2,3,0,100));
    }
}
