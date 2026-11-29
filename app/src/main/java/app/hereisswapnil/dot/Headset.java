package app.hereisswapnil.dot;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.util.Log;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Noise-control channel for headsets whose protocol is known (ported from PodBar's drivers).
 *  Galaxy Buds Core: Samsung SPP frames FD..DD + CRC16, set msg 120 [mode], events 119/97/96.
 *  JBL Tune 770NC:   Airoha RACE on RFCOMM channel 21, set 0x0E06, event 0x0901.
 * One blocking reader thread per connected headset; nothing runs when none is connected.
 */
final class Headset {
    static final int OFF = 0, ANC = 1, AMBIENT = 2, TALKTHRU = 3;
    static final String[] NAMES = {"Off", "ANC", "Ambient", "TalkThru"};

    /** Buds Core has three modes; the JBL adds TalkThru. */
    int modeCount() { return samsung ? 3 : 4; }
    static final UUID AIROHA_APP = UUID.fromString("00000000-0000-0000-0099-aabbccddeeff");
    static final UUID[] SAMSUNG_UUIDS = {
            UUID.fromString("2e73a4ad-332d-41fc-90e2-16bef06523f2"),
            UUID.fromString("2e73a4ad-332d-41fc-90e2-16bef06523f3"),
    };

    final BluetoothDevice dev;
    final boolean samsung;
    final Handler h;
    final Runnable changed;
    volatile int mode = -1;
    volatile Integer left, right, caseLevel;
    volatile boolean ready, closed;
    private volatile BluetoothSocket sock;
    private final List<Byte> rx = new ArrayList<>();

    private Headset(BluetoothDevice d, boolean samsung, Handler h, Runnable changed) {
        this.dev = d;
        this.samsung = samsung;
        this.h = h;
        this.changed = changed;
    }

    static boolean known(String name) {
        return name.contains("Buds Core") || name.contains("770NC") || name.toUpperCase().contains("JBL");
    }

    static Headset of(BluetoothDevice d, String name, Handler h, Runnable changed) {
        if (name.contains("Buds Core")) return new Headset(d, true, h, changed);
        if (name.contains("770NC") || name.toUpperCase().contains("JBL")) return new Headset(d, false, h, changed);
        return null;
    }

    void start() {
        new Thread(() -> {
            long wait = samsung ? 800 : 2000; // let A2DP/HFP settle first; Airoha hangs otherwise
            int refused = 0;
            while (!closed && refused < 3) { // a headset that never accepts us isn't retried forever
                try { Thread.sleep(wait); } catch (InterruptedException e) { return; }
                if (closed) return;
                if (session()) refused = 0; else refused++;
                wait = Math.min(Math.max(3000, wait * 2), 30_000); // the headset dropped us: back off, retry
            }
        }, "headset").start();
    }

    /** One connection: open, read until the headset closes it. False if it never opened. */
    private boolean session() {
            boolean opened = false;
            try {
                BluetoothSocket s = null;
                if (samsung) {
                    // The Buds plugin usually holds the main service; the sibling service answers the same protocol.
                    for (UUID u : SAMSUNG_UUIDS) {
                        try {
                            Log.i("DotHeadset", "opening Buds service " + u);
                            BluetoothSocket t = dev.createRfcommSocketToServiceRecord(u);
                            t.connect();
                            s = t;
                            break;
                        } catch (Exception e) {
                            Log.w("DotHeadset", "  " + e.getMessage());
                        }
                    }
                    if (s == null) throw new java.io.IOException("no Buds service available");
                } else {
                    // Several ways in; Airoha firmware differs in which it accepts.
                    String[] how = {"insecure uuid", "secure uuid", "insecure ch21", "secure ch21"};
                    for (String w : how) {
                        try {
                            Log.i("DotHeadset", "opening JBL: " + w);
                            BluetoothSocket t = w.endsWith("uuid")
                                    ? (w.startsWith("insecure") ? dev.createInsecureRfcommSocketToServiceRecord(AIROHA_APP)
                                                                : dev.createRfcommSocketToServiceRecord(AIROHA_APP))
                                    : (BluetoothSocket) dev.getClass().getMethod(
                                            w.startsWith("insecure") ? "createInsecureRfcommSocket" : "createRfcommSocket", int.class)
                                            .invoke(dev, 21);
                            t.connect();
                            s = t;
                            break;
                        } catch (Exception e) {
                            Log.w("DotHeadset", "  " + e.getMessage());
                        }
                    }
                    if (s == null) throw new java.io.IOException("no JBL control channel");
                }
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
                    if (samsung ? drainSamsung() : drainRace()) post();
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

    void stop() {
        closed = true;
        try { if (sock != null) sock.close(); } catch (Exception ignored) {}
    }

    void set(int m) {
        BluetoothSocket s = sock;
        if (s == null) return;
        mode = m; // optimistic; the headset confirms with an event
        post();
        byte[] f = samsung ? samsungFrame(120, new int[]{m}) : race(m);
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

    private void post() { h.post(changed); }

    // ---------------------------------------------------------------- Samsung SPP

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

    /** CRC-16/XMODEM. */
    static int crc16(int[] b, int len) {
        int crc = 0;
        for (int i = 0; i < len; i++) {
            crc ^= (b[i] & 0xFF) << 8;
            for (int j = 0; j < 8; j++) crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) & 0xFFFF : (crc << 1) & 0xFFFF;
        }
        return crc;
    }

    private int u(int i) { return rx.get(i) & 0xFF; }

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

    /** body[1..end) is the payload. */
    private void onSamsung(int id, int[] body, int end) {
        int n = end - 1; // payload length
        if (id == 119 && n >= 1 && body[1] <= 2) mode = body[1];
        else if (id == 97 && n > 12) {
            left = pct(body[1 + 2]); right = pct(body[1 + 3]); caseLevel = pct(body[1 + 7]);
            if (body[1 + 12] <= 2) mode = body[1 + 12];
        } else if (id == 96 && n > 7) {
            left = pct(body[1 + 1]); right = pct(body[1 + 2]); caseLevel = pct(body[1 + 6]);
        }
    }

    static Integer pct(int raw) { return raw <= 100 ? raw : null; }

    // ---------------------------------------------------------------- Airoha RACE (JBL)

    static final int[] JBL_FILTER = {0x00, 0x01, 0x0A, 0x09}; // off, ANC, ambient aware, talk-thru

    static byte[] race(int m) {
        int[] p = m == OFF ? new int[]{0x00, 0x0B} : new int[]{0x00, 0x0A, JBL_FILTER[m], 0x00};
        int len = p.length + 2, id = 0x0E06;
        byte[] f = new byte[4 + len];
        f[0] = 0x05; f[1] = 0x5A; f[2] = (byte) (len & 0xFF); f[3] = (byte) (len >> 8);
        f[4] = (byte) (id & 0xFF); f[5] = (byte) (id >> 8);
        for (int i = 0; i < p.length; i++) f[6 + i] = (byte) p[i];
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
                int filter = u(9);
                for (int m = 0; m < JBL_FILTER.length; m++) if (JBL_FILTER[m] == filter) { mode = m; any = true; }
            }
            rx.subList(0, 4 + len).clear();
        }
    }

    /** Self-check of the framing against PodBar's verified bytes. Run: HeadsetCheck (debug only). */
    static void check() {
        byte[] anc = race(ANC);
        if (anc.length != 10 || anc[0] != 0x05 || anc[1] != 0x5A || anc[2] != 6 || anc[4] != 0x06 || anc[5] != 0x0E || anc[8] != 0x01)
            throw new AssertionError("race frame");
        byte[] s = samsungFrame(120, new int[]{1});
        if (s.length != 8 || (s[0] & 0xFF) != 0xFD || s[1] != 4 || s[3] != 120 || s[4] != 1 || (s[7] & 0xFF) != 0xDD)
            throw new AssertionError("samsung frame");
        int[] body = {120, 1, s[5] & 0xFF, s[6] & 0xFF};
        if (crc16(body, 2) != ((s[5] & 0xFF) | (s[6] & 0xFF) << 8)) throw new AssertionError("crc");
    }
}
