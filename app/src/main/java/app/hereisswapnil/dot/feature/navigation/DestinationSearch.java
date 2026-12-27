package app.hereisswapnil.dot.feature.navigation;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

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
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import app.hereisswapnil.dot.core.ui.DotSheet;

final class DestinationSearch {
    record Place(String name, String address, LatLng point) {}

    private final Activity host;
    private final int voiceRequest;
    private final Consumer<Place> select;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private DotSheet sheet;
    private EditText query;
    private TextView status, submit;
    private LinearLayout results;
    private boolean pending, awaitingVoice;

    DestinationSearch(Activity host, int voiceRequest, Consumer<Place> select) {
        this.host = host;
        this.voiceRequest = voiceRequest;
        this.select = select;
    }

    void show() {
        if (sheet != null) return;
        sheet = new DotSheet(host, "Find a destination");
        query = sheet.field("", "Place or address");
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            search();
            return true;
        });
        submit = sheet.action("Search", this::search);
        submit.setOnClickListener(v -> search());
        var mic = sheet.action("Search by voice", this::voice);
        mic.setOnClickListener(v -> voice());
        var icon = host.getDrawable(app.hereisswapnil.dot.R.drawable.run_mic).mutate();
        icon.setTint(mic.getCurrentTextColor());
        mic.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        mic.setCompoundDrawablePadding(Math.round(10 * host.getResources().getDisplayMetrics().density));

        status = sheet.text("", 14);
        status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        sheet.add(status);
        results = new LinearLayout(host);
        results.setOrientation(LinearLayout.VERTICAL);
        sheet.add(results);
        sheet.setOnDismissListener(dialog -> {
            sheet = null;
            pending = false;
            awaitingVoice = false;
        });
        sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        query.requestFocus();
        sheet.show();
    }

    private void voice() {
        if (awaitingVoice || pending) return;
        var insets = sheet.getWindow().getInsetsController();
        if (insets != null) insets.hide(WindowInsets.Type.ime());
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a destination")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            host.startActivityForResult(intent, voiceRequest);
            awaitingVoice = true;
        } catch (ActivityNotFoundException unavailable) {
            status.setText("Voice search is unavailable. You can type a destination.");
        }
    }

    boolean voiceResult(int result, Intent data) {
        if (!awaitingVoice || sheet == null) return false;
        awaitingVoice = false;
        if (result == Activity.RESULT_OK && data != null) {
            var matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                query.setText(matches.get(0));
                query.setSelection(query.length());
                search();
                return true;
            }
        }
        status.setText("Type a destination or tap the microphone to try again.");
        return true;
    }

    private void search() {
        String value = query.getText().toString().trim();
        if (pending || value.isEmpty()) return;
        pending = true;
        submit.setEnabled(false);
        results.removeAllViews();
        status.setText("Searching…");
        var insets = sheet.getWindow().getInsetsController();
        if (insets != null) insets.hide(WindowInsets.Type.ime());
        DotSheet current = sheet;
        worker.execute(() -> {
            List<Place> matches;
            try {
                matches = find(value);
            } catch (IOException | JSONException e) {
                matches = null;
            }
            List<Place> found = matches;
            host.runOnUiThread(() -> {
                if (sheet != current) return;
                pending = false;
                submit.setEnabled(true);
                if (found == null) {
                    status.setText("Search is unavailable. Try again.");
                    return;
                }
                status.setText(found.isEmpty() ? "No matches. Try adding a city or street name." : "Select a destination");
                for (Place place : found) {
                    String label = place.address().isEmpty() ? place.name() : place.name() + "\n" + place.address();
                    TextView row = current.text(label, 16);
                    row.setMinHeight(Math.round(54 * host.getResources().getDisplayMetrics().density));
                    row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                    row.setBackgroundResource(android.R.drawable.list_selector_background);
                    row.setOnClickListener(v -> {
                        current.dismiss();
                        select.accept(place);
                    });
                    results.addView(row, -1, -2);
                }
            });
        });
    }

    private static List<Place> find(String query) throws IOException, JSONException {
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name());
        var endpoint = URI.create("https://photon.komoot.io/api/?limit=10&q=" + encoded).toURL();
        var connection = (HttpURLConnection) endpoint.openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("User-Agent", "DotLauncher (github.com/hereisswapnil/dot-launcher)");
        try (var input = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            for (String line; (line = input.readLine()) != null; ) body.append(line);
            return parse(new JSONObject(body.toString()));
        } finally {
            connection.disconnect();
        }
    }

    static List<Place> parse(JSONObject response) throws JSONException {
        var features = response.getJSONArray("features");
        List<Place> places = new ArrayList<>();
        var labels = new HashSet<List<String>>();
        for (int i = 0; i < features.length() && places.size() < 6; i++) {
            var feature = features.getJSONObject(i);
            var props = feature.getJSONObject("properties");
            var coords = feature.getJSONObject("geometry").getJSONArray("coordinates");
            double latitude = coords.optDouble(1), longitude = coords.optDouble(0);
            if (!Double.isFinite(latitude) || Math.abs(latitude) > 90
                    || !Double.isFinite(longitude) || Math.abs(longitude) > 180) continue;
            String street = (props.optString("housenumber") + " " + props.optString("street")).trim();
            String name = props.optString("name", street);
            if (name.isBlank()) name = props.optString("city");
            if (name.isBlank()) continue;
            var address = new LinkedHashSet<String>();
            for (String part : List.of(street, props.optString("city"), props.optString("state"), props.optString("country"))) {
                if (!part.isBlank() && !part.equals(name)) address.add(part);
            }
            String location = String.join(", ", address);
            if (labels.add(List.of(name, location))) {
                places.add(new Place(name, location, new LatLng(latitude, longitude)));
            }
        }
        return places;
    }

    void destroy() {
        if (sheet != null) sheet.dismiss();
        worker.shutdownNow();
    }
}
