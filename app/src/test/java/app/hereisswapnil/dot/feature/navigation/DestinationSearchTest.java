package app.hereisswapnil.dot.feature.navigation;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DestinationSearchTest {
    @Test public void keepsIdenticallyNamedPlacesInDifferentCities() throws Exception {
        var response = new JSONObject("""
                {"features":[
                  {"geometry":{"coordinates":[-73.97,40.77]},"properties":{"name":"Central Park","city":"New York"}},
                  {"geometry":{"coordinates":[-73.96,40.78]},"properties":{"name":"Central Park","city":"New York"}},
                  {"geometry":{"coordinates":[-122.42,37.77]},"properties":{"name":"Central Park","city":"San Francisco"}}
                ]}
                """);
        var places = DestinationSearch.parse(response);
        assertEquals(2, places.size());
        assertEquals("New York", places.get(0).address());
        assertEquals(40.77, places.get(0).point().getLatitude(), .001);
        assertEquals("San Francisco", places.get(1).address());
    }
}
