package com.example.spy4.providers;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.spy4.managers.AppManager;
import com.example.spy4.managers.CallLogManager;
import com.example.spy4.managers.SmsManager;
import com.example.spy4.models.AppInfo;
import com.example.spy4.models.CallLogEntry;
import com.example.spy4.models.SmsMessage;
import java.util.List;

public class DataContentProvider extends ContentProvider {
    private static final String TAG = "DataContentProvider";
    public static final String AUTHORITY = "com.example.spy4.dataprovider";   
    public static final Uri BASE_URI = Uri.parse("content://" + AUTHORITY);   
    public static final String SMS_PATH = "sms";
    public static final String CALL_LOG_PATH = "calllog";
    public static final String APPS_PATH = "apps";    
    public static final Uri SMS_URI = Uri.withAppendedPath(BASE_URI, SMS_PATH);
    public static final Uri CALL_LOG_URI = Uri.withAppendedPath(BASE_URI, CALL_LOG_PATH);
    public static final Uri APPS_URI = Uri.withAppendedPath(BASE_URI, APPS_PATH);  
    private static final int SMS_CODE = 1;
    private static final int SMS_ID_CODE = 2;
    private static final int CALL_LOG_CODE = 3;
    private static final int CALL_LOG_ID_CODE = 4;
    private static final int APPS_CODE = 5;
    private static final int APPS_ID_CODE = 6;
    
    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
    
    static {
        uriMatcher.addURI(AUTHORITY, SMS_PATH, SMS_CODE);
        uriMatcher.addURI(AUTHORITY, SMS_PATH + "/#", SMS_ID_CODE);
        uriMatcher.addURI(AUTHORITY, CALL_LOG_PATH, CALL_LOG_CODE);
        uriMatcher.addURI(AUTHORITY, CALL_LOG_PATH + "/#", CALL_LOG_ID_CODE);
        uriMatcher.addURI(AUTHORITY, APPS_PATH, APPS_CODE);
        uriMatcher.addURI(AUTHORITY, APPS_PATH + "/#", APPS_ID_CODE);
    }
    
    private SmsManager smsManager;
    private CallLogManager callLogManager;
    private AppManager appManager;
    
    @Override
    public boolean onCreate() {
        Log.d(TAG, "ContentProvider created");
        
        if (getContext() != null) {
            smsManager = new SmsManager(getContext());
            callLogManager = new CallLogManager(getContext());
            appManager = new AppManager(getContext());
            return true;
        }
        
        return false;
    }
    
    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, 
                       @Nullable String selection, @Nullable String[] selectionArgs, 
                       @Nullable String sortOrder) {
        
        int match = uriMatcher.match(uri);
        Log.d(TAG, "Query URI: " + uri + ", Match: " + match);
        
        switch (match) {
            case SMS_CODE:
                return getSmsData(projection, selection, selectionArgs, sortOrder);
                
            case CALL_LOG_CODE:
                return getCallLogData(projection, selection, selectionArgs, sortOrder);
                
            case APPS_CODE:
                return getAppsData(projection, selection, selectionArgs, sortOrder);
                
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }
    
    private Cursor getSmsData(String[] projection, String selection, 
                             String[] selectionArgs, String sortOrder) {
        List<SmsMessage> smsList = smsManager.getAllSmsMessages();
        
        String[] columns = {"_id", "address", "body", "date", "type", "thread_id"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        int id = 0;
        for (SmsMessage sms : smsList) {
            cursor.addRow(new Object[]{
                id++,
                sms.getAddress(),
                sms.getBody(),
                sms.getDate().getTime(),
                sms.getType(),
                sms.getThreadId()
            });
        }
        
        return cursor;
    }
    
    private Cursor getCallLogData(String[] projection, String selection, 
                                 String[] selectionArgs, String sortOrder) {
        List<CallLogEntry> callLogs = callLogManager.getAllCallLogs();
        
        String[] columns = {"_id", "number", "name", "date", "duration", "type"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        int id = 0;
        for (CallLogEntry callLog : callLogs) {
            cursor.addRow(new Object[]{
                id++,
                callLog.getNumber(),
                callLog.getName(),
                callLog.getDate().getTime(),
                callLog.getDuration(),
                callLog.getCallType()
            });
        }
        
        return cursor;
    }
    
    private Cursor getAppsData(String[] projection, String selection, 
                              String[] selectionArgs, String sortOrder) {
        List<AppInfo> appsList = appManager.getAllInstalledApps();
        
        String[] columns = {"_id", "package_name", "app_name", "version", 
                           "install_time", "is_system_app"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        int id = 0;
        for (AppInfo app : appsList) {
            cursor.addRow(new Object[]{
                id++,
                app.getPackageName(),
                app.getAppName(),
                app.getVersion(),
                app.getInstallTime(),
                app.isSystemApp() ? 1 : 0
            });
        }
        
        return cursor;
    }
    
    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        int match = uriMatcher.match(uri);
        
        switch (match) {
            case SMS_CODE:
                return "vnd.android.cursor.dir/vnd.spy4.sms";
            case SMS_ID_CODE:
                return "vnd.android.cursor.item/vnd.spy4.sms";
                
            case CALL_LOG_CODE:
                return "vnd.android.cursor.dir/vnd.spy4.calllog";
            case CALL_LOG_ID_CODE:
                return "vnd.android.cursor.item/vnd.spy4.calllog";
                
            case APPS_CODE:
                return "vnd.android.cursor.dir/vnd.spy4.apps";
            case APPS_ID_CODE:
                return "vnd.android.cursor.item/vnd.spy4.apps";
                
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }
    
    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
         throw new UnsupportedOperationException("Insert operation not supported");
    }
    
    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, 
                     @Nullable String[] selectionArgs) {
         throw new UnsupportedOperationException("Delete operation not supported");
    }
    
    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, 
                     @Nullable String selection, @Nullable String[] selectionArgs) {
         throw new UnsupportedOperationException("Update operation not supported");
    }
}