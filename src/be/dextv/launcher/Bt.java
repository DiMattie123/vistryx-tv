// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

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

/** Bluetooth zoeken en koppelen, zolang het bluetooth-menu openstaat (Android 12+). */
@SuppressLint("MissingPermission")
class Bt {
    static final String[] PERMISSIONS = {Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN};

    private final Activity a;
    private final Runnable changed;
    private final BluetoothAdapter adapter;
    final List<BluetoothDevice> found = new ArrayList<BluetoothDevice>();
    private boolean registered;
    /** Wat er met het laatst gekozen toestel gebeurt. */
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
                result = s == BluetoothDevice.BOND_BONDED ? t("Gekoppeld") : t("Koppelen mislukt, probeer opnieuw");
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

    boolean supported() { return Build.VERSION.SDK_INT >= 31 && adapter != null; }

    boolean allowed() {
        for (String p : PERMISSIONS) if (a.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    boolean on() { return adapter != null && adapter.isEnabled(); }

    boolean searching() { return supported() && allowed() && on() && adapter.isDiscovering(); }

    List<BluetoothDevice> paired() {
        if (!supported() || !allowed() || !on()) return new ArrayList<BluetoothDevice>();
        return new ArrayList<BluetoothDevice>(adapter.getBondedDevices());
    }

    String name(BluetoothDevice d) {
        String n = d.getAlias();
        if (n == null) n = d.getName();
        return n == null ? d.getAddress() : n;
    }

    /** Volgt bluetooth zolang het menu openstaat. */
    void open() {
        if (registered || !supported() || !allowed()) return;
        IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_FOUND);
        f.addAction(BluetoothDevice.ACTION_NAME_CHANGED);
        f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        // De bluetoothdienst is een andere app dan het systeem zelf, dus "exported" is hier nodig.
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
        adapter.cancelDiscovery(); // zoeken maakt koppelen onbetrouwbaar
        result = null;
        busyWith = d.getAddress();
        if (!d.createBond()) { busyWith = null; result = t("Koppelen mislukt, probeer opnieuw"); }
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
