package app.hereisswapnil.dot.feature.audio.data.datasource;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;

/**
 * Protocol configuration for a headset service UUID loaded from the registry map.
 */
public final class HeadsetSpec {

    public enum Protocol {
        SAMSUNG,
        AIROHA
    }

    public final Protocol          protocol;
    public final UUID              uuid;
    public final List<HeadsetMode> modes;
    public final String            companionApp;

    public HeadsetSpec(Protocol protocol, UUID uuid, List<HeadsetMode> modes, String companionApp) {
        this.protocol     = protocol;
        this.uuid         = uuid;
        this.modes        = modes != null ? Collections.unmodifiableList(modes) : Collections.emptyList();
        this.companionApp = companionApp;
    }

    public HeadsetMode findModeByCode(int code) {
        for (HeadsetMode m : modes) {
            if (m.code == code) return m;
        }
        return null;
    }
}
