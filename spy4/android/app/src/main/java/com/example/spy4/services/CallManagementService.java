package com.example.spy4.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import com.example.spy4.MainActivity;
import com.example.spy4.managers.CallBlockManager;

 
public class CallManagementService extends Service {
    private static final String TAG = "CallManagementService";
    private static final int NOTIFICATION_ID = 1001;
    private static final String CHANNEL_ID = "CallManagementChannel";
    
    private CallBlockManager callBlockManager;
    private final IBinder binder = new LocalBinder();
    
    public class LocalBinder extends Binder {
        public CallManagementService getService() {
            return CallManagementService.this;
        }
    }
    
    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Service created");
        
        callBlockManager = new CallBlockManager(this);
        createNotificationChannel();
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "Service started");
        
        startForeground(NOTIFICATION_ID, createNotification());
        
        callBlockManager.startCallMonitoring();
        
        return START_STICKY;
    }
    
    @Override
    public IBinder onBind(Intent intent) {
        Log.d(TAG, "Service bound");
        return binder;
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "Service destroyed");
        
        if (callBlockManager != null) {
            callBlockManager.stopCallMonitoring();
        }
    }
    
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Call Management Service",
                NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Service for managing call blocking");
            channel.setShowBadge(false);
            
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }
    
    private Notification createNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 
            0, 
            notificationIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        
        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Call Management Active")
            .setContentText("Monitoring incoming calls for blocking")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build();
    }
    
    public CallBlockManager getCallBlockManager() {
        return callBlockManager;
    }
    
    public void blockNumber(String phoneNumber) {
        if (callBlockManager != null) {
            callBlockManager.blockNumber(phoneNumber);
        }
    }
    
    public void unblockNumber(String phoneNumber) {
        if (callBlockManager != null) {
            callBlockManager.unblockNumber(phoneNumber);
        }
    }
    
    public boolean isNumberBlocked(String phoneNumber) {
        if (callBlockManager != null) {
            return callBlockManager.isNumberBlocked(phoneNumber);
        }
        return false;
    }
}