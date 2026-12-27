package app.hereisswapnil.dot.feature.audio.domain.model;

import java.util.Collections;
import java.util.List;

/**
 * Immutable snapshot of a connected Bluetooth headset device.
 *
 * <p>Battery values are in percent (0–100), or {@link #BATTERY_UNKNOWN} (-1) when unavailable.
 */
public final class HeadsetDevice {

    public static final int BATTERY_UNKNOWN = -1;

    public final String            name;
    public final String            address;
    public final String            companionApp;
    public final int               batteryCombined;
    public final int               batteryLeft;
    public final int               batteryRight;
    public final int               batteryCase;
    public final HeadsetMode       activeMode;
    public final List<HeadsetMode> supportedModes;
    public final boolean           isControllable;
    public final boolean           isConnected;

    private HeadsetDevice(Builder b) {
        this.name            = b.name;
        this.address         = b.address;
        this.companionApp    = b.companionApp;
        this.batteryCombined = b.batteryCombined;
        this.batteryLeft     = b.batteryLeft;
        this.batteryRight    = b.batteryRight;
        this.batteryCase     = b.batteryCase;
        this.activeMode      = b.activeMode;
        this.supportedModes  = b.supportedModes != null
                ? Collections.unmodifiableList(b.supportedModes)
                : Collections.emptyList();
        this.isControllable  = b.isControllable;
        this.isConnected     = b.isConnected;
    }

    public boolean hasPerBudBattery() {
        return batteryLeft != BATTERY_UNKNOWN || batteryRight != BATTERY_UNKNOWN;
    }

    public String batteryLabel() {
        java.util.StringJoiner levels = new java.util.StringJoiner("  ");
        if (valid(batteryLeft)) levels.add("L " + batteryLeft + "%");
        if (valid(batteryRight)) levels.add("R " + batteryRight + "%");
        if (levels.length() == 0 && valid(batteryCombined)) levels.add(batteryCombined + "%");
        if (valid(batteryCase)) levels.add("Case " + batteryCase + "%");
        return levels.toString();
    }

    private static boolean valid(int value) { return value >= 0 && value <= 100; }

    public boolean hasBatteryInfo() {
        return batteryCombined != BATTERY_UNKNOWN
                || batteryLeft != BATTERY_UNKNOWN
                || batteryRight != BATTERY_UNKNOWN
                || batteryCase != BATTERY_UNKNOWN;
    }

    public int lowestBattery() {
        int min = Integer.MAX_VALUE;
        if (batteryCombined != BATTERY_UNKNOWN) min = Math.min(min, batteryCombined);
        if (batteryLeft != BATTERY_UNKNOWN)     min = Math.min(min, batteryLeft);
        if (batteryRight != BATTERY_UNKNOWN)    min = Math.min(min, batteryRight);
        if (batteryCase != BATTERY_UNKNOWN)     min = Math.min(min, batteryCase);
        return min == Integer.MAX_VALUE ? BATTERY_UNKNOWN : min;
    }

    @Override
    public String toString() {
        return "HeadsetDevice{name='" + name + "', address='" + address
                + "', mode=" + activeMode + ", controllable=" + isControllable
                + ", connected=" + isConnected + "}";
    }

    public static final class Builder {
        String            name            = "";
        String            address         = "";
        String            companionApp    = null;
        int               batteryCombined = BATTERY_UNKNOWN;
        int               batteryLeft     = BATTERY_UNKNOWN;
        int               batteryRight    = BATTERY_UNKNOWN;
        int               batteryCase     = BATTERY_UNKNOWN;
        HeadsetMode       activeMode      = null;
        List<HeadsetMode> supportedModes  = Collections.emptyList();
        boolean           isControllable  = false;
        boolean           isConnected     = false;

        public Builder name(String v)                      { this.name            = v; return this; }
        public Builder address(String v)                   { this.address         = v; return this; }
        public Builder companionApp(String v)              { this.companionApp    = v; return this; }
        public Builder batteryCombined(int v)              { this.batteryCombined = v; return this; }
        public Builder batteryLeft(int v)                  { this.batteryLeft     = v; return this; }
        public Builder batteryRight(int v)                 { this.batteryRight    = v; return this; }
        public Builder batteryCase(int v)                  { this.batteryCase     = v; return this; }
        public Builder activeMode(HeadsetMode v)           { this.activeMode      = v; return this; }
        public Builder supportedModes(List<HeadsetMode> v) { this.supportedModes  = v; return this; }
        public Builder isControllable(boolean v)           { this.isControllable  = v; return this; }
        public Builder isConnected(boolean v)              { this.isConnected     = v; return this; }

        public HeadsetDevice build() { return new HeadsetDevice(this); }
    }
}
