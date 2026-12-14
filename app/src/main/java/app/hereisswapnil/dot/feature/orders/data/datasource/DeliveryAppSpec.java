package app.hereisswapnil.dot.feature.orders.data.datasource;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsing rule for a tracked delivery app package.
 */
public final class DeliveryAppSpec {

    public final String  packageName;
    public final Pattern etaPattern;

    public DeliveryAppSpec(String packageName, Pattern etaPattern) {
        this.packageName = packageName;
        this.etaPattern  = etaPattern;
    }

    public int parseMinutes(String text) {
        if (etaPattern == null || text == null) return -1;
        Matcher m = etaPattern.matcher(text);
        if (!m.find()) return -1;
        try {
            return Integer.parseInt(m.group(1));
        } catch (Exception e) {
            return -1;
        }
    }
}
