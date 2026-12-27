package app.hereisswapnil.dot.feature.audio.data.repository;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import org.junit.Test;

import static org.junit.Assert.*;

public class HeadphonesTest {
    @Test public void hidesUnknownAndInvalidBatteryLevels() {
        assertEquals("", new HeadsetDevice.Builder().batteryCombined(101).build().batteryLabel());
        assertEquals("0%", new HeadsetDevice.Builder().batteryCombined(0).build().batteryLabel());
        assertEquals("62%  Case 93%", new HeadsetDevice.Builder().batteryCombined(62)
                .batteryCase(93).build().batteryLabel());
    }

    @Test public void showsReportedBudsWithoutRepeatingCombinedLevel() {
        assertEquals("L 82%  R 87%", new HeadsetDevice.Builder().batteryCombined(82)
                .batteryLeft(82).batteryRight(87).build().batteryLabel());
        assertEquals("R 44%", new HeadsetDevice.Builder().batteryRight(44).build().batteryLabel());
    }

    @Test public void matchesConfiguredNamesAndExactAddresses() {
        assertTrue(AudioRepositoryImpl.matches("Buds, Max","AA:BB","My buds Pro"));
        assertTrue(AudioRepositoryImpl.matches("aa:bb","AA:BB","Studio"));
        assertFalse(AudioRepositoryImpl.matches("AA, ,","AA:BB","Studio"));
        assertFalse(AudioRepositoryImpl.matches("","AA:BB","Studio"));
    }
}
