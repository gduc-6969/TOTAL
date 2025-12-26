package com.example.spy4.providers;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.spy4.managers.CallLogManager;
import com.example.spy4.managers.SmsManager;
import com.example.spy4.models.CallLogEntry;
import com.example.spy4.models.SmsMessage;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/**
 * ContentProvider for exporting data directly to computer
 * Generates files on-demand when queried
 */
public class ExportFileProvider extends ContentProvider {
    private static final String TAG = "ExportFileProvider";
    
    public static final String AUTHORITY = "com.example.spy4.exportfileprovider";
    public static final Uri BASE_URI = Uri.parse("content://" + AUTHORITY);
    
    private static final String SMS_PATH = "sms";
    private static final String CALLLOG_PATH = "calllog";
    private static final String RECORDINGS_PATH = "recordings";
    private static final String LIST_PATH = "list";
    
    private static final int SMS_CODE = 1;
    private static final int CALLLOG_CODE = 2;
    private static final int RECORDINGS_CODE = 3;
    private static final int LIST_CODE = 4;
    
    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
    
    static {
        uriMatcher.addURI(AUTHORITY, SMS_PATH, SMS_CODE);
        uriMatcher.addURI(AUTHORITY, CALLLOG_PATH, CALLLOG_CODE);
        uriMatcher.addURI(AUTHORITY, RECORDINGS_PATH, RECORDINGS_CODE);
        uriMatcher.addURI(AUTHORITY, RECORDINGS_PATH + "/*", RECORDINGS_CODE);
        uriMatcher.addURI(AUTHORITY, LIST_PATH, LIST_CODE);
    }
    
    private SmsManager smsManager;
    private CallLogManager callLogManager;
    
    @Override
    public boolean onCreate() {
        Log.d(TAG, "ExportFileProvider created");
        if (getContext() != null) {
            smsManager = new SmsManager(getContext());
            callLogManager = new CallLogManager(getContext());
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
        
        switch (match) {
            case LIST_CODE:
                return getAvailableExports();
            case SMS_CODE:
                return getSmsFileInfo();
            case CALLLOG_CODE:
                return getCallLogFileInfo();
            case RECORDINGS_CODE:
                return getRecordingsFileInfo();
            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }
    
    /**
     * List all available exports
     */
    private Cursor getAvailableExports() {
        String[] columns = {"_id", "export_type", "file_name", "mime_type", "description"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
        String timestamp = dateFormat.format(new java.util.Date());
        
        cursor.addRow(new Object[]{
            1,
            "sms",
            "sms_export_" + timestamp + ".json",
            "application/json",
            "SMS messages export"
        });
        
        cursor.addRow(new Object[]{
            2,
            "calllog",
            "calllogs_export_" + timestamp + ".json",
            "application/json",
            "Call logs export"
        });
        
        cursor.addRow(new Object[]{
            3,
            "recordings",
            "recordings",
            "audio/mpeg",
            "Call recordings"
        });
        
        return cursor;
    }
    
    private Cursor getSmsFileInfo() {
        String[] columns = {"file_name", "mime_type", "size"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
        String timestamp = dateFormat.format(new java.util.Date());
        String filename = "sms_export_" + timestamp + ".json";
        
        cursor.addRow(new Object[]{
            filename,
            "application/json",
            -1 // Size unknown until generated
        });
        
        return cursor;
    }
    
    private Cursor getCallLogFileInfo() {
        String[] columns = {"file_name", "mime_type", "size"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
        String timestamp = dateFormat.format(new java.util.Date());
        String filename = "calllogs_export_" + timestamp + ".json";
        
        cursor.addRow(new Object[]{
            filename,
            "application/json",
            -1
        });
        
        return cursor;
    }
    
    private Cursor getRecordingsFileInfo() {
        String[] columns = {"file_name", "file_path", "mime_type", "size"};
        MatrixCursor cursor = new MatrixCursor(columns);
        
        File recordingsDir = new File(getContext().getExternalFilesDir(null), "CallRecordings");
        
        if (recordingsDir.exists() && recordingsDir.isDirectory()) {
            File[] files = recordingsDir.listFiles((dir, name) -> 
                name.endsWith(".m4a") || name.endsWith(".mp3"));
            
            if (files != null) {
                for (File file : files) {
                    cursor.addRow(new Object[]{
                        file.getName(),
                        file.getAbsolutePath(),
                        "audio/mpeg",
                        file.length()
                    });
                }
            }
        }
        
        return cursor;
    }
    
    @Nullable
    @Override
    public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode) 
            throws FileNotFoundException {
        
        int match = uriMatcher.match(uri);
        
        try {
            File tempFile;
            
            switch (match) {
                case SMS_CODE:
                    tempFile = generateSmsJson();
                    break;
                    
                case CALLLOG_CODE:
                    tempFile = generateCallLogJson();
                    break;
                    
                case RECORDINGS_CODE:
                    String fileName = uri.getLastPathSegment();
                    tempFile = getRecordingFile(fileName);
                    break;
                    
                default:
                    throw new FileNotFoundException("Unknown URI: " + uri);
            }
            
            if (tempFile == null || !tempFile.exists()) {
                throw new FileNotFoundException("Failed to generate file");
            }
            
            return ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY);
            
        } catch (Exception e) {
            Log.e(TAG, "Error opening file", e);
            throw new FileNotFoundException("Error: " + e.getMessage());
        }
    }
    
    /**
     * Generate SMS JSON file on-demand
     */
    private File generateSmsJson() throws Exception {
        List<SmsMessage> smsList = smsManager.getAllSmsMessages();
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
        SimpleDateFormat smsDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        String timestamp = dateFormat.format(new java.util.Date());
        String filename = "sms_export_" + timestamp + ".json";
        
        // Create temp file
        File cacheDir = getContext().getCacheDir();
        File tempFile = new File(cacheDir, filename);
        
        // Convert SMS to JSON
        JSONArray jsonArray = new JSONArray();
        for (SmsMessage sms : smsList) {
            JSONObject smsJson = new JSONObject();
            smsJson.put("address", sms.getAddress());
            smsJson.put("body", sms.getBody());
            smsJson.put("date", sms.getDate() != null ? smsDateFormat.format(sms.getDate()) : "");
            smsJson.put("type", sms.getType());
            smsJson.put("typeString", getSmsTypeString(sms.getType()));
            smsJson.put("threadId", sms.getThreadId());
            jsonArray.put(smsJson);
        }
        
        // Write to file
        FileOutputStream fos = new FileOutputStream(tempFile);
        fos.write(jsonArray.toString(2).getBytes());
        fos.close();
        
        Log.d(TAG, "Generated SMS JSON: " + tempFile.getAbsolutePath());
        return tempFile;
    }
    
    /**
     * Generate Call Log JSON file on-demand
     */
    private File generateCallLogJson() throws Exception {
        List<CallLogEntry> callLogs = callLogManager.getAllCallLogs();
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
        SimpleDateFormat callLogDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        String timestamp = dateFormat.format(new java.util.Date());
        String filename = "calllogs_export_" + timestamp + ".json";
        
        // Create temp file
        File cacheDir = getContext().getCacheDir();
        File tempFile = new File(cacheDir, filename);
        
        // Convert call logs to JSON
        JSONArray jsonArray = new JSONArray();
        for (CallLogEntry callLog : callLogs) {
            JSONObject callLogJson = new JSONObject();
            callLogJson.put("number", callLog.getNumber());
            callLogJson.put("name", callLog.getName());
            callLogJson.put("date", callLog.getDate() != null ? callLogDateFormat.format(callLog.getDate()) : "");
            callLogJson.put("duration", callLog.getDuration());
            callLogJson.put("durationFormatted", formatDuration(callLog.getDuration()));
            callLogJson.put("type", callLog.getCallType());
            callLogJson.put("typeString", callLog.getCallTypeString());
            jsonArray.put(callLogJson);
        }
        
        // Write to file
        FileOutputStream fos = new FileOutputStream(tempFile);
        fos.write(jsonArray.toString(2).getBytes());
        fos.close();
        
        Log.d(TAG, "Generated Call Log JSON: " + tempFile.getAbsolutePath());
        return tempFile;
    }
    
    /**
     * Get recording file from CallRecordings directory
     */
    private File getRecordingFile(String fileName) throws FileNotFoundException {
        File recordingsDir = new File(getContext().getExternalFilesDir(null), "CallRecordings");
        File file = new File(recordingsDir, fileName);
        
        if (!file.exists()) {
            throw new FileNotFoundException("Recording not found: " + fileName);
        }
        
        return file;
    }
    
    /**
     * Helper method to convert SMS type to string
     */
    private String getSmsTypeString(int type) {
        switch (type) {
            case 1: return "Inbox";
            case 2: return "Sent";
            case 3: return "Draft";
            case 4: return "Outbox";
            case 5: return "Failed";
            case 6: return "Queued";
            default: return "Unknown";
        }
    }
    
    /**
     * Helper method to format duration
     */
    private String formatDuration(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        
        if (hours > 0) {
            return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, secs);
        } else {
            return String.format(Locale.getDefault(), "%02d:%02d", minutes, secs);
        }
    }
    
    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        int match = uriMatcher.match(uri);
        
        switch (match) {
            case SMS_CODE:
            case CALLLOG_CODE:
                return "application/json";
            case RECORDINGS_CODE:
                return "audio/mpeg";
            case LIST_CODE:
                return "vnd.android.cursor.dir/vnd.spy4.export";
            default:
                return null;
        }
    }
    
    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        throw new UnsupportedOperationException("Insert not supported");
    }
    
    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection,
                     @Nullable String[] selectionArgs) {
        throw new UnsupportedOperationException("Delete not supported");
    }
    
    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values,
                     @Nullable String selection, @Nullable String[] selectionArgs) {
        throw new UnsupportedOperationException("Update not supported");
    }
}
