package app.hereisswapnil.dot.feature.navigation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RunCueParserTest {
    @Test public void separatesTheDistanceFromMapsTextWithNonBreakingSpaces() {
        RunGuidance.Cue cue = RunCueParser.parse("0\u00a0m", "towards the park", "",
                "8 min · 550\u00a0m · 7:37 pm ETA");
        assertEquals("0\u00a0m", cue.distance());
        assertEquals("towards the park", cue.instruction());
        assertEquals("8 min · 550\u00a0m · 7:37 pm ETA", cue.detail());
    }

    @Test public void doesNotTreatStreetNamesAsDirections() {
        RunGuidance.Cue cue = RunCueParser.parse("120 m", "Towards Right Bank Road", "", "");
        assertEquals(RunGuidance.Maneuver.GUIDANCE, cue.maneuver());
        assertEquals(RunGuidance.Maneuver.LEFT,
                RunCueParser.parse("120 m", "Turn left onto Park Lane", "", "").maneuver());
    }
}
