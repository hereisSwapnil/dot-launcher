package app.hereisswapnil.dot.feature.wellbeing.domain.usecase;

import java.util.Map;

import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;

/**
 * Use-case: return per-app usage data for the past N hours.
 *
 * <p>The returned map is keyed by package name, value is foreground
 * time in milliseconds.  An empty map means either no usage or
 * the PACKAGE_USAGE_STATS permission is not granted.
 */
public final class GetDailyUsageUseCase {

    private static final int DEFAULT_HOURS = 24;

    private final WellbeingRepository repository;

    public GetDailyUsageUseCase(WellbeingRepository repository) {
        this.repository = repository;
    }

    /** Returns usage for the past 24 hours. */
    public Map<String, Long> execute() {
        return execute(DEFAULT_HOURS);
    }

    /**
     * Returns usage for the past {@code hours} hours.
     *
     * @param hours lookback window (must be > 0)
     */
    public Map<String, Long> execute(int hours) {
        if (hours <= 0) throw new IllegalArgumentException("hours must be > 0");
        return repository.getUsageByPackage(hours);
    }
}
