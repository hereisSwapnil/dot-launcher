package app.hereisswapnil.dot.feature.audio.data.datasource;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.util.Log;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;

/**
 * Noise-control RFCOMM channel driven purely by a {@link HeadsetSpec} from {@link HeadsetRegistry}.
 * Connects directly to the configured service UUID with no hardcoded modes, UUIDs, or fallbacks.
 */
public final class HeadsetProtocolChannel {

    public final BluetoothDevice dev;
    public final HeadsetSpec     spec;
    private final Handler        h;
    private final Runnable       changed;

    public volatile HeadsetMode activeMode;
    public volatile Integer     left, right, caseLevel;
    public volatile boolean     ready, closed;

    private volatile BluetoothSocket sock;
    private final List<Byte> rx = new ArrayList<>();

    public HeadsetProtocolChannel(BluetoothDevice d, HeadsetSpec spec, Handler h, Runnable changed) {
        this.dev = d;
        this.spec = spec;
        this.h = h;
        this.changed = changed;
    }

    public void start() {
        new Thread(() -> {
            long wait = spec.protocol == HeadsetSpec.Protocol.SAMSUNG ? 800 : 2000;
            int refused = 0;
            while (!closed && refused < 3) {
                try { Thread.sleep(wait); } catch (InterruptedException e) { return; }
                if (closed) return;
                if (session()) refused = 0;
                else refused++;
                wait = Math.min(Math.max(3000, wait * 2), 30_000);
            }
        }, "headset").start();
    }

    private boolean session() {
        boolean opened = false;
        try {
            Log.i("DotHeadset", "opening " + spec.protocol + " service " + spec.uuid);
            BluetoothSocket s = dev.createRfcommSocketToServiceRecord(spec.uuid);
            s.connect();

            Log.i("DotHeadset", "control channel open");
            sock = s;
            ready = true;
            opened = true;
            post();

            InputStream in = s.getInputStream();
            byte[] buf = new byte[512];
            int n;
            while (!closed && (n = in.read(buf)) > 0) {
                for (int i = 0; i < n; i++) rx.add(buf[i]);
                boolean updated = spec.protocol == HeadsetSpec.Protocol.SAMSUNG
                        ? drainSamsung()
                        : drainRace();
                if (updated) post();
            }
        } catch (Throwable t) {
            Log.w("DotHeadset", "control channel: " + t);
        } finally {
            ready = false;
            sock = null;
            rx.clear();
            post();
        }
        return opened;
    }

    public void stop() {
        closed = true;
        try { if (sock != null) sock.close(); } catch (Exception ignored) {}
    }

    public void set(HeadsetMode mode) {
        BluetoothSocket s = sock;
        if (s == null || mode == null) return;
        activeMode = mode;
        post();
        byte[] f = spec.protocol == HeadsetSpec.Protocol.SAMSUNG
                ? samsungFrame(120, mode.payload)
                : race(mode.payload);
        new Thread(() -> {
            try {
                OutputStream o = s.getOutputStream();
                o.write(f);
                o.flush();
            } catch (Exception e) {
                Log.w("DotHeadset", "send: " + e);
            }
        }).start();
    }

    private void post() {
        h.post(changed);
    }

    static byte[] samsungFrame(int id, int[] payload) {
        int size = 1 + payload.length + 2;
        int[] body = new int[1 + payload.length];
        body[0] = id;
        System.arraycopy(payload, 0, body, 1, payload.length);
        int crc = crc16(body, body.length);
        byte[] f = new byte[3 + size + 1];
        int k = 0;
        f[k++] = (byte) 0xFD;
        f[k++] = (byte) (size & 0xFF);
        f[k++] = (byte) ((size >> 8) & 0x03);
        for (int b : body) f[k++] = (byte) b;
        f[k++] = (byte) (crc & 0xFF);
        f[k++] = (byte) (crc >> 8);
        f[k] = (byte) 0xDD;
        return f;
    }

    static int crc16(int[] b, int len) {
        int crc = 0;
        for (int i = 0; i < len; i++) {
            crc ^= (b[i] & 0xFF) << 8;
            for (int j = 0; j < 8; j++) {
                crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) & 0xFFFF : (crc << 1) & 0xFFFF;
            }
        }
        return crc;
    }

    private int u(int i) {
        return rx.get(i) & 0xFF;
    }

    private boolean drainSamsung() {
        boolean any = false;
        while (true) {
            int start = rx.indexOf((byte) 0xFD);
            if (start < 0) { rx.clear(); return any; }
            rx.subList(0, start).clear();
            if (rx.size() < 3) return any;
            int size = (u(1) | u(2) << 8) & 0x3FF, total = 3 + size + 1;
            if (size < 3) { rx.remove(0); continue; }
            if (rx.size() < total) return any;
            int[] body = new int[size];
            for (int i = 0; i < size; i++) body[i] = u(3 + i);
            int crc = body[size - 2] | body[size - 1] << 8;
            boolean valid = u(total - 1) == 0xDD && crc16(body, size - 2) == crc;
            if (valid) { onSamsung(body[0], body, size - 2); any = true; }
            rx.subList(0, valid ? total : 1).clear();
        }
    }

    private void onSamsung(int id, int[] body, int end) {
        int n = end - 1;
        if (id == 119 && n >= 1) {
            HeadsetMode found = spec.findModeByCode(body[1]);
            if (found != null) activeMode = found;
        } else if (id == 97 && n > 12) {
            left = pct(body[1 + 2]);
            right = pct(body[1 + 3]);
            caseLevel = pct(body[1 + 7]);
            HeadsetMode found = spec.findModeByCode(body[1 + 12]);
            if (found != null) activeMode = found;
        } else if (id == 96 && n > 7) {
            left = pct(body[1 + 1]);
            right = pct(body[1 + 2]);
            caseLevel = pct(body[1 + 6]);
        }
    }

    private static Integer pct(int raw) {
        return raw <= 100 ? raw : null;
    }

    static byte[] race(int[] payload) {
        int len = payload.length + 2, id = 0x0E06;
        byte[] f = new byte[4 + len];
        f[0] = 0x05; f[1] = 0x5A; f[2] = (byte) (len & 0xFF); f[3] = (byte) (len >> 8);
        f[4] = (byte) (id & 0xFF); f[5] = (byte) (id >> 8);
        for (int i = 0; i < payload.length; i++) f[6 + i] = (byte) payload[i];
        return f;
    }

    private boolean drainRace() {
        boolean any = false;
        while (true) {
            int start = rx.indexOf((byte) 0x05);
            if (start < 0) { rx.clear(); return any; }
            rx.subList(0, start).clear();
            if (rx.size() < 6) return any;
            int len = u(2) | u(3) << 8;
            if (len < 2) { rx.remove(0); continue; }
            if (rx.size() < 4 + len) return any;
            int id = u(4) | u(5) << 8;
            if (id == 0x0901 && len - 2 == 4 && u(6) == 0x05) {
                HeadsetMode found = spec.findModeByCode(u(9));
                if (found != null) {
                    activeMode = found;
                    any = true;
                }
            }
            rx.subList(0, 4 + len).clear();
        }
    }
}
