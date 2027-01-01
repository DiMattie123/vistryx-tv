// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.util.Log;
import dimattie123.vistryx.link.Link;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Looks for tablets with VISTRYX TV on your own network. One object searches until stop(). */
final class Finder {
    interface Listener { void found(Tablets.Tablet t); } // on the search thread

    private static final int ROUND = 900;
    /** Extra address, for the tests. */
    static String extra;

    private final Context c;
    private final Listener out;
    private volatile boolean stopped;
    private volatile DatagramSocket socket;

    Finder(Context c, Listener out) {
        this.c = c.getApplicationContext();
        this.out = out;
        new Thread("search") { @Override public void run() { search(); } }.start();
    }

    void stop() {
        stopped = true;
        DatagramSocket s = socket;
        if (s != null) s.close();
    }

    /** The Wi-Fi, even if the phone prefers mobile data because the Wi-Fi has no internet. */
    static Network wifi(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        for (Network n : m.getAllNetworks()) {
            NetworkCapabilities k = m.getNetworkCapabilities(n);
            if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !k.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return n;
        }
        return null;
    }

    private void search() {
        for (int round = 0; !stopped; round++) {
            try {
                DatagramSocket s = socket = new DatagramSocket();
                try {
                    if (stopped) return;
                    Network w = wifi(c);
                    if (w != null) w.bindSocket(s);
                    s.setBroadcast(true);
                    // Some routers block a call to everyone; then now and then we ask every address separately.
                    ask(s, targets(round % 5 == 0));
                    listen(s);
                } finally {
                    s.close();
                }
            } catch (IOException e) {
                if (stopped) return;
                Log.w("VistryxRemote", "Search failed", e);
                try { Thread.sleep(ROUND); } catch (InterruptedException x) { return; }
            }
        }
    }

    private static Set<InetAddress> targets(boolean each) throws IOException {
        Set<InetAddress> to = new LinkedHashSet<InetAddress>();
        if (extra != null) to.add(InetAddress.getByName(extra));
        List<InterfaceAddress> mine = new ArrayList<InterfaceAddress>();
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            // Only Wi-Fi, your own hotspot and a network cable; never the mobile network.
            if (!n.isUp() || n.isLoopback() || n.isPointToPoint() || !n.getName().matches("(s?wlan|ap|eth).*")) continue;
            for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getAddress() instanceof Inet4Address) mine.add(a);
        }
        for (InterfaceAddress a : mine) if (a.getBroadcast() != null) to.add(a.getBroadcast());
        if (each) for (InterfaceAddress a : mine) {
            byte[] b = a.getAddress().getAddress();
            if (a.getNetworkPrefixLength() < 16) continue;
            for (int i = 1; i < 255; i++) {
                byte[] o = b.clone();
                o[3] = (byte) i;
                if (o[3] != b[3]) to.add(InetAddress.getByAddress(o));
            }
        }
        return to;
    }

    private void ask(DatagramSocket s, Set<InetAddress> to) {
        byte[] q = Link.ASK.getBytes(StandardCharsets.UTF_8);
        for (InetAddress a : to) {
            if (stopped) return;
            try { s.send(new DatagramPacket(q, q.length, new InetSocketAddress(a, Link.FIND_PORT))); }
            catch (IOException e) { /* this address doesn't exist; try the next one */ }
        }
    }

    private void listen(DatagramSocket s) throws IOException {
        byte[] buf = new byte[512];
        long end = System.nanoTime() + ROUND * 1000000L;
        for (long left; !stopped && (left = (end - System.nanoTime()) / 1000000) > 0; ) {
            s.setSoTimeout((int) left);
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            try { s.receive(p); } catch (SocketTimeoutException e) { return; }
            Tablets.Tablet t = parse(new String(buf, 0, p.getLength(), StandardCharsets.UTF_8), p.getAddress().getHostAddress());
            if (t != null && !stopped) out.found(t);
        }
    }

    static Tablets.Tablet parse(String s, String host) {
        String[] f = s.split(" ", 4);
        if (f.length < 4 || !f[0].equals(Link.ANSWER) || !f[1].matches("\\d{1,5}") || !f[2].matches("[0-9a-f]{8,32}")) return null;
        int port = Integer.parseInt(f[1]);
        return port < 1 || port > 65535 ? null : new Tablets.Tablet(f[2], Link.cleanName(f[3]), host, port, null);
    }
}
