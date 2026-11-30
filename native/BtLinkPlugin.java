package com.yazpac.ranman;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.os.Build;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

@CapacitorPlugin(
    name = "BtLink",
    permissions = {@Permission(alias = "bt", strings = {"android.permission.BLUETOOTH_CONNECT"})}
)
public class BtLinkPlugin extends Plugin {
    private static final UUID APP_UUID = UUID.fromString("8f0c3e5a-2b7d-4c1e-9a64-5d3f7a1b2c90");
    private BluetoothServerSocket server;
    private BluetoothSocket socket;
    private OutputStream out;

    private boolean needPerm() {
        return Build.VERSION.SDK_INT >= 31 && getPermissionState("bt") != PermissionState.GRANTED;
    }

    @PluginMethod
    public void listPaired(PluginCall call) {
        if (needPerm()) { requestPermissionForAlias("bt", call, "permDone"); return; }
        doList(call);
    }

    @PluginMethod
    public void listen(PluginCall call) {
        if (needPerm()) { requestPermissionForAlias("bt", call, "permDone"); return; }
        doListen(call);
    }

    @PluginMethod
    public void connect(PluginCall call) {
        if (needPerm()) { requestPermissionForAlias("bt", call, "permDone"); return; }
        doConnect(call);
    }

    @PermissionCallback
    private void permDone(PluginCall call) {
        if (getPermissionState("bt") != PermissionState.GRANTED) {
            call.reject("Permiso de Bluetooth denegado");
            return;
        }
        String m = call.getMethodName();
        if ("listPaired".equals(m)) doList(call);
        else if ("listen".equals(m)) doListen(call);
        else if ("connect".equals(m)) doConnect(call);
        else call.reject("Operacion desconocida");
    }

    private BluetoothAdapter adapterOrReject(PluginCall call) {
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null || !ad.isEnabled()) {
            call.reject("Activa el Bluetooth del movil");
            return null;
        }
        return ad;
    }

    private void doList(PluginCall call) {
        BluetoothAdapter ad = adapterOrReject(call);
        if (ad == null) return;
        JSArray arr = new JSArray();
        try {
            Set<BluetoothDevice> set = ad.getBondedDevices();
            for (BluetoothDevice d : set) {
                JSObject o = new JSObject();
                o.put("name", d.getName());
                o.put("address", d.getAddress());
                arr.put(o);
            }
        } catch (SecurityException e) {
            call.reject("Sin permiso de Bluetooth");
            return;
        }
        JSObject r = new JSObject();
        r.put("devices", arr);
        call.resolve(r);
    }

    private void doListen(PluginCall call) {
        final BluetoothAdapter ad = adapterOrReject(call);
        if (ad == null) return;
        closeAll();
        new Thread(() -> {
            try {
                server = ad.listenUsingRfcommWithServiceRecord("YazPac", APP_UUID);
                BluetoothSocket s = server.accept();
                try { server.close(); } catch (IOException ignored) { }
                attach(s);
            } catch (Exception e) {
                state("closed");
            }
        }).start();
        call.resolve();
    }

    private void doConnect(PluginCall call) {
        final BluetoothAdapter ad = adapterOrReject(call);
        if (ad == null) return;
        final String addr = call.getString("address");
        if (addr == null) { call.reject("Falta la direccion"); return; }
        closeAll();
        new Thread(() -> {
            try {
                BluetoothDevice d = ad.getRemoteDevice(addr);
                BluetoothSocket s = d.createRfcommSocketToServiceRecord(APP_UUID);
                ad.cancelDiscovery();
                s.connect();
                attach(s);
                call.resolve();
            } catch (Exception e) {
                call.reject("No se pudo conectar: " + e.getMessage());
            }
        }).start();
    }

    private void attach(final BluetoothSocket s) throws IOException {
        socket = s;
        out = s.getOutputStream();
        state("connected");
        new Thread(() -> {
            try {
                BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
                String line;
                while ((line = br.readLine()) != null) {
                    JSObject o = new JSObject();
                    o.put("data", line);
                    notifyListeners("msg", o);
                }
            } catch (Exception ignored) { }
            state("closed");
        }).start();
    }

    private void state(String st) {
        JSObject o = new JSObject();
        o.put("state", st);
        notifyListeners("state", o);
    }

    @PluginMethod
    public void send(PluginCall call) {
        String d = call.getString("data");
        try {
            synchronized (this) {
                if (out == null || d == null) { call.reject("Sin conexion"); return; }
                out.write((d + "\n").getBytes("UTF-8"));
                out.flush();
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("Error al enviar");
        }
    }

    @PluginMethod
    public void close(PluginCall call) {
        closeAll();
        call.resolve();
    }

    private synchronized void closeAll() {
        try { if (socket != null) socket.close(); } catch (Exception ignored) { }
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        socket = null;
        server = null;
        out = null;
    }

    @Override
    protected void handleOnDestroy() {
        closeAll();
    }
}
