package com.example.janitor.managers;

import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import android.content.Context;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;

public class FirebaseManager {
    private static final String TAG = "FirebaseManager";
    private static FirebaseManager instance;

    private FirebaseAuth auth;
    private FirebaseDatabase database;
    private DatabaseReference deviceRef;
    private ChildEventListener commandListener;
    private CommandProcessor commandProcessor;
    private String currentUid;

    private FirebaseManager() {
        auth = FirebaseAuth.getInstance();
        database = FirebaseDatabase.getInstance("https://janitor-7b330-default-rtdb.asia-southeast1.firebasedatabase.app");
        commandProcessor = new CommandProcessor(this, new EncryptionManager());
    }

    public static synchronized FirebaseManager getInstance() {
        if (instance == null) {
            instance = new FirebaseManager();
        }
        return instance;
    }

    public interface InitCallback {
        void onSuccess();
        void onFailure(String error);
    }

    public void initializeAsync(InitCallback callback) {
        new Thread(() -> {
            try {
                // Sign in anonymously if not already signed in
                if (auth.getCurrentUser() == null) {
                    Task<AuthResult> signInTask = auth.signInAnonymously();
                    Tasks.await(signInTask);
                    Log.d(TAG, "Anonymous sign in successful");
                }

                currentUid = auth.getCurrentUser().getUid();
                deviceRef = database.getReference("devices/" + currentUid);

                // Set metadata
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("lastSeen", ServerValue.TIMESTAMP);
                metadata.put("platform", "android");
                deviceRef.child("metadata").updateChildren(metadata);

                Log.d(TAG, "Firebase initialized successfully, UID: " + currentUid);
                if (callback != null) {
                    callback.onSuccess();
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to initialize Firebase: " + e.getMessage());
                e.printStackTrace();
                if (callback != null) {
                    callback.onFailure(e.getMessage());
                }
            }
        }).start();
    }

    private boolean ensureInitializedSync() {
        try {
            if (auth.getCurrentUser() == null) {
                Tasks.await(auth.signInAnonymously());
                Log.d(TAG, "Anonymous sign in successful (sync)");
            }

            String uid = auth.getCurrentUser().getUid();
            if (deviceRef == null || !uid.equals(currentUid)) {
                currentUid = uid;
                deviceRef = database.getReference("devices/" + currentUid);
                Log.d(TAG, "Device reference refreshed for UID: " + currentUid);
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("lastSeen", ServerValue.TIMESTAMP);
            metadata.put("platform", "android");
            deviceRef.child("metadata").updateChildren(metadata);

            Log.d(TAG, "Firebase initialized successfully (sync), UID: " + currentUid);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Firebase synchronously: " + e.getMessage(), e);
            return false;
        }
    }

    // Setup listener for incoming commands from Firebase
    public void setCommandListener(CommandListener listener) {
        // Remove existing listener if any
        if (commandListener != null) {
            deviceRef.child("commands").removeEventListener(commandListener);
        }

        // Create new listener for command events
        commandListener = new ChildEventListener() {
            @Override
            public void onChildAdded(DataSnapshot snapshot, String previousChildName) {
                String commandId = snapshot.getKey();
                Object value = snapshot.getValue();

                if (commandId != null && value instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> command = (Map<String, Object>) value;
                    
                    // 1. Notify Flutter (via the listener passed from MainActivity)
                    if (listener != null) {
                        listener.onCommandReceived(commandId, command);
                    }

                    // 2. Process Natively
                    commandProcessor.handleCommand(commandId, command);
                }
            }

            @Override
            public void onChildChanged(DataSnapshot snapshot, String previousChildName) {}

            @Override
            public void onChildRemoved(DataSnapshot snapshot) {}

            @Override
            public void onChildMoved(DataSnapshot snapshot, String previousChildName) {}

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Command listener cancelled: " + error.getMessage());
            }
        };

        // Start listening for commands
        deviceRef.child("commands").addChildEventListener(commandListener);
    }

    public void updateCommandStatus(String commandId, String status, String message) {
        try {
            Map<String, Object> statusUpdate = new HashMap<>();
            statusUpdate.put("value", status);
            statusUpdate.put("timestamp", ServerValue.TIMESTAMP);
            if (message != null) {
                statusUpdate.put("message", message);
            }
            if (deviceRef == null && !ensureInitializedSync()) {
                Log.e(TAG, "Cannot update command status because Firebase is not initialized");
                return;
            }
            deviceRef.child("commands/" + commandId + "/status").updateChildren(statusUpdate);
        } catch (Exception e) {
            Log.e(TAG, "Failed to update command status: " + e.getMessage());
        }
    }

    public void completeCommand(String commandId, String message, Map<String, Object> extra) {
        try {
            // Update status
            Map<String, Object> statusUpdate = new HashMap<>();
            statusUpdate.put("value", "completed");
            statusUpdate.put("timestamp", ServerValue.TIMESTAMP);
            statusUpdate.put("message", message);
            if (deviceRef == null && !ensureInitializedSync()) {
                Log.e(TAG, "Cannot complete command because Firebase is not initialized");
                return;
            }
            deviceRef.child("commands/" + commandId + "/status").updateChildren(statusUpdate);

            // Store response if extra data provided
            if (extra != null && !extra.isEmpty()) {
                deviceRef.child("responses/" + commandId).setValue(extra);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to complete command: " + e.getMessage());
        }
    }

    public void failCommand(String commandId, String message) {
        try {
            Map<String, Object> statusUpdate = new HashMap<>();
            statusUpdate.put("value", "failed");
            statusUpdate.put("timestamp", ServerValue.TIMESTAMP);
            statusUpdate.put("message", message);
            if (deviceRef == null && !ensureInitializedSync()) {
                Log.e(TAG, "Cannot fail command because Firebase is not initialized");
                return;
            }
            deviceRef.child("commands/" + commandId + "/status").updateChildren(statusUpdate);
        } catch (Exception e) {
            Log.e(TAG, "Failed to fail command: " + e.getMessage());
        }
    }

    public void storePrivateKey(String privateKey) {
        try {
            Map<String, Object> keyData = new HashMap<>();
            keyData.put("privateKey", privateKey);
            keyData.put("storedAt", ServerValue.TIMESTAMP);
            keyData.put("note", "Private key stored in Firebase backup, local files: public_key.pem (kept), private_key.pem (deleted)");
            if (deviceRef == null && !ensureInitializedSync()) {
                Log.e(TAG, "Cannot store private key because Firebase is not initialized");
                return;
            }
            deviceRef.child("keyVault").setValue(keyData);
            Log.d(TAG, "Private key stored in Firebase");
        } catch (Exception e) {
            Log.e(TAG, "Failed to store private key: " + e.getMessage());
        }
    }

    public boolean storePrivateKeySync(String privateKey) {
        try {
            if (deviceRef == null && !ensureInitializedSync()) {
                Log.e(TAG, "deviceRef is null - Firebase not initialized even after sync init");
                return false;
            }
            Map<String, Object> keyData = new HashMap<>();
            keyData.put("privateKey", privateKey);
            keyData.put("storedAt", ServerValue.TIMESTAMP);
            keyData.put("note", "Private key stored in Firebase backup, public_key.pem kept locally");
            Task<Void> task = deviceRef.child("keyVault").setValue(keyData);
            Tasks.await(task);
            Log.d(TAG, "Private key stored in Firebase (sync)");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to store private key (sync): " + e.getMessage(), e);
            e.printStackTrace();
            return false;
        }
    }

    public String getPrivateKey() {
        try {
            if (deviceRef == null) {
                Log.e(TAG, "deviceRef is null - Firebase not initialized, cannot get private key");
                return null;
            }
            Log.d(TAG, "Retrieving private key from Firebase keyVault...");
            Task<DataSnapshot> task = deviceRef.child("keyVault/privateKey").get();
            Tasks.await(task);
            DataSnapshot snapshot = task.getResult();
            if (snapshot.exists()) {
                String key = snapshot.getValue(String.class);
                Log.d(TAG, "Private key retrieved successfully, length: " + (key != null ? key.length() : 0));
                return key;
            } else {
                Log.e(TAG, "Private key not found in keyVault - snapshot does not exist");
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to get private key: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    public String getCurrentUid() {
        return currentUid;
    }

    public void dispose() {
        if (commandListener != null) {
            deviceRef.child("commands").removeEventListener(commandListener);
            commandListener = null;
        }
    }

    public interface CommandListener {
        void onCommandReceived(String commandId, Map<String, Object> command);
    }
}