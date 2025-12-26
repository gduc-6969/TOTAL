package com.example.spy4.managers;

import android.content.Context;
import android.database.Cursor;
import android.provider.CallLog;
import com.example.spy4.models.CallLogEntry;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class CallLogManager {
    private Context context;
    
    public CallLogManager(Context context) {
        this.context = context;
    }
    
    public List<CallLogEntry> getAllCallLogs() {
        List<CallLogEntry> callLogs = new ArrayList<>();
        android.util.Log.d("CallLogManager", "Starting to retrieve call logs");
        
        try {
            String[] projection = {
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.TYPE
            };
            
            Cursor cursor = context.getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                CallLog.Calls.DATE + " DESC"
            );
            
            if (cursor != null) {
                android.util.Log.d("CallLogManager", "Cursor is not null, count: " + cursor.getCount());
                
                while (cursor.moveToNext()) {
                    String number = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER));
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME));
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DATE));
                    long duration = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION));
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE));
                    
                    CallLogEntry callEntry = new CallLogEntry(
                        number,
                        name,
                        new Date(dateMillis),
                        duration,
                        type
                    );
                    
                    callLogs.add(callEntry);
                }
                cursor.close();
                android.util.Log.d("CallLogManager", "Retrieved " + callLogs.size() + " call logs");
            } else {
                android.util.Log.e("CallLogManager", "Cursor is null - no access to call log provider");
            }
        } catch (SecurityException e) {
            android.util.Log.e("CallLogManager", "SecurityException: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            android.util.Log.e("CallLogManager", "Exception: " + e.getMessage());
            e.printStackTrace();
        }
        
        return callLogs;
    }
    
    public List<CallLogEntry> getCallLogsFromNumber(String phoneNumber) {
        List<CallLogEntry> callLogs = new ArrayList<>();
        
        try {
            String[] projection = {
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.TYPE
            };
            
            String selection = CallLog.Calls.NUMBER + " = ?";
            String[] selectionArgs = {phoneNumber};
            
            Cursor cursor = context.getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                CallLog.Calls.DATE + " DESC"
            );
            
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String number = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER));
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME));
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DATE));
                    long duration = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION));
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE));
                    
                    CallLogEntry callEntry = new CallLogEntry(
                        number,
                        name,
                        new Date(dateMillis),
                        duration,
                        type
                    );
                    
                    callLogs.add(callEntry);
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return callLogs;
    }
    
    public List<CallLogEntry> getMissedCalls() {
        List<CallLogEntry> missedCalls = new ArrayList<>();
        
        try {
            String[] projection = {
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.TYPE
            };
            
            String selection = CallLog.Calls.TYPE + " = ?";
            String[] selectionArgs = {String.valueOf(CallLog.Calls.MISSED_TYPE)};
            
            Cursor cursor = context.getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                CallLog.Calls.DATE + " DESC"
            );
            
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String number = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER));
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME));
                    long dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DATE));
                    long duration = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION));
                    int type = cursor.getInt(cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE));
                    
                    if (name == null) {
                        name = "Unknown";
                    }
                    
                    CallLogEntry callEntry = new CallLogEntry(
                        number,
                        name,
                        new Date(dateMillis),
                        duration,
                        type
                    );
                    
                    missedCalls.add(callEntry);
                }
                cursor.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return missedCalls;
    }
}