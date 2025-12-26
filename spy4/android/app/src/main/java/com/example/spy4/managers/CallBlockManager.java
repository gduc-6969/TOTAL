package com.example.spy4.managers;

import android.content.Context;
import android.telecom.TelecomManager;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

public class CallBlockManager {
    private static final String TAG = "CallBlockManager";
    
    private Context context;
    private TelecomManager telecomManager;
    private TelephonyManager telephonyManager;
    private List<String> blockedNumbers;
    private PhoneStateListener phoneStateListener;
    
    public CallBlockManager(Context context) {
        this.context = context;
        this.telecomManager = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
        this.telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        this.blockedNumbers = new ArrayList<>();
        initializePhoneStateListener();
    }
    
    private void initializePhoneStateListener() {
        phoneStateListener = new PhoneStateListener() {
            @Override
            public void onCallStateChanged(int state, String phoneNumber) {
                super.onCallStateChanged(state, phoneNumber);
                
                switch (state) {
                    case TelephonyManager.CALL_STATE_RINGING:
                        Log.d(TAG, "Incoming call from: " + phoneNumber);
                        if (isNumberBlocked(phoneNumber)) {
                            Log.d(TAG, "Blocking call from: " + phoneNumber);
                            blockIncomingCall();
                        }
                        break;
                    case TelephonyManager.CALL_STATE_IDLE:
                        Log.d(TAG, "Call ended");
                        break;
                    case TelephonyManager.CALL_STATE_OFFHOOK:
                        Log.d(TAG, "Call answered");
                        break;
                }
            }
        };
    }
    
    public void startCallMonitoring() {
        if (telephonyManager != null) {
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE);
            Log.d(TAG, "Call monitoring started");
        }
    }
    
    public void stopCallMonitoring() {
        if (telephonyManager != null) {
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE);
            Log.d(TAG, "Call monitoring stopped");
        }
    }
    
    public void blockNumber(String phoneNumber) {
        if (phoneNumber != null && !phoneNumber.isEmpty()) {
            if (!blockedNumbers.contains(phoneNumber)) {
                blockedNumbers.add(phoneNumber);
                Log.d(TAG, "Number blocked: " + phoneNumber);
            }
        }
    }
    
    public void unblockNumber(String phoneNumber) {
        if (phoneNumber != null && !phoneNumber.isEmpty()) {
            blockedNumbers.remove(phoneNumber);
            Log.d(TAG, "Number unblocked: " + phoneNumber);
        }
    }
    
    public boolean isNumberBlocked(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            return false;
        }
        
        String cleanNumber = phoneNumber.replaceAll("[^0-9+]", "");
        
        for (String blockedNumber : blockedNumbers) {
            String cleanBlockedNumber = blockedNumber.replaceAll("[^0-9+]", "");
            if (cleanNumber.equals(cleanBlockedNumber) || 
                cleanNumber.endsWith(cleanBlockedNumber.substring(Math.max(0, cleanBlockedNumber.length() - 10)))) {
                return true;
            }
        }
        
        return false;
    }
    
    public List<String> getBlockedNumbers() {
        return new ArrayList<>(blockedNumbers);
    }
    
    private void blockIncomingCall() {
        try {
            if (telecomManager != null) {
                // Check if we are the default dialer
                String defaultDialer = telecomManager.getDefaultDialerPackage();
                if (context.getPackageName().equals(defaultDialer)) {
                    telecomManager.endCall();
                    Log.d(TAG, "Call blocked successfully");
                } else {
                    Log.w(TAG, "Cannot block call: app is not the default dialer. Current default: " + defaultDialer);
                }
            }
        } catch (SecurityException e) {
            Log.e(TAG, "Permission denied to end call", e);
        } catch (Exception e) {
            Log.e(TAG, "Error blocking call", e);
        }
    }
    
    public void clearAllBlockedNumbers() {
        blockedNumbers.clear();
        Log.d(TAG, "All blocked numbers cleared");
    }
    
    public void setBlockedNumbers(List<String> numbers) {
        this.blockedNumbers.clear();
        if (numbers != null) {
            this.blockedNumbers.addAll(numbers);
        }
        Log.d(TAG, "Blocked numbers updated: " + blockedNumbers.size() + " numbers");
    }
}