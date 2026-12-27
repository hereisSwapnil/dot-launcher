package app.hereisswapnil.dot.feature.audio.presentation;

import java.util.List;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;
import app.hereisswapnil.dot.feature.audio.domain.repository.AudioRepository;
import app.hereisswapnil.dot.feature.audio.domain.usecase.SetAncModeUseCase;
import app.hereisswapnil.dot.feature.audio.domain.usecase.ZapHeadsetUseCase;

/**
 * ViewModel for Bluetooth headset status, noise-control modes, and Zap.
 */
public final class AudioViewModel implements AudioRepository.Listener {

    public interface Observer {
        void onAudioStateChanged(AudioUiState state);
    }

    private final AudioRepository   repository;
    private final ZapHeadsetUseCase zapHeadset;
    private final SetAncModeUseCase setModeUseCase;

    private AudioUiState currentState = AudioUiState.disconnected();
    private Observer     observer;

    public AudioViewModel(AudioRepository repository) {
        this.repository     = repository;
        this.zapHeadset     = new ZapHeadsetUseCase(repository);
        this.setModeUseCase = new SetAncModeUseCase(repository);
        repository.addListener(this);
        this.currentState   = AudioUiState.from(repository.getConnectedDevices());
    }

    public void setObserver(Observer observer) {
        this.observer = observer;
        if (observer != null) observer.onAudioStateChanged(currentState);
    }

    public void destroy() {
        repository.removeListener(this);
        this.observer = null;
    }

    public void start() { repository.start(); }
    public void stop()  { repository.stop(); }
    public void sync()  { repository.sync(); }
    public boolean isPermissionGranted() { return repository.isPermissionGranted(); }

    public AudioRepository.ZapResult zap() {
        return zapHeadset.execute();
    }

    public List<HeadsetDevice> pairedAudio() { return repository.pairedAudio(); }
    public AudioRepository.ZapResult connect(String address) { return repository.connect(address); }

    public void cycleMode() {
        setModeUseCase.cycleNext();
    }

    public void setMode(HeadsetMode mode) {
        setModeUseCase.execute(mode);
    }

    public AudioUiState getState() {
        return currentState;
    }

    @Override
    public void onDevicesChanged(List<HeadsetDevice> devices) {
        this.currentState = AudioUiState.from(devices);
        if (observer != null) observer.onAudioStateChanged(currentState);
    }
}
