package com.example.spy4.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import android.os.Build;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.spy4.MainActivity;
import com.example.spy4.R;
import com.example.spy4.managers.VoiceRecordingManager;

import java.util.concurrent.Executor;

public class CallRecordingService extends Service {
    private static final String TAG = "CallRecordingService";
    private static final String CHANNEL_ID = "CallRecordingChannel";
    private static final int NOTIFICATION_ID = 2002;
    
    private TelephonyManager telephonyManager;
    private VoiceRecordingManager recordingManager;
    private String currentPhoneNumber;
    private boolean isCallActive = false;
    private boolean isListenerRegistered = false; // Track if listener is already registered
    
    // For Android 12+ (API 31+)
    private Object telephonyCallback; 
    // For Android versions below 12
    private PhoneStateListener phoneStateListener;
    
    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "CallRecordingService created");
        
         createNotificationChannel();
         
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                startForeground(
                    NOTIFICATION_ID, 
                    createNotification("Call recording service is running"),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL | ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                );
                Log.d(TAG, "Started as foreground service with PHONE_CALL and MICROPHONE types (Android 14+)");
            } catch (Exception e) {
                Log.e(TAG, "Failed to start foreground service with types, falling back", e);
                startForeground(NOTIFICATION_ID, createNotification("Call recording service is running"));
            }
        } else {
            startForeground(NOTIFICATION_ID, createNotification("Call recording service is running"));
            Log.d(TAG, "Started as foreground service (Android 13 and below)");
        }
        
        telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        recordingManager = VoiceRecordingManager.getInstance(this);
        
        registerPhoneStateListener();
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "CallRecordingService onStartCommand called");
        
        if (isListenerRegistered) {
            Log.d(TAG, "Service already running with registered listener - ignoring duplicate start");
            return START_STICKY;
        }
        
        return START_STICKY;
    }
    
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
    
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Call Recording Service",
                NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Monitors and records phone calls");
            channel.setShowBadge(false);
            
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }
    
    private Notification createNotification(String contentText) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M 
                ? PendingIntent.FLAG_IMMUTABLE 
                : PendingIntent.FLAG_UPDATE_CURRENT
        );
        
        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Call Recording Active")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build();
    }
    
    private void updateNotification(String contentText) {
        NotificationManager notificationManager = 
            (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        
        if (notificationManager != null) {
            notificationManager.notify(NOTIFICATION_ID, createNotification(contentText));
        }
    }
    
    private void registerPhoneStateListener() {
        if (isListenerRegistered) {
            Log.d(TAG, "Phone state listener already registered - skipping");
            return;
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
             registerTelephonyCallback();
        } else {
             registerLegacyPhoneStateListener();
        }
        
        isListenerRegistered = true;
        Log.d(TAG, "Phone state listener registered successfully");
    }
    
    @androidx.annotation.RequiresApi(api = Build.VERSION_CODES.S)
    private void registerTelephonyCallback() {
         Executor executor = ContextCompat.getMainExecutor(this);
        
         class CallStateTelephonyCallback extends TelephonyCallback implements TelephonyCallback.CallStateListener {
            @Override
            public void onCallStateChanged(int state) {
                 handleCallStateChange(state, null);
            }
        }
        
         CallStateTelephonyCallback callbackImpl = new CallStateTelephonyCallback();
        
         telephonyCallback = callbackImpl;
        
         try {
            telephonyManager.registerTelephonyCallback(executor, callbackImpl);
            Log.d(TAG, "TelephonyCallback registered (Android 12+)");
        } catch (SecurityException e) {
            Log.e(TAG, "Permission denied for TelephonyCallback", e);
        } catch (Exception e) {
            Log.e(TAG, "Error registering TelephonyCallback", e);
        }
    }
    
    @SuppressWarnings("deprecation")
    private void registerLegacyPhoneStateListener() {
        phoneStateListener = new PhoneStateListener() {
            @Override
            public void onCallStateChanged(int state, String phoneNumber) {
                handleCallStateChange(state, phoneNumber);
            }
        };
        
        try {
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE);
            Log.d(TAG, "PhoneStateListener registered (Android 11 and below)");
        } catch (SecurityException e) {
            Log.e(TAG, "Permission denied for PhoneStateListener", e);
        }
    }
    
    private void handleCallStateChange(int state, String phoneNumber) {
        Log.d(TAG, "Call state changed: " + getStateString(state) + ", Phone: " + phoneNumber);
        
        switch (state) {
            case TelephonyManager.CALL_STATE_OFFHOOK:
                 handleCallActive(phoneNumber);
                break;
                
            case TelephonyManager.CALL_STATE_RINGING:
                 currentPhoneNumber = phoneNumber;
                Log.d(TAG, "Incoming call from: " + phoneNumber);
                break;
                
            case TelephonyManager.CALL_STATE_IDLE:
                 handleCallEnded();
                break;
        }
    }
    
    private void handleCallActive(String phoneNumber) {
        if (isCallActive) {
            Log.d(TAG, "Call already active, ignoring");
            return;
        }
        
        isCallActive = true;
        
         if (phoneNumber == null || phoneNumber.isEmpty()) {
            phoneNumber = currentPhoneNumber;
        } else {
            currentPhoneNumber = phoneNumber;
        }
        
         if (phoneNumber == null || phoneNumber.isEmpty()) {
            phoneNumber = "Unknown";
            Log.d(TAG, "Phone number not available, using 'Unknown'");
        }
        
        currentPhoneNumber = phoneNumber;
        Log.d(TAG, "Call active with: " + currentPhoneNumber);
        
         new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            startRecording(currentPhoneNumber);
        }, 2500);  
    }
    
    private void handleCallEnded() {
        if (!isCallActive) {
            Log.d(TAG, "No active call to end");
            return;
        }
        
        isCallActive = false;
        Log.d(TAG, "Call ended");
        
        stopRecording();
        currentPhoneNumber = null;
    }
    
    private void startRecording(String phoneNumber) {
        try {
            boolean started = recordingManager.startRecording(phoneNumber);
            if (started) {
                Log.d(TAG, "Recording started for call with: " + phoneNumber);

                updateNotification("Recording call with: " + (phoneNumber != null ? phoneNumber : "Unknown"));
            } else {
                Log.e(TAG, "Failed to start recording");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error starting recording", e);
        }
    }
    
    private void stopRecording() {
        try {
            String recordingPath = recordingManager.stopRecording();
            if (recordingPath != null) {
                Log.d(TAG, "Recording saved: " + recordingPath);
                
                // ❌ BROADCAST DISABLED - Not needed as Accessibility only logs
                // Intent intent = new Intent("com.example.spy4.RECORDING_STOPPED");
                // intent.putExtra("filePath", recordingPath);
                // sendBroadcast(intent);
                
                 updateNotification("Call recording service is running");
            } else {
                Log.w(TAG, "Recording stopped but no file saved");
                updateNotification("Call recording service is running");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error stopping recording", e);
        }
    }
    
    private String getStateString(int state) {
        switch (state) {
            case TelephonyManager.CALL_STATE_IDLE:
                return "IDLE";
            case TelephonyManager.CALL_STATE_RINGING:
                return "RINGING";
            case TelephonyManager.CALL_STATE_OFFHOOK:
                return "OFFHOOK";
            default:
                return "UNKNOWN";
        }
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "CallRecordingService destroyed");
        
        // Reset the listener flag
        isListenerRegistered = false;
        
        // Stop any active recording
        if (recordingManager != null && recordingManager.isRecording()) {
            try {
                recordingManager.stopRecording();
            } catch (Exception e) {
                Log.e(TAG, "Error stopping recording on destroy", e);
            }
        }
        
        // Unregister listeners
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (telephonyCallback != null) {
                try {
                    telephonyManager.unregisterTelephonyCallback((TelephonyCallback) telephonyCallback);
                    Log.d(TAG, "TelephonyCallback unregistered");
                } catch (Exception e) {
                    Log.e(TAG, "Error unregistering TelephonyCallback", e);
                }
            }
        } else {
            if (phoneStateListener != null) {
                try {
                    telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE);
                    Log.d(TAG, "PhoneStateListener unregistered");
                } catch (Exception e) {
                    Log.e(TAG, "Error unregistering PhoneStateListener", e);
                }
            }
        }
        
        // Stop foreground
        stopForeground(true);
    }
}
