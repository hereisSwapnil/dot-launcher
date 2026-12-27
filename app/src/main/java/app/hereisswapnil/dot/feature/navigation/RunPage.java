package app.hereisswapnil.dot.feature.navigation;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.hardware.GeomagneticField;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import app.hereisswapnil.dot.R;
import android.widget.TextView;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapLibreMapOptions;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.stream.Collectors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.maplibre.android.style.layers.PropertyFactory.*;

public final class RunPage extends LinearLayout {
    public static final int LOCATION_REQUEST = 27;
    public static final int VOICE_REQUEST = 28;

    private static final double FOLLOW_ZOOM = 18.3;
    private static final int MUTED = 0xffadadad;
    private static final LatLng DEMO_START = new LatLng(40.77365, -73.97182);
    private static final LatLng DEMO_END = new LatLng(40.77663, -73.96687);
    private static final String STYLE = "https://tiles.openfreemap.org/styles/dark";
    private static final String ROUTE = "dot-route";
    private static final String POSITION = "dot-position";
    private static final String DESTINATION = "dot-destination";

    private final Activity host;
    private final FrameLayout mapFrame;
    private final TextView caption, instruction, detail, demoButton, mapNotice;
    private final ImageButton recenter, searchAction, routeAction, endAction;
    private final DestinationSearch search;
    private final RunHeading headingSensor;
    private final LocationManager locationManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService router = Executors.newSingleThreadExecutor();
    private final LocationListener locationListener = this::onFix;
    private final Runnable demoTick = this::advanceDemo;

    private MapView mapView;
    private MapLibreMap map;
    private GeoJsonSource routeSource, positionSource, destinationSource;
    private SymbolLayer headingArrow;
    private CircleLayer positionDot;
    private float magneticHeading = Float.NaN, declination, demoHeading = Float.NaN;
    private boolean active, locate, tracking, loading, demo, following, destroyed;
    private String error, destinationName;
    private LatLng position, destination;
    private Location fix;
    private WalkingRoute route;
    private Future<?> request;
    private long generation, demoFrame, centeringUntil;
    private double demoProgress;

    public RunPage(Activity host, Runnable goHome) {
        super(host);
        this.host = host;
        search = new DestinationSearch(host, VOICE_REQUEST, this::selectDestination);
        locationManager = host.getSystemService(LocationManager.class);
        headingSensor = new RunHeading(host, bearing -> {
            magneticHeading = bearing;
            updateHeading();
            rotateFollowCamera();
        });
        setOrientation(VERTICAL);
        setBackgroundColor(Color.BLACK);

        FrameLayout header = new FrameLayout(host);
        TextView back = text("‹  Home", 15, Color.WHITE);
        back.setPadding(dp(10), 0, dp(10), 0);
        back.setOnClickListener(v -> goHome.run());
        header.addView(back, new FrameLayout.LayoutParams(-2, dp(48), Gravity.START));
        TextView title = text("Run navigation", 17, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setAccessibilityHeading(true);
        header.addView(title, new FrameLayout.LayoutParams(-2, dp(48), Gravity.END));
        addView(header, -1, dp(48));

        mapFrame = new FrameLayout(host);
        mapFrame.setBackground(pill(0xff151515, 0xff343434, 20));
        mapFrame.setClipToOutline(true);
        LayoutParams mapParams = new LayoutParams(-1, 0, 1f);
        mapParams.topMargin = dp(8);
        addView(mapFrame, mapParams);

        mapNotice = text("Loading map…", 14, Color.WHITE);
        mapNotice.setBackground(pill(0xff151515, 0xff343434, 14));
        mapNotice.setPadding(dp(14), dp(10), dp(14), dp(10));
        mapFrame.addView(mapNotice, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        LinearLayout controls = new LinearLayout(host);
        controls.setOrientation(VERTICAL);
        recenter = mapButton(controls);
        searchAction = mapButton(controls);
        control(searchAction, R.drawable.run_search, "Find a destination", search::show);
        routeAction = mapButton(controls);
        endAction = mapButton(controls);
        FrameLayout.LayoutParams controlParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        controlParams.setMargins(dp(10), dp(10), dp(10), 0);
        mapFrame.addView(controls, controlParams);

        caption = text("", 11, MUTED);
        caption.setLetterSpacing(.12f);
        instruction = text("", 23, Color.WHITE);
        instruction.setMaxLines(3);
        instruction.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detail = text("", 14, MUTED);
        addRow(caption, 14);
        addRow(instruction, 4);
        addRow(detail, 4);

        demoButton = action(false);
        addRow(demoButton, 10);
        refresh();
    }

    public void setInsets(int top, int bottom) {
        setPadding(dp(16), top + dp(6), dp(16), bottom + dp(10));
    }

    public boolean isMapTouch(float x, float y) {
        return mapView != null && x >= mapFrame.getLeft() && x < mapFrame.getRight()
                && y >= mapFrame.getTop() && y < mapFrame.getBottom();
    }

    public void setActive(boolean next) {
        if (next == active || destroyed) return;
        active = next;
        if (active) {
            if (mapView == null) createMap();
            mapView.onStart();
            mapView.onResume();
            if (demo && route != null) {
                demoFrame = SystemClock.elapsedRealtime();
                handler.post(demoTick);
            } else if (locate) {
                startLocation();
            }
        } else {
            handler.removeCallbacks(demoTick);
            stopLocation();
            mapView.onPause();
            mapView.onStop();
        }
    }

    public void destroy() {
        setActive(false);
        destroyed = true;
        search.destroy();
        cancelRequest();
        router.shutdownNow();
        if (mapView != null) mapView.onDestroy();
    }

    public void lowMemory() {
        if (mapView != null) mapView.onLowMemory();
    }

    public void permissionResult() {
        if (hasLocationPermission()) {
            useLocation();
        } else {
            error = "Allow precise location to start a route from where you are.";
            refresh();
        }
    }

    private void createMap() {
        MapLibre.getInstance(host.getApplicationContext());
        var options = MapLibreMapOptions.createFromAttributes(host)
                .textureMode(true).attributionTintColor(Color.WHITE);
        mapView = new MapView(host, options);
        mapView.onCreate(null);
        mapFrame.addView(mapView, 0, new FrameLayout.LayoutParams(-1, -1));
        ColorMatrix grayscale = new ColorMatrix();
        grayscale.setSaturation(0);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(grayscale));
        mapView.getRenderView().setLayerPaint(paint);
        mapView.addOnDidFailLoadingMapListener(message -> {
            mapNotice.setText("Map unavailable · Tap to retry");
            mapNotice.setOnClickListener(v -> loadStyle());
            mapNotice.setVisibility(VISIBLE);
        });
        mapView.getMapAsync(ready -> {
            map = ready;
            map.getUiSettings().setTiltGesturesEnabled(false);
            map.getUiSettings().setRotateGesturesEnabled(true);
            map.addOnCameraMoveStartedListener(reason -> {
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    following = false;
                    recenter.setSelected(false);
                }
            });
            map.addOnMapClickListener(point -> {
                if (!locate || tracking || loading || demo) return false;
                destination = point;
                destinationName = null;
                error = null;
                drawSources();
                refresh();
                return true;
            });
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(DEMO_START, 15));
            loadStyle();
        });
    }

    private void loadStyle() {
        if (map == null) return;
        routeSource = null;
        positionSource = null;
        headingArrow = null;
        positionDot = null;
        destinationSource = null;
        mapNotice.setText("Loading map…");
        mapNotice.setOnClickListener(null);
        mapNotice.setVisibility(VISIBLE);
        map.setStyle(new Style.Builder().fromUri(STYLE), style -> {
            enhanceMapContrast(style);
            routeSource = emptySource(style, ROUTE);
            positionSource = emptySource(style, POSITION);
            destinationSource = emptySource(style, DESTINATION);
            addLine(style, "dot-route-outline", 0xff141414, 10);
            addLine(style, "dot-route-line", Color.WHITE, 5);
            style.addLayer(new CircleLayer("dot-pin", DESTINATION).withProperties(
                    circleRadius(7f), circleColor(Color.BLACK), circleStrokeColor(Color.WHITE), circleStrokeWidth(3f)));
            positionDot = new CircleLayer("dot-gps", POSITION).withProperties(
                    circleRadius(6f), circleColor(Color.WHITE), circleStrokeColor(Color.BLACK), circleStrokeWidth(2f));
            style.addLayer(positionDot);
            style.addImage("dot-heading-icon", host.getDrawable(R.drawable.run_heading));
            headingArrow = new SymbolLayer("dot-heading", POSITION).withProperties(
                    iconImage("dot-heading-icon"), iconAllowOverlap(true), iconIgnorePlacement(true),
                    iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP), visibility(Property.NONE));
            style.addLayer(headingArrow);
            updateHeading();
            mapNotice.setVisibility(GONE);
            drawSources();
            if (following) centerPosition();
            else if (route != null) fitRoute();
        });
    }

    private static void enhanceMapContrast(Style style) {
        for (String id : new String[] {"highway_path", "highway_minor", "highway_major_inner"}) {
            if (style.getLayer(id) instanceof LineLayer road) {
                road.setProperties(lineColor(0xff4d4d4d));
            }
        }
        if (style.getLayer("highway_name_other") instanceof SymbolLayer labels) {
            labels.setProperties(textColor(0xffb0b0b0), textHaloColor(0xff101010), textHaloWidth(1.2f));
        }
    }

    private static GeoJsonSource emptySource(Style style, String name) {
        GeoJsonSource source = new GeoJsonSource(name, FeatureCollection.fromFeatures(new org.maplibre.geojson.Feature[0]));
        style.addSource(source);
        return source;
    }

    private static void addLine(Style style, String id, int color, float width) {
        style.addLayer(new LineLayer(id, ROUTE).withProperties(
                lineColor(color), lineWidth(width), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)));
    }

    private void drawSources() {
        if (routeSource == null) return;
        if (route == null) clearSource(routeSource);
        else routeSource.setGeoJson(LineString.fromLngLats(
                route.points.stream().map(RunPage::point).collect(Collectors.toList())));
        updatePoint(positionSource, position);
        updatePoint(destinationSource, destination);
    }

    private static void clearSource(GeoJsonSource source) {
        source.setGeoJson(FeatureCollection.fromFeatures(new org.maplibre.geojson.Feature[0]));
    }

    private static Point point(LatLng coordinate) {
        return Point.fromLngLat(coordinate.getLongitude(), coordinate.getLatitude());
    }

    private static void updatePoint(GeoJsonSource source, LatLng coordinate) {
        if (coordinate == null) clearSource(source);
        else source.setGeoJson(point(coordinate));
    }

    private boolean hasLocationPermission() {
        return host.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean voiceResult(int result, android.content.Intent data) {
        return search.voiceResult(result, data);
    }

    private void selectDestination(DestinationSearch.Place place) {
        destination = place.point();
        destinationName = place.name();
        following = false;
        error = null;
        drawSources();
        if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(destination, 16.5), 350);
        if (!locate || position == null) useLocation();
        refresh();
    }

    private void useLocation() {
        locate = true;
        if (!hasLocationPermission()) {
            host.requestPermissions(new String[] {
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
            }, LOCATION_REQUEST);
            return;
        }
        error = null;
        following = destination == null;
        startLocation();
        refresh();
    }

    @SuppressLint("MissingPermission")
    private void startLocation() {
        if (!active || !hasLocationPermission()) return;
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            error = "Turn on device location, then try again.";
            refresh();
            return;
        }
        Location recent = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (recent != null && fixAgeMillis(recent) <= 15_000) onFix(recent);
        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, locationListener);
        headingSensor.start();
    }

    private static long fixAgeMillis(Location location) {
        return (SystemClock.elapsedRealtimeNanos() - location.getElapsedRealtimeNanos()) / 1_000_000;
    }

    private void stopLocation() {
        locationManager.removeUpdates(locationListener);
        headingSensor.stop();
        magneticHeading = Float.NaN;
    }

    private void onFix(Location next) {
        if (!active || demo || !locate || !next.hasAccuracy() || next.getAccuracy() > 50) return;
        boolean firstFix = position == null;
        fix = next;
        declination = new GeomagneticField((float) next.getLatitude(), (float) next.getLongitude(),
                (float) next.getAltitude(), System.currentTimeMillis()).getDeclination();
        position = new LatLng(next.getLatitude(), next.getLongitude());
        if (positionSource != null) updatePoint(positionSource, position);
        updateHeading();
        if (following) centerPosition();
        if (firstFix) error = null;
        refresh();
    }

    private void centerPosition() {
        if (map == null || position == null) return;
        float heading = currentHeading();
        CameraPosition target = new CameraPosition.Builder(map.getCameraPosition())
                .target(position).zoom(FOLLOW_ZOOM)
                .bearing(Float.isNaN(heading) ? map.getCameraPosition().bearing : heading)
                .build();
        int duration = demo ? 180 : 280;
        centeringUntil = SystemClock.elapsedRealtime() + duration;
        map.easeCamera(CameraUpdateFactory.newCameraPosition(target), duration);
    }

    private void rotateFollowCamera() {
        if (!active || !following || demo || map == null || position == null
                || SystemClock.elapsedRealtime() < centeringUntil) return;
        float heading = currentHeading();
        if (Float.isNaN(heading)) return;
        double turn = (heading - map.getCameraPosition().bearing + 540) % 360 - 180;
        if (Math.abs(turn) >= 1.5) map.moveCamera(CameraUpdateFactory.bearingTo(heading));
    }

    private void fitRoute() {
        if (map == null || route == null || mapView.getWidth() == 0 || mapView.getHeight() == 0) return;
        if (route.length() < 15) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(route.points.get(0), 17));
        } else {
            var bounds = new LatLngBounds.Builder().includes(route.points).build();
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 0, 0, dp(44)), 450);
        }
    }

    private void showDemo() {
        resetRoute();
        demo = true;
        position = DEMO_START;
        destination = DEMO_END;
        fetchRoute(DEMO_START);
    }

    private void startRoute() {
        if (position == null || destination == null) return;
        if (fix == null || fixAgeMillis(fix) > 15_000) {
            error = "Waiting for a fresh GPS fix.";
            refresh();
            return;
        }
        fetchRoute(position);
    }

    private void fetchRoute(LatLng start) {
        cancelRequest();
        long version = generation;
        LatLng end = destination;
        error = null;
        loading = true;
        refresh();
        drawSources();
        request = router.submit(() -> {
            WalkingRoute result;
            try {
                result = WalkingRoute.request(start, end);
            } catch (Exception failure) {
                handler.post(() -> {
                    if (version != generation || destroyed) return;
                    loading = false;
                    error = "Couldn’t load a walking route. Try again.";
                    refresh();
                });
                return;
            }
            handler.post(() -> {
                if (version != generation || destroyed) return;
                loading = false;
                route = result;
                tracking = true;
                following = true;
                drawSources();
                centerPosition();
                refresh();
                if (demo && active) {
                    demoFrame = SystemClock.elapsedRealtime();
                    handler.postDelayed(demoTick, 650);
                }
            });
        });
    }

    private void advanceDemo() {
        if (!active || !demo || route == null) return;
        long now = SystemClock.elapsedRealtime();
        demoProgress = Math.min(route.length(), demoProgress + (now - demoFrame) * .014);
        demoFrame = now;
        position = route.pointAt(demoProgress);
        if (demoProgress < route.length()) {
            LatLng ahead = route.pointAt(demoProgress + 5);
            float[] direction = new float[2];
            Location.distanceBetween(position.getLatitude(), position.getLongitude(),
                    ahead.getLatitude(), ahead.getLongitude(), direction);
            demoHeading = direction[1];
        }
        updateHeading();
        if (positionSource != null) updatePoint(positionSource, position);
        if (following) centerPosition();
        refresh();
        if (demoProgress < route.length()) handler.postDelayed(demoTick, 240);
    }

    private void cancelRequest() {
        generation++;
        if (request != null) request.cancel(true);
        request = null;
    }

    private void resetRoute() {
        cancelRequest();
        stopLocation();
        handler.removeCallbacks(demoTick);
        demo = locate = loading = tracking = following = false;
        demoProgress = 0;
        demoHeading = Float.NaN;
        fix = null;
        route = null;
        position = destination = null;
        destinationName = null;
        error = null;
        drawSources();
        refresh();
    }

    private float currentHeading() {
        if (demo) return demoHeading;
        if (!Float.isNaN(magneticHeading)) return (magneticHeading + declination + 360) % 360;
        if (fix != null && fix.hasBearing() && fix.hasSpeed() && fix.getSpeed() >= 1) {
            return fix.getBearing();
        }
        return Float.NaN;
    }

    private void updateHeading() {
        if (headingArrow == null || positionDot == null) return;
        float bearing = currentHeading();
        boolean directional = !Float.isNaN(bearing);
        positionDot.setProperties(visibility(directional ? Property.NONE : Property.VISIBLE));
        if (directional) {
            headingArrow.setProperties(iconRotate((bearing + 360) % 360), visibility(Property.VISIBLE));
        } else {
            headingArrow.setProperties(visibility(Property.NONE));
        }
    }

    private void refresh() {
        caption.setText(demo ? "DEMO · CENTRAL PARK" : "WALKING ROUTE");
        control(recenter, R.drawable.run_locate, position == null ? "Use my location" : "Follow my location", () -> {
            if (position == null) {
                useLocation();
            } else {
                following = true;
                recenter.setSelected(true);
                centerPosition();
            }
        });
        recenter.setVisibility(loading && !demo ? GONE : VISIBLE);
        searchAction.setVisibility(loading || demo || tracking ? GONE : VISIBLE);
        recenter.setSelected(following && position != null);
        control(endAction, loading || !tracking ? R.drawable.run_cancel : R.drawable.run_stop,
                loading ? "Cancel route request" : tracking ? demo ? "End demo" : "End route" : "Cancel destination",
                this::resetRoute);
        endAction.setVisibility(loading || locate || demo ? VISIBLE : GONE);
        routeAction.setVisibility(GONE);
        bind(demoButton, !locate && (!demo || error != null) ? demo ? "Retry demo" : "Try demo" : null, this::showDemo);
        if (loading) {
            setText(instruction, "Finding a walking route…");
            detail.setText("");
        } else if (error != null) {
            setText(instruction, error);
            detail.setText("");
            if (!demo && destination != null && position != null) {
                control(routeAction, R.drawable.run_replan, "Retry route", this::startRoute);
            }
        } else if (route != null) {
            control(routeAction, R.drawable.run_overview, "Route overview", () -> {
                following = false;
                recenter.setSelected(false);
                fitRoute();
            });
            showGuidance();
        } else if (locate) {
            setText(instruction, destinationName != null ? destinationName
                    : position == null ? "Finding your location…" : "Pick a destination");
            detail.setText(position == null ? "Waiting for GPS" : destination == null ? "Search or tap the map" : "Destination pinned");
            if (position != null && destination != null) {
                control(routeAction, R.drawable.run_start, "Start route", this::startRoute);
            }
        } else {
            setText(instruction, "Choose a route");
            detail.setText("Search for a place or tap the location icon to choose on the map.");
        }
    }

    private void showGuidance() {
        WalkingRoute.Progress progress = demo ? new WalkingRoute.Progress(demoProgress, 0) : route.nearest(position);
        double remaining = route.length() - progress.along();
        if (progress.offRoute() > Math.max(35, fix == null ? 35 : fix.getAccuracy() * 1.5)) {
            setText(instruction, "You’re off the route");
            detail.setText("Replan from your current location.");
            control(routeAction, R.drawable.run_replan, "Replan route", this::startRoute);
            return;
        }
        if (remaining <= 12 && progress.offRoute() < 20) {
            setText(instruction, "You’ve arrived");
            detail.setText("");
        } else {
            WalkingRoute.Step next = route.steps.get(0);
            for (WalkingRoute.Step step : route.steps) {
                if (route.distance[step.index()] <= progress.along() + 12) next = step;
                else break;
            }
            setText(instruction, next.instruction());
            int minutes = Math.max(1, (int) Math.ceil(route.minutes * remaining / route.length()));
            setText(detail, formatDistance(remaining) + " left   ·   " + minutes + " min");
        }
    }

    private static String formatDistance(double meters) {
        if (meters < 1000) return Math.round(meters / 10) * 10 + " m";
        return String.format(java.util.Locale.getDefault(), "%.1f km", meters / 1000);
    }

    private ImageButton mapButton(LinearLayout controls) {
        ImageButton button = new ImageButton(host);
        button.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable background = pill(0xff111111, 0xff686868, 16);
        GradientDrawable selected = pill(0xff343434, Color.WHITE, 16);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[] {android.R.attr.state_selected}, selected);
        states.addState(new int[0], background);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x66888888), states, null));
        LayoutParams params = new LayoutParams(dp(48), dp(48));
        params.bottomMargin = dp(8);
        controls.addView(button, params);
        return button;
    }

    private static void control(ImageButton button, int icon, String label, Runnable action) {
        if (!label.contentEquals(button.getContentDescription() == null ? "" : button.getContentDescription())) {
            button.setImageResource(icon);
            button.setContentDescription(label);
            button.setTooltipText(label);
            button.setOnClickListener(v -> action.run());
        }
        button.setVisibility(VISIBLE);
    }

    private static void bind(TextView button, String label, Runnable action) {
        button.setVisibility(label == null ? GONE : VISIBLE);
        if (label == null) return;
        setText(button, label);
        button.setOnClickListener(v -> action.run());
    }

    private static void setText(TextView view, String value) {
        if (!value.contentEquals(view.getText())) view.setText(value);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(host);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView action(boolean primary) {
        TextView button = text("", 14, primary ? Color.BLACK : Color.WHITE);
        button.setPadding(dp(6), dp(8), dp(6), dp(8));
        button.setMinHeight(dp(48));
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44888888),
                pill(primary ? Color.WHITE : Color.BLACK, primary ? Color.WHITE : 0xff545454, 14), null));
        return button;
    }

    private GradientDrawable pill(int fill, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setStroke(dp(1), stroke);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void addRow(View view, int gap) {
        LayoutParams params = new LayoutParams(-1, -2);
        params.topMargin = dp(gap);
        addView(view, params);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
