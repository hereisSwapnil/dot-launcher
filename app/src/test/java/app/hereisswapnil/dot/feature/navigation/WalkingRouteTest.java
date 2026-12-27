package app.hereisswapnil.dot.feature.navigation;

import org.json.JSONObject;
import org.junit.Test;
import org.maplibre.android.geometry.LatLng;

import static org.junit.Assert.assertEquals;

public class WalkingRouteTest {
    @Test public void decodesTheStreetLineAndMeasuresProgressAlongItsBend() throws Exception {
        WalkingRoute route = WalkingRoute.parse(new JSONObject("""
                {"trip":{"summary":{"time":84},"legs":[{
                  "shape":"c`swlAve{alC_X??g^",
                  "maneuvers":[{"begin_shape_index":0,"instruction":"Head north"},
                  {"begin_shape_index":1,"instruction":"Turn right"}]
                }]}}
                """));

        assertEquals(3, route.points.size());
        assertEquals(2, route.minutes);
        assertEquals("Turn right", route.steps.get(1).instruction());
        assertEquals(40.77405, route.points.get(1).getLatitude(), .000001);
        assertEquals(-73.97132, route.points.get(2).getLongitude(), .000001);
        assertEquals(87, route.length(), 1);

        WalkingRoute.Progress onRoute = route.nearest(route.pointAt(60));
        assertEquals(60, onRoute.along(), .1);
        assertEquals(0, onRoute.offRoute(), .1);
        WalkingRoute.Progress acrossTheStreet = route.nearest(new LatLng(40.77415, -73.97157));
        assertEquals(11, acrossTheStreet.offRoute(), 1);
    }
}
