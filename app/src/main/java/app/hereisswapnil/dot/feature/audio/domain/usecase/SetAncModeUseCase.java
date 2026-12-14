package app.hereisswapnil.dot.feature.audio.domain.usecase;

import java.util.List;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;
import app.hereisswapnil.dot.feature.audio.domain.repository.AudioRepository;

/**
 * Use-case: set or cycle the noise-control mode on the active controllable headset.
 */
public final class SetAncModeUseCase {

    private final AudioRepository repository;

    public SetAncModeUseCase(AudioRepository repository) {
        this.repository = repository;
    }

    public boolean execute(HeadsetMode mode) {
        HeadsetDevice device = repository.getCurrentDevice();
        if (device == null || !device.isConnected || !device.isControllable || mode == null) return false;
        repository.setMode(mode);
        return true;
    }

    public boolean cycleNext() {
        HeadsetDevice device = repository.getCurrentDevice();
        if (device == null || !device.isConnected || !device.isControllable) return false;
        List<HeadsetMode> modes = device.supportedModes;
        if (modes.isEmpty()) return false;
        int idx = device.activeMode != null ? modes.indexOf(device.activeMode) : -1;
        HeadsetMode next = modes.get((idx + 1) % modes.size());
        repository.setMode(next);
        return true;
    }
}
