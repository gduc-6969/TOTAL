package com.example.spy4.managers;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.Telephony;
import com.example.spy4.models.SmsMessage;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class SmsManager {
    private Context context;
    
    public SmsManager(Context context) {
        this.context = context;
    }
    
    public List<SmsMessage> getAllSmsMessages() {
        List<SmsMessage> smsList = new ArrayList<>();
        android.util.Log.d("SmsManager", "Starting to retrieve SMS messages");
        
        try {
            Uri smsUri = Telephony.Sms.CONTENT_URI;
            android.util.Log.d("SmsManager", "SMS URI: " + smsUri.toString());
            
            String[] projection = {
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.THREAD_ID
            };
            
            Cursor cursor = context.getContentResolver().query(
                smsUri, 
                projection, 
                null, 
                null, 
                Telephony.Sms.DATE + " DESC"
            );
            
            if (cursor != null) {
                android.util.Log.d("SmsManager", "Cursor is not null, count: " + cursor.getCount());
                
                while (cursor.moveToNext()) {
                    String address = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS));
                    String body = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.BODY));
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(Telephony.Sms.DATE));
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE));
                    String threadId = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID));
                    
                    SmsMessage sms = new SmsMessage(
                        address,
                        body,
                        new Date(dateMillis),
                        type,
                        threadId
                    );
                    
                    smsList.add(sms);
                }
                cursor.close();
                android.util.Log.d("SmsManager", "Retrieved " + smsList.size() + " SMS messages");
            } else {
                android.util.Log.e("SmsManager", "Cursor is null - no access to SMS provider");
            }
        } catch (SecurityException e) {
            android.util.Log.e("SmsManager", "SecurityException: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            android.util.Log.e("SmsManager", "Exception: " + e.getMessage());
            e.printStackTrace();
        }
        
        return smsList;
    }
    
    public List<SmsMessage> getSmsFromNumber(String phoneNumber) {
        List<SmsMessage> smsList = new ArrayList<>();
        
        try {
            Uri smsUri = Telephony.Sms.CONTENT_URI;
            String[] projection = {
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.THREAD_ID
            };
            
            String selection = Telephony.Sms.ADDRESS + " = ?";
            String[] selectionArgs = {phoneNumber};
            
            Cursor cursor = context.getContentResolver().query(
                smsUri,
                projection,
                selection,
                selectionArgs,
                Telephony.Sms.DATE + " DESC"
            );
            
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String address = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS));
                    String body = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.BODY));
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(Telephony.Sms.DATE));
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE));
                    String threadId = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID));
                    
                    SmsMessage sms = new SmsMessage(
                        address,
                        body,
                        new Date(dateMillis),
                        type,
                        threadId
                    );
                    
                    smsList.add(sms);
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return smsList;
    }
}