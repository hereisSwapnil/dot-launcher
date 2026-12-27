package app.hereisswapnil.dot.feature.navigation;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.maplibre.android.geometry.LatLng;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class WalkingRoute {
    record Step(int index, String instruction) {}
    record Progress(double along, double offRoute) {}

    final List<LatLng> points;
    final List<Step> steps;
    final double[] distance;
    final int minutes;

    private WalkingRoute(List<LatLng> points, List<Step> steps, int minutes) {
        this.points = List.copyOf(points);
        this.steps = List.copyOf(steps);
        this.minutes = minutes;
        distance = new double[points.size()];
        for (int i = 1; i < points.size(); i++) {
            distance[i] = distance[i - 1] + meters(points.get(i - 1), points.get(i));
        }
    }

    static WalkingRoute request(LatLng start, LatLng end) throws IOException, JSONException {
        JSONObject payload = new JSONObject()
                .put("locations", new JSONArray().put(coordinate(start)).put(coordinate(end)))
                .put("costing", "pedestrian").put("units", "kilometers");
        String query = URLEncoder.encode(payload.toString(), StandardCharsets.UTF_8.name());
        var url = URI.create("https://valhalla1.openstreetmap.de/route?json=" + query).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("X-Client-Id", "github.com/hereisswapnil/dot-launcher");
        try (var input = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            for (String line; (line = input.readLine()) != null; ) body.append(line);
            return parse(new JSONObject(body.toString()));
        } finally {
            connection.disconnect();
        }
    }

    static WalkingRoute parse(JSONObject response) throws JSONException {
        JSONObject trip = response.getJSONObject("trip");
        JSONObject leg = trip.getJSONArray("legs").getJSONObject(0);
        List<LatLng> points = decode(leg.getString("shape"));
        JSONArray maneuvers = leg.getJSONArray("maneuvers");
        List<Step> steps = new ArrayList<>();
        for (int i = 0; i < maneuvers.length(); i++) {
            JSONObject maneuver = maneuvers.getJSONObject(i);
            int index = maneuver.getInt("begin_shape_index");
            if (index >= 0 && index < points.size()) steps.add(new Step(index, maneuver.getString("instruction")));
        }
        if (points.size() < 2 || steps.isEmpty()) throw new JSONException("Incomplete route");
        int minutes = (int) Math.ceil(trip.getJSONObject("summary").getDouble("time") / 60);
        return new WalkingRoute(points, steps, minutes);
    }

    private static JSONObject coordinate(LatLng point) throws JSONException {
        return new JSONObject().put("lat", point.getLatitude()).put("lon", point.getLongitude());
    }

    private static List<LatLng> decode(String shape) throws JSONException {
        List<LatLng> points = new ArrayList<>();
        int latitude = 0, longitude = 0;
        int[] offset = {0};
        while (offset[0] < shape.length()) {
            latitude += delta(shape, offset);
            longitude += delta(shape, offset);
            points.add(new LatLng(latitude / 1e6, longitude / 1e6));
        }
        return points;
    }

    private static int delta(String shape, int[] offset) throws JSONException {
        int number = 0;
        for (int shift = 0; shift < 32 && offset[0] < shape.length(); shift += 5) {
            int digit = shape.charAt(offset[0]++) - 63;
            if (digit < 0 || digit > 63) break;
            number |= (digit & 31) << shift;
            if (digit < 32) return (number >>> 1) ^ -(number & 1);
        }
        throw new JSONException("Invalid route shape");
    }

    double length() {
        return distance[distance.length - 1];
    }

    Progress nearest(LatLng fix) {
        double best = Double.POSITIVE_INFINITY, along = 0;
        double longitudeScale = 111_195 * Math.cos(Math.toRadians(fix.getLatitude()));
        for (int i = 1; i < points.size(); i++) {
            LatLng a = points.get(i - 1), b = points.get(i);
            double ax = longitudeDelta(fix, a) * longitudeScale;
            double ay = (a.getLatitude() - fix.getLatitude()) * 111_195;
            double dx = longitudeDelta(a, b) * longitudeScale;
            double dy = (b.getLatitude() - a.getLatitude()) * 111_195;
            double square = dx * dx + dy * dy;
            double t = square == 0 ? 0 : clamp(-(ax * dx + ay * dy) / square);
            double off = Math.hypot(ax + t * dx, ay + t * dy);
            if (off < best) {
                best = off;
                along = distance[i - 1] + t * (distance[i] - distance[i - 1]);
            }
        }
        return new Progress(along, best);
    }

    LatLng pointAt(double meters) {
        int index = 1;
        while (index < points.size() - 1 && distance[index] < meters) index++;
        LatLng a = points.get(index - 1), b = points.get(index);
        double segment = distance[index] - distance[index - 1];
        double t = segment == 0 ? 0 : clamp((meters - distance[index - 1]) / segment);
        double longitude = a.getLongitude() + t * longitudeDelta(a, b);
        return new LatLng(a.getLatitude() + t * (b.getLatitude() - a.getLatitude()),
                (longitude + 540) % 360 - 180);
    }

    private static double meters(LatLng a, LatLng b) {
        double longitude = longitudeDelta(a, b)
                * Math.cos(Math.toRadians((a.getLatitude() + b.getLatitude()) / 2));
        return 111_195 * Math.hypot(b.getLatitude() - a.getLatitude(), longitude);
    }

    private static double longitudeDelta(LatLng a, LatLng b) {
        return (b.getLongitude() - a.getLongitude() + 540) % 360 - 180;
    }

    private static double clamp(double value) {
        return Math.min(1, Math.max(0, value));
    }
}
