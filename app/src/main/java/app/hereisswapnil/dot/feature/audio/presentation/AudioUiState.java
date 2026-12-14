package app.hereisswapnil.dot.feature.audio.presentation;

import java.util.Collections;
import java.util.List;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;

/**
 * Immutable UI state for the audio / headset status and noise-control bar.
 */
public final class AudioUiState {

    public final List<HeadsetDevice> devices;
    public final HeadsetDevice       controllableDevice;
    public final boolean             isConnected;
    public final String              deviceName;
    public final int                 batteryLeft;
    public final int                 batteryRight;
    public final int                 batteryCase;
    public final HeadsetMode         activeMode;

    private AudioUiState(List<HeadsetDevice> devices, HeadsetDevice controllableDevice) {
        this.devices = devices != null ? Collections.unmodifiableList(devices) : Collections.emptyList();
        this.controllableDevice = controllableDevice;
        HeadsetDevice primary = controllableDevice != null
                ? controllableDevice
                : (this.devices.isEmpty() ? null : this.devices.get(0));
        if (primary != null) {
            this.isConnected  = primary.isConnected;
            this.deviceName   = primary.name;
            this.batteryLeft  = primary.batteryLeft;
            this.batteryRight = primary.batteryRight;
            this.batteryCase  = primary.batteryCase;
            this.activeMode   = primary.activeMode;
        } else {
            this.isConnected  = false;
            this.deviceName   = "";
            this.batteryLeft  = HeadsetDevice.BATTERY_UNKNOWN;
            this.batteryRight = HeadsetDevice.BATTERY_UNKNOWN;
            this.batteryCase  = HeadsetDevice.BATTERY_UNKNOWN;
            this.activeMode   = null;
        }
    }

    public static AudioUiState disconnected() {
        return new AudioUiState(Collections.emptyList(), null);
    }

    public static AudioUiState from(List<HeadsetDevice> devices) {
        HeadsetDevice controllable = null;
        if (devices != null) {
            for (HeadsetDevice d : devices) {
                if (d.isControllable) controllable = d;
            }
        }
        return new AudioUiState(devices, controllable);
    }
}
