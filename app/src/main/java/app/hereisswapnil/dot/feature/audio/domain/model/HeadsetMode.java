package app.hereisswapnil.dot.feature.audio.domain.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Declarative noise-control mode loaded from the headset configuration map.
 */
public final class HeadsetMode {

    public final String id;
    public final String label;
    public final int    code;
    public final int[]  payload;

    public HeadsetMode(String id, String label, int code, int[] payload) {
        this.id      = id;
        this.label   = label;
        this.code    = code;
        this.payload = payload != null ? payload.clone() : new int[]{code};
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HeadsetMode)) return false;
        HeadsetMode that = (HeadsetMode) o;
        return code == that.code && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, code);
    }

    @Override
    public String toString() {
        return "HeadsetMode{id='" + id + "', label='" + label + "', code=" + code
                + ", payload=" + Arrays.toString(payload) + "}";
    }
}
