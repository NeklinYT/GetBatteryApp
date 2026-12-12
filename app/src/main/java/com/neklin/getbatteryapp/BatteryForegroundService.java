package com.neklin.getbatteryapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public class BatteryForegroundService extends Service implements BatteryListener {
    private static final String TAG = "BatteryFgService";
    private static final String CHANNEL_ID = "battery_fg_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final long RE_ADVERTISE_INTERVAL_MS = 60_000L;

    private BleAdvertiserManager bleManager;
    private BatteryReceiver batteryReceiver;
    private NotificationManager notificationManager;
    private final Handler reAdvertiseHandler = new Handler(Looper.getMainLooper());
    private int lastLevel = -1;
    private boolean receiverRegistered = false;

    private final Runnable reAdvertiseRunnable = new Runnable() {
        @Override public void run() {
            if (lastLevel >= 0 && bleManager != null) {
                bleManager.updateBatteryLevel(lastLevel);
            }
            reAdvertiseHandler.postDelayed(this, RE_ADVERTISE_INTERVAL_MS);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification(-1));

        bleManager = new BleAdvertiserManager(this);
        if (!bleManager.isReady()) {
            Log.e(TAG, "BLE unavailable — stopping");
            stopSelf();
            return;
        }

        batteryReceiver = new BatteryReceiver(this, this);
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(batteryReceiver, filter);
        }
        receiverRegistered = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY; // Android перезапустит сервис, если убьёт
    }

    @Override
    public void onBatteryLevelChanged(int level) {
        lastLevel = level;
        updateNotification(level);
        if (bleManager != null) bleManager.updateBatteryLevel(level);
        // Сбрасываем таймер, чтобы не дублировать рекламу сразу после изменения
        reAdvertiseHandler.removeCallbacks(reAdvertiseRunnable);
        reAdvertiseHandler.postDelayed(reAdvertiseRunnable, RE_ADVERTISE_INTERVAL_MS);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Battery Advertiser", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Трансляция заряда и времени по BLE");
            ch.setShowBadge(false);
            notificationManager.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(int level) {
        String text = level < 0 ? "Ожидание данных..." : "Заряд: " + level + "% • BLE активно";
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Умная подставка")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_dialog_info) // TODO: заменить на свой
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setShowWhen(false)
                .build();
    }

    private void updateNotification(int level) {
        notificationManager.notify(NOTIFICATION_ID, buildNotification(level));
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        reAdvertiseHandler.removeCallbacks(reAdvertiseRunnable);
        if (receiverRegistered) {
            try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
            receiverRegistered = false;
        }
        if (bleManager != null) bleManager.stopAdvertising();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}