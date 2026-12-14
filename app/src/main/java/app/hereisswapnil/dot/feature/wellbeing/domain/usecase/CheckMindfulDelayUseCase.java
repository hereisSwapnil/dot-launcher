package app.hereisswapnil.dot.feature.wellbeing.domain.usecase;

import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;

/**
 * Use-case: determine whether a mindful delay should interrupt the user
 * before launching a given app.
 */
public final class CheckMindfulDelayUseCase {

    private final WellbeingRepository repository;

    public CheckMindfulDelayUseCase(WellbeingRepository repository) {
        this.repository = repository;
    }

    public boolean execute(String appKey) {
        return repository.isMindfulDelayRequired(appKey);
    }
}
