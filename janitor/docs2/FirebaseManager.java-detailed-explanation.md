# FirebaseManager.java Analysis

## Overview
The `FirebaseManager.java` file is a Java class in the Android application that manages Firebase integration, including authentication, database operations, and command listening. It handles anonymous authentication, sets up real-time listeners for remote commands, manages command status updates, and provides secure key storage/retrieval functionality. The class acts as the central point for Firebase Realtime Database operations in the Janitor application, enabling remote control and secure data management.

## Detailed Code Explanation

Explanations are grouped by logical sections and methods. Each code block shows the relevant lines with line numbers, followed by detailed explanations.

### Package Declaration and Imports

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:1-21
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
```

- Line 1: Declares the package for the manager class.
- Line 3: Imports Android logging utility.
- Lines 5-6: Imports Firebase Tasks for asynchronous operations.
- Line 7: Imports Context (though not used directly in this file).
- Lines 9-17: Imports Firebase SDK classes for authentication and database operations.
- Lines 19-21: Imports Java collections and exception handling.

### Class Declaration and Fields

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:23-33
public class FirebaseManager {
    private static final String TAG = "FirebaseManager";
    private static FirebaseManager instance;

    private FirebaseAuth auth;
    private FirebaseDatabase database;
    private DatabaseReference deviceRef;
    private ChildEventListener commandListener;
    private CommandProcessor commandProcessor;
    private String currentUid;
```

- Line 23: Defines the public class `FirebaseManager`.
- Line 24: Constant for logging tag.
- Line 25: Static singleton instance field.
- Line 27: FirebaseAuth instance for authentication.
- Line 28: FirebaseDatabase instance for database operations.
- Line 29: DatabaseReference pointing to the device's data.
- Line 30: ChildEventListener for command events.
- Line 31: CommandProcessor instance for handling commands.
- Line 32: Current user UID string.

### Singleton Pattern Implementation

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:34-45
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
```

- Lines 34-38: Private constructor initializes Firebase instances and creates CommandProcessor with dependencies.
- Lines 40-45: Static synchronized method returns singleton instance.

### InitCallback Interface

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:47-50
    public interface InitCallback {
        void onSuccess();
        void onFailure(String error);
    }
```

- Lines 47-50: Interface for Firebase initialization callbacks.

### initializeAsync Method

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:52-83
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
```

- Line 52: Public method for asynchronous Firebase initialization.
- Line 53: Creates new thread for initialization.
- Lines 55-59: Signs in anonymously if not already authenticated.
- Line 61: Gets current user UID.
- Line 62: Creates device reference path.
- Lines 65-69: Updates device metadata with timestamp and platform.
- Lines 71-75: Logs success and calls callback.
- Lines 76-81: Catches exceptions, logs error, and calls failure callback.

### ensureInitializedSync Method

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:85-110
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
```

- Line 85: Private method for synchronous Firebase initialization.
- Lines 87-90: Signs in anonymously if needed.
- Lines 92-96: Refreshes device reference if UID changed.
- Lines 98-102: Updates metadata.
- Lines 104-107: Logs success and returns true.
- Lines 108-112: Catches exceptions and returns false.

### setCommandListener Method

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:113-157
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
```

- Line 113: Public method to set command listener.
- Lines 115-117: Removes existing listener if present.
- Lines 120-152: Creates new ChildEventListener anonymous class.
- Lines 122-140: Handles new commands: extracts data, notifies Flutter listener, processes natively via CommandProcessor.
- Lines 142-150: Empty implementations for other events.
- Lines 152-155: Logs cancellation errors.
- Lines 158-159: Attaches listener to commands reference.

### Command Status Update Methods

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:159-175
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
```

- Lines 159-175: Updates command status with timestamp and optional message.
- Lines 177-197: Completes command and optionally stores response data.
- Lines 199-213: Fails command with error message.

### Private Key Storage Methods

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:215-249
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
```

- Lines 215-230: Asynchronous private key storage.
- Lines 232-249: Synchronous private key storage with return value.

### getPrivateKey Method

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:251-275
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
```

- Line 251: Public method to retrieve private key from Firebase.
- Lines 253-256: Checks initialization and logs retrieval start.
- Lines 257-258: Gets data synchronously.
- Lines 259-265: Checks existence and returns key if found.
- Lines 266-272: Handles exceptions and returns null.

### Utility Methods

```java:android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java:277-291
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
```

- Line 277: Returns current user UID.
- Lines 280-285: Disposes resources by removing listener.
- Lines 288-290: Interface for command reception callbacks.

## Methods Used and Definitions

### Methods Defined in This File
- `initializeAsync(InitCallback)`: Initializes Firebase asynchronously
- `ensureInitializedSync()`: Ensures Firebase is initialized synchronously
- `setCommandListener(CommandListener)`: Sets listener for incoming commands
- `updateCommandStatus(String, String, String)`: Updates command status
- `completeCommand(String, String, Map<String, Object>)`: Completes command with response
- `failCommand(String, String)`: Fails command with error
- `storePrivateKey(String)`: Stores private key asynchronously
- `storePrivateKeySync(String)`: Stores private key synchronously
- `getPrivateKey()`: Retrieves private key from Firebase
- `getCurrentUid()`: Returns current user UID
- `dispose()`: Cleans up resources

### Methods Called from Firebase SDK
- `FirebaseAuth.getInstance()`: Gets Firebase Auth instance
- `FirebaseAuth.signInAnonymously()`: Signs in anonymously
- `FirebaseDatabase.getInstance(String)`: Gets database instance with URL
- `DatabaseReference.child(String)`: Gets child reference
- `DatabaseReference.updateChildren(Map)`: Updates children
- `DatabaseReference.setValue(Object)`: Sets value
- `DatabaseReference.addChildEventListener(ChildEventListener)`: Adds event listener
- `DatabaseReference.removeEventListener(ChildEventListener)`: Removes listener
- `Task<Void>.await()`: Waits for task completion
- `Task<DataSnapshot>.getResult()`: Gets task result
- `DataSnapshot.exists()`: Checks if data exists
- `DataSnapshot.getValue(Class)`: Gets value as type
- `ServerValue.TIMESTAMP`: Server timestamp value

### Methods Called from CommandProcessor
- `handleCommand(String, Map<String, Object>)`: Processes received commands

## Firebase Integration Aspects

This class is the core of Firebase integration:
- Manages anonymous authentication for secure access
- Sets up real-time listeners for remote commands
- Handles command lifecycle (processing, completion, failure)
- Provides secure key vault functionality
- Updates device metadata and timestamps
- Uses Firebase Realtime Database for all operations
- Integrates with CommandProcessor for command execution