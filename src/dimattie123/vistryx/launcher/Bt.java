// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;

/** Bluetooth search and pairing, while the Bluetooth menu is open. */
@SuppressLint("MissingPermission")
class Bt {
    /** Before Android 12, Bluetooth search is part of the device's location, and location has to be on too. */
    static final String[] PERMISSIONS = Build.VERSION.SDK_INT >= 31 ? new String[] {Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}
            : new String[] {Manifest.permission.ACCESS_FINE_LOCATION};

    private final Activity a;
    private final Runnable changed;
    private final BluetoothAdapter adapter;
    final List<BluetoothDevice> found = new ArrayList<BluetoothDevice>();
    private boolean registered;
    /** What happens with the device chosen last. */
    String busyWith, result;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String act = i.getAction();
            BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (BluetoothDevice.ACTION_FOUND.equals(act) || BluetoothDevice.ACTION_NAME_CHANGED.equals(act)) {
                if (!allowed() || d == null || d.getName() == null || d.getBondState() == BluetoothDevice.BOND_BONDED
                        || found.contains(d) || found.size() >= 10) return;
                found.add(d);
            } else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(act)) {
                if (d == null || !d.getAddress().equals(busyWith)) return;
                int s = i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE);
                if (s == BluetoothDevice.BOND_BONDING) return;
                busyWith = null;
                result = s == BluetoothDevice.BOND_BONDED ? t("bluetooth.paired") : t("bluetooth.pairingFailed");
                if (s == BluetoothDevice.BOND_BONDED) found.remove(d);
            }
            changed.run();
        }
    };

    Bt(Activity a, Runnable changed) {
        this.a = a;
        this.changed = changed;
        BluetoothManager m = a.getSystemService(BluetoothManager.class);
        adapter = m == null ? null : m.getAdapter();
    }

    boolean supported() { return adapter != null; }

    boolean allowed() {
        for (String p : PERMISSIONS) if (a.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    /** If location is off, Android before version 12 finds nothing and doesn't say so. */
    boolean locationOff() {
        if (Build.VERSION.SDK_INT >= 31) return false;
        android.location.LocationManager m = a.getSystemService(android.location.LocationManager.class);
        return m != null && !m.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) && !m.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER);
    }

    boolean on() { return adapter != null && adapter.isEnabled(); }

    boolean searching() { return supported() && allowed() && on() && adapter.isDiscovering(); }

    List<BluetoothDevice> paired() {
        if (!supported() || !allowed() || !on()) return new ArrayList<BluetoothDevice>();
        return new ArrayList<BluetoothDevice>(adapter.getBondedDevices());
    }

    String name(BluetoothDevice d) {
        String n = Build.VERSION.SDK_INT >= 30 ? d.getAlias() : null;
        if (n == null) n = d.getName();
        return n == null ? d.getAddress() : n;
    }

    /** Follows Bluetooth while the menu is open. */
    void open() {
        if (registered || !supported() || !allowed()) return;
        IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_FOUND);
        f.addAction(BluetoothDevice.ACTION_NAME_CHANGED);
        f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        // The Bluetooth service is another app than the system itself, so "exported" is needed here.
        if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
        else a.registerReceiver(receiver, f);
        registered = true;
    }

    void search() {
        if (!supported() || !allowed() || !on()) return;
        found.clear();
        result = null;
        if (adapter.isDiscovering()) adapter.cancelDiscovery();
        adapter.startDiscovery();
    }

    void pair(BluetoothDevice d) {
        adapter.cancelDiscovery(); // searching makes pairing unreliable
        result = null;
        busyWith = d.getAddress();
        if (!d.createBond()) { busyWith = null; result = t("bluetooth.pairingFailed"); }
    }

    void close() {
        if (!registered) return;
        registered = false;
        a.unregisterReceiver(receiver);
        if (allowed() && adapter.isDiscovering()) adapter.cancelDiscovery();
        found.clear();
        busyWith = result = null;
    }
}
