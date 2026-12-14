package app.hereisswapnil.dot.feature.audio.domain.usecase;

import app.hereisswapnil.dot.feature.audio.domain.repository.AudioRepository;

/**
 * Use-case: trigger reconnect of configured Bluetooth headset(s).
 */
public final class ZapHeadsetUseCase {

    private final AudioRepository repository;

    public ZapHeadsetUseCase(AudioRepository repository) {
        this.repository = repository;
    }

    public AudioRepository.ZapResult execute() {
        return repository.zap();
    }
}
