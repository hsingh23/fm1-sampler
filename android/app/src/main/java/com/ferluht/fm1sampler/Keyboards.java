package com.ferluht.fm1sampler;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.media.midi.MidiDevice;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiInputPort;
import android.media.midi.MidiManager;
import android.media.midi.MidiOutputPort;
import android.media.midi.MidiReceiver;
import android.os.Handler;
import android.os.ParcelUuid;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.DelayQueue;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;

/**
 * Other keyboards and the FM-1 over Bluetooth, next to the FM-1 control-surface link of {@link Backend} (USB, repo firmware).
 * <ul>
 * <li>USB keyboards (any USB MIDI device that is not the FM-1, e.g. CME Xkey 37): their notes play the selected track with their velocity,
 * and every channel message (notes, CC, pitch bend) is passed through to the FM-1 over Bluetooth so its own synth plays along.</li>
 * <li>FM-1 over Bluetooth MIDI (stock M-VAVE firmware): found by a BLE scan for the MIDI service and opened by the app itself (no
 * separate pairing app). It gets the pass-through; notes it sends (its keys) play the selected track too, and are not sent back.</li>
 * </ul>
 * Only plain channel messages go over Bluetooth: never the SysEx screen stream of the USB control-surface link.
 */
final class Keyboards {
    static final String TAG = "fm1sampler";
    static final ParcelUuid BLE_MIDI = ParcelUuid.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700");

    final Context ctx;
    final MidiManager midi;
    final Handler main;
    final long engine;
    final Map<Integer, Source> usb = new HashMap<>();   // MidiDeviceInfo id -> open keyboard
    volatile MidiInputPort toBle;                        // FM-1 over Bluetooth: what we pass through
    MidiDevice bleDevice;
    MidiOutputPort fromBle;
    String bleAddress;
    boolean scanning, bleOpening;
    volatile boolean passThrough = true;
    volatile int xkeyChannel = 1;   // 0..15: the Xkey's pass-through goes out on this channel (page XKEY of the app)
    volatile boolean bleJustConnected;   // the ticker resends the voices / volumes set in the app
    int lastFm1Channel = -1;

    /** MIDI for the Bluetooth FM-1 that is due later (FM LOOP replay is scheduled ~120 ms ahead): one thread sends each on time. */
    static final class Due implements Delayed {
        final long at; final byte[] b;
        Due(long at, byte[] b) { this.at = at; this.b = b; }
        @Override public long getDelay(TimeUnit u) { return u.convert(at - System.nanoTime(), TimeUnit.NANOSECONDS); }
        @Override public int compareTo(Delayed o) { return Long.compare(at, ((Due) o).at); }
    }
    final DelayQueue<Due> due = new DelayQueue<>();
    Thread sender;
    /** Timed MIDI from the engine: {delayUs, len, b0, b1, b2} per message. */
    void sendTimed(int[] m) {
        long now = System.nanoTime();
        for (int i = 0; i + 4 < m.length; i += 5) {
            byte[] b = new byte[m[i + 1]];
            for (int k = 0; k < b.length; k++) b[k] = (byte) m[i + 2 + k];
            if ((b[0] & 0xf0) != 0x90 && (b[0] & 0xf0) != 0x80) Log.i(TAG, "to FM-1: " + hex(b));
            if (m[i] <= 0) sendBle(b, b.length); else due.put(new Due(now + m[i] * 1000L, b));
        }
        if (sender == null) {
            sender = new Thread(() -> {
                while (active) try { Due d = due.take(); sendBle(d.b, d.b.length); } catch (InterruptedException e) { return; }
            }, "fm1-ble-out");
            sender.setDaemon(true);
            sender.start();
        }
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02X ", x)); return s.toString().trim(); }
    ScanCallback scanCb;

    Keyboards(Context c, MidiManager m, Handler h, long engine) { ctx = c; midi = m; main = h; this.engine = engine; }

    static boolean isFm1(MidiDeviceInfo i) {
        String n = String.valueOf(i.getProperties().getString(MidiDeviceInfo.PROPERTY_NAME)).toLowerCase();
        return n.contains("fm-1") || n.contains("fm1") || n.contains("m-vave") || n.contains("mvave");
    }
    static boolean isFm1Name(String name) {
        if (name == null) return false;
        String n = name.toLowerCase();
        return n.contains("fm-1") || n.contains("fm1") || n.contains("m-vave") || n.contains("mvave");
    }

    // ---- USB keyboards ----
    /** Opens every USB MIDI device that is not the FM-1 and is not open yet; forgets the ones that went away. */
    synchronized void refreshUsb() {
        if (midi == null) return;
        List<Integer> present = new ArrayList<>();
        for (MidiDeviceInfo i : midi.getDevices()) {
            if (i.getType() != MidiDeviceInfo.TYPE_USB || isFm1(i) || i.getOutputPortCount() == 0) continue;
            present.add(i.getId());
            if (usb.containsKey(i.getId())) continue;
            final String name = String.valueOf(i.getProperties().getString(MidiDeviceInfo.PROPERTY_NAME));
            final Source s = new Source(name, true);
            usb.put(i.getId(), s);
            midi.openDevice(i, d -> {
                synchronized (Keyboards.this) {
                    if (d == null) { usb.remove(i.getId()); return; }
                    if (usb.get(i.getId()) != s) { try { d.close(); } catch (Exception ignored) { } return; }
                    s.device = d;
                    s.out = d.openOutputPort(0);
                    if (s.out != null) s.out.connect(s);
                    Log.i(TAG, "keyboard connected: " + name);
                    Native.say(engine, name.toUpperCase() + " CONNECTED");
                }
            }, main);
        }
        for (Integer id : new ArrayList<>(usb.keySet())) if (!present.contains(id)) usb.remove(id).close();
    }

    // ---- FM-1 over Bluetooth ----
    /** Starts a BLE scan for the FM-1 unless it is connected or a scan runs. Needs BLUETOOTH_SCAN + BLUETOOTH_CONNECT (Android 12+). */
    synchronized void connectBle() {
        if (!active || toBle != null || bleOpening || scanning || midi == null) return;
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
        if (ad == null || !ad.isEnabled()) { Log.i(TAG, "ble: bluetooth off"); return; }
        BluetoothLeScanner sc = ad.getBluetoothLeScanner();
        if (sc == null) return;
        scanCb = new ScanCallback() {
            @Override public void onScanResult(int type, ScanResult r) { found(r.getDevice(), r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName()); }
            @Override public void onBatchScanResults(List<ScanResult> rs) { for (ScanResult r : rs) onScanResult(0, r); }
            @Override public void onScanFailed(int code) { Log.w(TAG, "ble scan failed " + code); synchronized (Keyboards.this) { scanning = false; } }
        };
        try {
            sc.startScan(Collections.singletonList(new ScanFilter.Builder().setServiceUuid(BLE_MIDI).build()),
                new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCb);
            scanning = true;
            Log.i(TAG, "ble: scanning for the FM-1");
            main.postDelayed(this::scanTimeout, 20000);
        } catch (SecurityException e) { Log.w(TAG, "ble: no permission " + e); }
    }
    /** No FM-1 found in this scan: rest, then look again (only while the app runs). */
    synchronized void scanTimeout() {
        if (!scanning) return;
        stopScan();
        if (active) main.postDelayed(this::connectBle, 10000);
    }
    volatile boolean active = true;
    synchronized void stopScan() {
        if (!scanning) return;
        scanning = false;
        try {
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothLeScanner sc = bm.getAdapter().getBluetoothLeScanner();
            if (sc != null && scanCb != null) sc.stopScan(scanCb);
        } catch (Exception e) { Log.w(TAG, "ble stop: " + e); }
    }
    synchronized void found(BluetoothDevice dev, String advName) {
        if (toBle != null || bleOpening) return;
        String name = advName;
        try { if (name == null) name = dev.getName(); } catch (SecurityException ignored) { }
        if (!isFm1Name(name)) { Log.i(TAG, "ble: skip MIDI device " + name); return; }
        stopScan();
        bleOpening = true;
        final String label = name;
        Log.i(TAG, "ble: opening " + label + " " + dev.getAddress());
        midi.openBluetoothDevice(dev, d -> {
            synchronized (Keyboards.this) {
                bleOpening = false;
                if (d == null) { Log.w(TAG, "ble: open failed"); main.postDelayed(this::connectBle, 3000); return; }
                bleDevice = d; bleAddress = dev.getAddress();
                toBle = d.openInputPort(0);
                fromBle = d.openOutputPort(0);
                if (fromBle != null) fromBle.connect(new Source(label, false));
                Log.i(TAG, "ble: FM-1 connected, in " + (toBle != null) + " out " + (fromBle != null));
                Native.say(engine, "FM-1 BLUETOOTH CONNECTED");
                bleJustConnected = true;
            }
        }, main);
    }
    /** A device went away: if it was the Bluetooth FM-1, drop the link and look for it again. */
    synchronized void onRemoved(MidiDeviceInfo i) {
        if (i.getType() == MidiDeviceInfo.TYPE_BLUETOOTH && bleDevice != null && bleDevice.getInfo().getId() == i.getId()) {
            closeBle();
            Native.say(engine, "FM-1 BLUETOOTH LOST");
            main.postDelayed(this::connectBle, 2000);
        }
        refreshUsb();
    }
    synchronized void closeBle() {
        try { if (fromBle != null) fromBle.close(); } catch (Exception ignored) { }
        try { if (toBle != null) toBle.close(); } catch (Exception ignored) { }
        try { if (bleDevice != null) bleDevice.close(); } catch (Exception ignored) { }
        fromBle = null; toBle = null; bleDevice = null;
    }
    synchronized void close() {
        active = false;
        if (sender != null) sender.interrupt();
        stopScan();
        closeBle();
        for (Source s : usb.values()) s.close();
        usb.clear();
    }
    boolean bleConnected() { return toBle != null; }
    /** Plain MIDI to the Bluetooth FM-1 (pass-through, Program Change of the FM-1 page). */
    void sendBle(byte[] b, int n) {
        MidiInputPort p = toBle;
        if (p == null || n <= 0) return;
        try { p.send(b, 0, n); } catch (Exception e) { Log.w(TAG, "ble send: " + e); }
    }

    /** One input: its own running-status parser (sources never share parser state). */
    final class Source extends MidiReceiver {
        final String name; final boolean forward;
        MidiDevice device; MidiOutputPort out;
        int status, need, len; final byte[] msg = new byte[3];
        boolean inSysex;
        Source(String name, boolean forward) { this.name = name; this.forward = forward; }

        @Override public void onSend(byte[] d, int off, int count, long ts) {
            for (int k = off; k < off + count; k++) {
                int b = d[k] & 0xff;
                if (b >= 0xf8) continue;                               // real time
                if (b == 0xf0) { inSysex = true; continue; }
                if (b == 0xf7) { inSysex = false; continue; }
                if (b >= 0x80) { inSysex = false; if (b >= 0xf0) { status = 0; continue; } status = b; len = 1; msg[0] = (byte) b; int t = b & 0xf0; need = t == 0xc0 || t == 0xd0 ? 2 : 3; continue; }
                if (inSysex || status == 0) continue;
                if (len == 0) len = 1;                                 // running status
                msg[len++] = (byte) b;
                if (len == need) { message(msg, need); len = 0; }
            }
        }
        void message(byte[] m, int n) {
            int t = m[0] & 0xf0;
            if (n == 3 && (t == 0x90 || t == 0x80)) {
                int note = m[1] & 0x7f, vel = m[2] & 0x7f;
                try {
                    if (!forward && t == 0x90 && vel > 0) {   // the FM-1's keys: their channel is AUTO's
                        int ch = m[0] & 15;
                        if (ch != lastFm1Channel) { lastFm1Channel = ch; Log.i(TAG, "FM-1 keys send on channel " + (ch + 1)); }
                        Native.extSeen(engine, 1, ch);
                    }
                    Native.extNote(engine, note, vel, t == 0x90 && vel > 0, forward ? 0 : 1);
                } catch (Throwable e) { Log.w(TAG, "extNote: " + e); }
            }
            if (!forward || !passThrough || t == 0xa0) return;          // poly aftertouch would flood Bluetooth: not passed
            byte[] o = new byte[n];
            System.arraycopy(m, 0, o, 0, n);
            o[0] = (byte) (t | (xkeyChannel & 15));                    // re-channelled: the Xkey plays the FM-1 voice on its channel
            sendBle(o, n);
        }
        void close() {
            try { if (out != null) out.close(); } catch (Exception ignored) { }
            try { if (device != null) device.close(); } catch (Exception ignored) { }
        }
    }
}
