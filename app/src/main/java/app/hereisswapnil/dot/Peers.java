package app.hereisswapnil.dot;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.util.Log;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds PodBar on Macs on the same Wi-Fi (Bonjour "_podbar._tcp") so zap can ask whichever Mac holds a
 * single-connection headset to let it go. Same wire format as PodBar:
 * "release <address> <unix seconds> <hex HMAC-SHA256(code, "release <address> <seconds>")>\n".
 * The pairing code never leaves the phone; the Mac drops stale (>30 s) or replayed requests.
 * Discovery runs only while home is in front; nothing listens on the phone.
 */
final class Peers {
    static final String TYPE = "_podbar._tcp";
    final NsdManager nsd;
    /** service name -> resolved address */
    final Map<String, InetSocketAddress> macs = new ConcurrentHashMap<>();
    NsdManager.DiscoveryListener discovery;

    Peers(Context c) { nsd = c.getSystemService(NsdManager.class); }

    void start() {
        if (discovery != null) return;
        discovery = new NsdManager.DiscoveryListener() {
            @Override public void onServiceFound(NsdServiceInfo s) {
                if (android.os.Build.VERSION.SDK_INT < 34) return; // ponytail: resolve via ServiceInfoCallback only
                nsd.registerServiceInfoCallback(s, Runnable::run, new NsdManager.ServiceInfoCallback() {
                    @Override public void onServiceUpdated(NsdServiceInfo r) {
                        if (!r.getHostAddresses().isEmpty())
                            macs.put(r.getServiceName(), new InetSocketAddress(r.getHostAddresses().get(0), r.getPort()));
                    }
                    @Override public void onServiceLost() { macs.remove(s.getServiceName()); }
                    @Override public void onServiceInfoCallbackRegistrationFailed(int e) {}
                    @Override public void onServiceInfoCallbackUnregistered() {}
                });
            }
            @Override public void onServiceLost(NsdServiceInfo s) { macs.remove(s.getServiceName()); }
            @Override public void onDiscoveryStarted(String t) {}
            @Override public void onDiscoveryStopped(String t) {}
            @Override public void onStartDiscoveryFailed(String t, int e) { discovery = null; }
            @Override public void onStopDiscoveryFailed(String t, int e) {}
        };
        nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, discovery);
    }

    void stop() {
        if (discovery == null) return;
        try { nsd.stopServiceDiscovery(discovery); } catch (Exception ignored) {}
        discovery = null;
    }

    static String sign(String address, long t, String code) {
        String msg = "release " + address + " " + t;
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            StringBuilder hex = new StringBuilder(msg).append(' ');
            for (byte b : mac.doFinal(msg.getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e); // HmacSHA256 is always present on Android
        }
    }

    /** Same vector as PodBar's PeersTests, so both sides agree byte for byte. */
    static void check() {
        String want = "release e8-7f-95-a1-30-6d 1794401000 539347bfad0ecf18f921e6d71ae5930b2da86aab05254ed157a7e9653b2531f1";
        if (!sign("e8-7f-95-a1-30-6d", 1794401000L, "529812").equals(want)) throw new AssertionError("podbar signature");
    }

    /** Fire-and-forget to every Mac found. Returns how many were asked. */
    int release(String androidAddress, String code) {
        // IOBluetooth writes addresses lowercase with dashes.
        String line = sign(androidAddress.toLowerCase().replace(':', '-'), System.currentTimeMillis() / 1000, code) + "\n";
        for (Map.Entry<String, InetSocketAddress> e : macs.entrySet()) {
            new Thread(() -> {
                try (Socket s = new Socket()) {
                    s.connect(e.getValue(), 1500);
                    OutputStream o = s.getOutputStream();
                    o.write(line.getBytes(StandardCharsets.UTF_8));
                    o.flush();
                    Log.i("DotHeadset", "asked " + e.getKey() + " to release " + androidAddress);
                } catch (Exception x) {
                    Log.w("DotHeadset", "release via " + e.getKey() + ": " + x);
                }
            }).start();
        }
        return macs.size();
    }
}
