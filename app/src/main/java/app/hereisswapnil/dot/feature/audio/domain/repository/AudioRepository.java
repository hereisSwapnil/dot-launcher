package app.hereisswapnil.dot.feature.audio.domain.repository;

import java.util.List;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;

/**
 * Contract for observing and controlling Bluetooth audio devices.
 */
public interface AudioRepository {

    interface Listener {
        void onDevicesChanged(List<HeadsetDevice> devices);
    }

    enum ZapResult {
        STARTED,
        ALREADY_CONNECTED,
        NO_PERMISSION,
        BLUETOOTH_DISABLED,
        NO_TARGETS_CONFIGURED,
        NO_PAIRED_MATCH,
        MANUAL_CONNECTION_REQUIRED,
        UNAVAILABLE
    }

    void addListener(Listener listener);
    void removeListener(Listener listener);

    void start();
    void stop();
    void sync();

    boolean isPermissionGranted();
    List<HeadsetDevice> getConnectedDevices();
    HeadsetDevice getCurrentDevice();

    ZapResult zap();
    List<HeadsetDevice> pairedAudio();
    ZapResult connect(String address);
    void setMode(HeadsetMode mode);
}
