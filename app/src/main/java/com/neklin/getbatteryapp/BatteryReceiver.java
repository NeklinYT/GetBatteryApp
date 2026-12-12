package com.neklin.getbatteryapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;

public class BatteryReceiver extends BroadcastReceiver {
    private final BatteryListener listener;
    private final BatteryManager batteryManager;

    public BatteryReceiver(Context context, BatteryListener listener) {
        this.listener = listener;
        this.batteryManager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
            // Используем системное отфильтрованное значение (как в статус-баре)
            if (batteryManager != null) {
                int batteryPct = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (batteryPct != -1 && listener != null) {
                    listener.onBatteryLevelChanged(batteryPct);
                }
            }
        }
    }
}