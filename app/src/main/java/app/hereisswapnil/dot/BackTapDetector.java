package app.hereisswapnil.dot;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import java.util.ArrayDeque;

/**
 * Detects double-tap on the back of the device using the Google Columbus / TapTap signal processing pipeline.
 *
 * Algorithm highlights:
 * 1. Fixed-interval (2.5ms = 400Hz) linear resampling.
 * 2. Derivative (Slope / Jerk) computation to eliminate gravity DC offset.
 * 3. 1st-order IIR Lowpass (0.2) + Highpass (0.2) filter to isolate transient chassis shock waves.
 * 4. Dual Peak Detection: A real mechanical tap produces a sharp positive shock peak immediately
 *    followed (1 to 3 samples later = 2.5ms to 7.5ms) by an elastic chassis rebound peak.
 *    Hand movements (waving, tilting, walking) have smooth curves with NO 2.5ms rebound!
 * 5. Gyroscope Angular Velocity Gating: When the phone is rotating / moving through the air
 *    (w > 1.0 rad/s), all tap detection is suppressed.
 * 6. Active ONLY while HomeActivity is in foreground, ensuring 0% background battery drain.
 */
public class BackTapDetector implements SensorEventListener {
    private static final String TAG = "BackTapDetector";

    // Resampling interval: 2.5ms = 2,500,000 ns (400 Hz)
    private static final long RESAMPLE_INTERVAL_NS = 2_500_000L;

    // Gyroscope rotation threshold (rad/s) — normal holding/tapping is < 0.5 rad/s; waving is > 2.5 rad/s
    private static final float SUSTAINED_ROTATION_THRESHOLD = 2.2f;
    private static final long ROTATION_SETTLE_TIME_NS = 100_000_000L; // 100ms

    // Peak detector parameters
    private static final int PEAK_WINDOW_SIZE = 8;
    private static final float MIN_NOISE_TOLERANCE = 0.035f;
    private static final float MIN_PEAK_AMPLITUDE = 0.035f;
    private static final float MAX_PEAK_AMPLITUDE = 12.0f;
    private static final long WARMUP_NS = 350_000_000L; // 350ms filter stabilization after start

    // Double-tap timing interval (nanoseconds)
    private static final long MIN_TAP_INTERVAL_NS = 80_000_000L;  // 80ms (reject same-strike ringing)
    private static final long MAX_TAP_INTERVAL_NS = 600_000_000L; // 600ms
    private static final long POST_TRIGGER_COOLDOWN_NS = 600_000_000L; // 600ms cooldown after double tap

    private final SensorManager sensorManager;
    private final Sensor accelerometer;
    private final Sensor gyroscope;
    private final Vibrator vibrator;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable onDoubleTapCallback;

    // Signal processing components
    private final Resample3C resampleAcc = new Resample3C(RESAMPLE_INTERVAL_NS);
    private final Slope1C slopeZ = new Slope1C();
    private final Slope1C slopeX = new Slope1C();
    private final Slope1C slopeY = new Slope1C();
    private final Lowpass1C lowpassZ = new Lowpass1C();
    private final Highpass1C highpassZ = new Highpass1C();
    private final Lowpass1C lowpassX = new Lowpass1C();
    private final Highpass1C highpassX = new Highpass1C();
    private final Lowpass1C lowpassY = new Lowpass1C();
    private final Highpass1C highpassY = new Highpass1C();
    private final PeakDetector positivePeakDetector = new PeakDetector();
    private final PeakDetector negativePeakDetector = new PeakDetector();

    // Timing tracking
    private final ArrayDeque<Long> tapTimestamps = new ArrayDeque<>();
    private boolean listening = false;
    private float smoothAngularSpeed = 0f;
    private long startNs = 0;
    private long lastHeavyRotationNs = 0;
    private long lastTriggerNs = 0;

    public BackTapDetector(Context context, Runnable onDoubleTapCallback) {
        this.onDoubleTapCallback = onDoubleTapCallback;
        this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        this.sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);

        Sensor acc = null;
        Sensor gyro = null;
        if (sensorManager != null) {
            acc = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        }
        this.accelerometer = acc;
        this.gyroscope = gyro;

        initFilters();
    }

    private void initFilters() {
        lowpassZ.setPara(0.2f);
        highpassZ.setPara(0.2f);
        lowpassX.setPara(0.2f);
        highpassX.setPara(0.2f);
        lowpassY.setPara(0.2f);
        highpassY.setPara(0.2f);

        positivePeakDetector.setWindowSize(PEAK_WINDOW_SIZE);
        positivePeakDetector.setMinNoiseTolerate(MIN_NOISE_TOLERANCE);
        negativePeakDetector.setWindowSize(PEAK_WINDOW_SIZE);
        negativePeakDetector.setMinNoiseTolerate(MIN_NOISE_TOLERANCE);
    }

    public void start() {
        if (listening || sensorManager == null || accelerometer == null) return;
        try {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_FASTEST);
            if (gyroscope != null) {
                sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_FASTEST);
            }
        } catch (SecurityException e) {
            Log.w(TAG, "HIGH_SAMPLING_RATE_SENSORS not permitted, falling back to SENSOR_DELAY_GAME: " + e.getMessage());
            try {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
                if (gyroscope != null) {
                    sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME);
                }
            } catch (Exception ex) {
                Log.e(TAG, "Failed to register sensors", ex);
                return;
            }
        }
        listening = true;
        startNs = android.os.SystemClock.elapsedRealtimeNanos();
        resetState();
        Log.i(TAG, "BackTapDetector started with Columbus heuristic pipeline");
    }

    public void stop() {
        if (!listening || sensorManager == null) return;
        sensorManager.unregisterListener(this);
        listening = false;
        resetState();
        Log.i(TAG, "BackTapDetector stopped");
    }

    private void resetState() {
        tapTimestamps.clear();
        resampleAcc.reset();
        positivePeakDetector.reset();
        negativePeakDetector.reset();
        smoothAngularSpeed = 0f;
        lastHeavyRotationNs = 0;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.values == null) return;

        int type = event.sensor.getType();
        if (type == Sensor.TYPE_GYROSCOPE) {
            float gx = event.values[0];
            float gy = event.values[1];
            float gz = event.values[2];
            float angularSpeed = (float) Math.sqrt(gx * gx + gy * gy + gz * gz);
            // Low-pass filter angular speed to detect continuous motion (waving, rotating, shaking)
            // without being tripped by momentary micro-vibrations from a finger strike.
            smoothAngularSpeed = 0.08f * angularSpeed + 0.92f * smoothAngularSpeed;
            if (smoothAngularSpeed > SUSTAINED_ROTATION_THRESHOLD) {
                lastHeavyRotationNs = event.timestamp;
            }
            return;
        }

        if (type == Sensor.TYPE_ACCELEROMETER) {
            long nowNs = event.timestamp;
            // Cooldown after an executed double tap
            if (nowNs - lastTriggerNs < POST_TRIGGER_COOLDOWN_NS) return;

            // Suppress tap detection only if phone is currently being continuously waved/rotated
            if (nowNs - lastHeavyRotationNs < ROTATION_SETTLE_TIME_NS) return;

            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            while (resampleAcc.update(x, y, z, nowNs)) {
                processResampledSample(
                        resampleAcc.getX(),
                        resampleAcc.getY(),
                        resampleAcc.getZ(),
                        resampleAcc.getT()
                );
            }
        }
    }

    private void processResampledSample(float rx, float ry, float rz, long tNs) {
        // 1. Derivative (jerk)
        float sX = slopeX.update(rx, 1.0f);
        float sY = slopeY.update(ry, 1.0f);
        float sZ = slopeZ.update(rz, 1.0f);

        // 2. Bandpass filter for Z-axis (shock impulse)
        float lpZ = lowpassZ.update(sZ);
        float hpZ = highpassZ.update(lpZ);

        // Lateral filters to reject side swipes or lateral shaking
        float lpX = lowpassX.update(sX);
        float hpX = highpassX.update(lpX);
        float lpY = lowpassY.update(sY);
        float hpY = highpassY.update(lpY);

        // Stabilize baseline filters before evaluating taps
        if (tNs - startNs < WARMUP_NS) {
            return;
        }

        // 3. Peak detectors
        // Mechanical back tap pushes phone towards screen (+Z shock), followed by elastic rebound (-Z shock)
        positivePeakDetector.update(hpZ);
        negativePeakDetector.update(-hpZ);

        // 4. Columbus Heuristic Recognition
        int posId = positivePeakDetector.getIdMajorPeak();
        int negDiff = negativePeakDetector.getIdMajorPeak() - posId;

        // When posId == 4 (major positive peak occurred 3 samples ago):
        // A true back tap requires an inverted rebound peak 1 to 4 samples later
        if (posId == 4 && negDiff >= 1 && negDiff <= 4) {
            float amp = positivePeakDetector.getAmplitudeMajorPeak();
            float lateralEnergy = Math.abs(hpX) + Math.abs(hpY);

            // Verify amplitude and ensure impulse is predominantly normal to screen (Z axis)
            if (amp >= MIN_PEAK_AMPLITUDE && amp <= MAX_PEAK_AMPLITUDE && amp > (0.4f * lateralEnergy)) {
                onSingleTapDetected(tNs, amp, negDiff);
            }
        }
    }

    private void onSingleTapDetected(long tNs, float amp, int reboundDiff) {
        // Purge timestamps older than MAX_TAP_INTERVAL_NS
        while (!tapTimestamps.isEmpty() && (tNs - tapTimestamps.peekFirst() > MAX_TAP_INTERVAL_NS)) {
            tapTimestamps.pollFirst();
        }

        if (!tapTimestamps.isEmpty()) {
            long prevTap = tapTimestamps.peekLast();
            long delta = tNs - prevTap;

            if (delta < MIN_TAP_INTERVAL_NS) {
                // Ringing from the same strike, ignore
                return;
            }

            if (delta <= MAX_TAP_INTERVAL_NS) {
                // Double tap confirmed!
                tapTimestamps.clear();
                lastTriggerNs = tNs;
                Log.i(TAG, "DOUBLE BACK TAP DETECTED! (amp=" + amp + ", rebound=" + reboundDiff + ", delta=" + (delta / 1_000_000) + "ms)");

                haptic();

                if (onDoubleTapCallback != null) {
                    mainHandler.post(onDoubleTapCallback);
                }
                return;
            }
        }

        // First tap registered
        tapTimestamps.addLast(tNs);
        Log.d(TAG, "Single back tap registered (amp=" + amp + ", rebound=" + reboundDiff + ")");
    }

    private void haptic() {
        if (vibrator != null && vibrator.hasVibrator()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK));
                } else {
                    vibrator.vibrate(25);
                }
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    // =========================================================================
    // Columbus Signal Processing Classes
    // =========================================================================

    public static class Slope1C {
        private float xRawLast = 0f;

        public void init(float x) {
            xRawLast = x;
        }

        public float update(float value, float d) {
            float x = value * d;
            float delta = x - xRawLast;
            xRawLast = x;
            return delta;
        }
    }

    public static class Lowpass1C {
        private float para = 1.0f;
        private float xLast = 0.0f;

        public void setPara(float val) {
            para = val;
        }

        public float update(float value) {
            float newXLast = value * para + (1.0f - para) * xLast;
            xLast = newXLast;
            return newXLast;
        }
    }

    public static class Highpass1C {
        private float para = 1.0f;
        private float xLast = 0.0f;
        private float yLast = 0.0f;

        public void setPara(float val) {
            para = val;
        }

        public float update(float value) {
            float newYLast = (value - xLast) * para + yLast * para;
            yLast = newYLast;
            xLast = value;
            return newYLast;
        }
    }

    public static class PeakDetector {
        private float amplitudeMajorPeak = 0.0f;
        private float amplitudeReference = 0.0f;
        private int idMajorPeak = -1;
        private float minNoiseTolerate = 0.0f;
        private int windowSize = 0;

        public void setMinNoiseTolerate(float noise) {
            minNoiseTolerate = noise;
        }

        public void setWindowSize(int size) {
            windowSize = size;
        }

        public void reset() {
            amplitudeMajorPeak = 0.0f;
            amplitudeReference = 0.0f;
            idMajorPeak = -1;
        }

        public void update(float value) {
            int adjustedPeak = idMajorPeak - 1;
            idMajorPeak = adjustedPeak;
            if (adjustedPeak < 0) {
                amplitudeMajorPeak = 0.0f;
            }

            float noiseTolerate = minNoiseTolerate;
            float adjustedMajorPeak = amplitudeMajorPeak / 5.0f;
            if (adjustedMajorPeak > minNoiseTolerate) {
                noiseTolerate = adjustedMajorPeak;
            }

            float adjustedReference = amplitudeReference - value;
            if (adjustedReference >= noiseTolerate) {
                amplitudeReference = value;
            } else if (adjustedReference < 0.0f && value > noiseTolerate) {
                amplitudeReference = value;
                if (value > amplitudeMajorPeak) {
                    idMajorPeak = windowSize - 1;
                    amplitudeMajorPeak = value;
                }
            }
        }

        public int getIdMajorPeak() {
            return idMajorPeak;
        }

        public float getAmplitudeMajorPeak() {
            return amplitudeMajorPeak;
        }
    }

    public static class Resample3C {
        private final long interval;
        private long tRawLast = 0;
        private long tResampledLast = 0;
        private float xRawLast = 0f;
        private float yRawLast = 0f;
        private float zRawLast = 0f;
        private float xResampledThis = 0f;
        private float yResampledThis = 0f;
        private float zResampledThis = 0f;
        private boolean initialized = false;

        public Resample3C(long intervalNs) {
            this.interval = intervalNs;
        }

        public void reset() {
            initialized = false;
            tRawLast = 0;
            tResampledLast = 0;
        }

        public float getX() { return xResampledThis; }
        public float getY() { return yResampledThis; }
        public float getZ() { return zResampledThis; }
        public long getT() { return tResampledLast; }

        public boolean update(float x, float y, float z, long t) {
            if (!initialized) {
                xRawLast = x;
                yRawLast = y;
                zRawLast = z;
                tRawLast = t;
                xResampledThis = x;
                yResampledThis = y;
                zResampledThis = z;
                tResampledLast = t;
                initialized = true;
                return false;
            }

            if (t <= tRawLast) {
                return false;
            }

            long nextResampledTime = tResampledLast + interval;
            if (t < nextResampledTime) {
                xRawLast = x;
                yRawLast = y;
                zRawLast = z;
                tRawLast = t;
                return false;
            }

            float alpha = (float) (nextResampledTime - tRawLast) / (float) (t - tRawLast);
            xResampledThis = xRawLast + (x - xRawLast) * alpha;
            yResampledThis = yRawLast + (y - yRawLast) * alpha;
            zResampledThis = zRawLast + (z - zRawLast) * alpha;
            tResampledLast = nextResampledTime;

            if (tResampledLast + interval > t) {
                xRawLast = x;
                yRawLast = y;
                zRawLast = z;
                tRawLast = t;
            }

            return true;
        }
    }
}
