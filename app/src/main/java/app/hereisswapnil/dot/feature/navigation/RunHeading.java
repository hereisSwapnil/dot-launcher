package app.hereisswapnil.dot.feature.navigation;

import android.app.Activity;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Surface;

final class RunHeading implements SensorEventListener {
    interface Listener { void onHeading(float magneticHeading); }

    private final Activity host;
    private final Listener listener;
    private final SensorManager sensors;
    private final Sensor rotation;
    private final float[] matrix = new float[9];
    private final float[] screen = new float[9];
    private final float[] angles = new float[3];
    private float heading = Float.NaN;
    private long lastUpdate;

    RunHeading(Activity host, Listener listener) {
        this.host = host;
        this.listener = listener;
        sensors = host.getSystemService(SensorManager.class);
        rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
    }

    void start() {
        if (rotation != null) sensors.registerListener(this, rotation, SensorManager.SENSOR_DELAY_UI);
    }

    void stop() {
        sensors.unregisterListener(this);
        heading = Float.NaN;
        lastUpdate = 0;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) return;
        if (event.timestamp - lastUpdate < 50_000_000) return;
        lastUpdate = event.timestamp;
        SensorManager.getRotationMatrixFromVector(matrix, event.values);
        int rotation = host.getDisplay().getRotation();
        int x = switch (rotation) {
            case Surface.ROTATION_90 -> SensorManager.AXIS_Y;
            case Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X;
            case Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y;
            default -> SensorManager.AXIS_X;
        };
        int y = switch (rotation) {
            case Surface.ROTATION_90 -> SensorManager.AXIS_MINUS_X;
            case Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_Y;
            case Surface.ROTATION_270 -> SensorManager.AXIS_X;
            default -> SensorManager.AXIS_Y;
        };
        if (!SensorManager.remapCoordinateSystem(matrix, x, y, screen)) return;
        // When the phone is upright, use the direction the screen faces away from.
        boolean upright = Math.abs(screen[7]) > .85;
        float measured = upright
                ? (float) Math.toDegrees(Math.atan2(-screen[2], -screen[5]))
                : (float) Math.toDegrees(SensorManager.getOrientation(screen, angles)[0]);
        heading = Float.isNaN(heading) ? measured : heading + .26f * ((measured - heading + 540) % 360 - 180);
        heading = (heading + 360) % 360;
        listener.onHeading(heading);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
            heading = Float.NaN;
            listener.onHeading(heading);
        }
    }
}
