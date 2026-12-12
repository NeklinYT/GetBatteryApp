package com.neklin.getbatteryapp;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.os.ParcelUuid;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

public class BleAdvertiserManager {
    private static final String TAG = "BleAdvertiserManager";
    private static final UUID BATTERY_SERVICE_UUID =
            UUID.fromString("0000180F-0000-1000-8000-00805f9b34fb");

    private BluetoothLeAdvertiser advertiser;
    private AdvertiseCallback advertiseCallback;
    private boolean isAdvertising = false;

    public BleAdvertiserManager(Context context) {
        BluetoothManager bluetoothManager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter bluetoothAdapter = bluetoothManager.getAdapter();
        if (bluetoothAdapter != null && bluetoothAdapter.isEnabled()) {
            advertiser = bluetoothAdapter.getBluetoothLeAdvertiser();
        }
    }

    public boolean isReady() {
        return advertiser != null;
    }

    @SuppressLint("MissingPermission")
    public void updateBatteryLevel(int level) {
        if (advertiser == null) return;
        stopAdvertising();

        // 5 байт service data: [level] + 4 байта unix time (LE)
        // В эфире Android добавит UUID 0F 18 спереди → итого 7 байт
        long unixSeconds = System.currentTimeMillis() / 1000L;
        ByteBuffer bb = ByteBuffer.allocate(5).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) (level & 0xFF));
        bb.putInt((int) unixSeconds);
        byte[] serviceData = bb.array();

        AdvertiseSettings settings = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true)
                .build();

        AdvertiseData data = new AdvertiseData.Builder()
                .addServiceUuid(new ParcelUuid(BATTERY_SERVICE_UUID))
                .addServiceData(new ParcelUuid(BATTERY_SERVICE_UUID), serviceData)
                .setIncludeDeviceName(false)
                .build();

        advertiseCallback = new AdvertiseCallback() {
            @Override
            public void onStartSuccess(AdvertiseSettings s) {
                isAdvertising = true;
                Log.i(TAG, "Advertising: level=" + level + " t=" + unixSeconds);
            }
            @Override
            public void onStartFailure(int errorCode) {
                isAdvertising = false;
                Log.e(TAG, "Advertising failed: " + errorCode);
            }
        };

        try {
            advertiser.startAdvertising(settings, data, advertiseCallback);
        } catch (SecurityException e) {
            Log.e(TAG, "SecurityException", e);
        }
    }

    @SuppressLint("MissingPermission")
    public void stopAdvertising() {
        if (advertiser != null && isAdvertising && advertiseCallback != null) {
            try { advertiser.stopAdvertising(advertiseCallback); } catch (SecurityException ignored) {}
            isAdvertising = false;
        }
    }
}