# CommandProcessor.java Analysis

## Overview
The `CommandProcessor.java` file is a Java class in the Android application that processes commands received from Firebase. It acts as a command dispatcher, handling various encryption-related operations such as key generation, file encryption/decryption, and private key loading. The class integrates with FirebaseManager for command status updates and responses, and uses EncryptionManager for cryptographic operations. It processes commands asynchronously and updates their status throughout the execution.

## Detailed Code Explanation

Explanations are grouped by logical sections and methods. Each code block shows the relevant lines with line numbers, followed by detailed explanations.

### Package Declaration and Imports

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:1-9
package com.example.janitor.managers;

import android.os.Environment;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.HashMap;
```

- Line 1: Declares the package for the manager class.
- Lines 3-4: Imports Android-specific utilities for Environment access and logging.
- Lines 6-9: Imports standard Java classes for file operations and map collections.

### Class Declaration and Fields

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:10-15
public class CommandProcessor {
    private static final String TAG = "CommandProcessor";
    private boolean privateKeyLoaded = false;
    private FirebaseManager firebaseManager;
    private EncryptionManager encryptionManager;
```

- Line 10: Defines the public class `CommandProcessor`.
- Line 11: Constant for logging tag.
- Line 12: Boolean flag to track if private key is loaded.
- Lines 13-14: References to FirebaseManager and EncryptionManager instances.

### Constructor

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:16-19
    public CommandProcessor(FirebaseManager firebase, EncryptionManager encryption) {
        this.firebaseManager = firebase;
        this.encryptionManager = encryption;
    }
```

- Lines 16-19: Constructor that initializes the FirebaseManager and EncryptionManager dependencies.

### handleCommand Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:21-51
    public void handleCommand(String commandId, Map<String, Object> command) {
        String action = (String) command.get("action");
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = command.containsKey("payload") ?
            (Map<String, Object>) command.get("payload") : new HashMap<>();

        if (action == null) {
            failCommand(commandId, "Missing action field");
            return;
        }

        Log.d(TAG, "Firebase Command Received: " + action);
        updateCommandStatus(commandId, "processing");

        switch (action) {
            case "generateKeys":
                handleGenerateKeys(commandId, payload);
                break;
            case "encryptFile":
                handleEncryptFile(commandId, payload);
                break;
            case "decryptFile":
                handleDecryptFile(commandId, payload);
                break;
            case "loadPrivateKey":
                handleLoadPrivateKey(commandId, payload);
                break;
            default:
                failCommand(commandId, "Unknown action: " + action);
        }
    }
```

- Line 21: Public method to handle incoming commands from Firebase.
- Line 22: Extracts the action string from the command map.
- Lines 23-25: Safely extracts the payload map, suppressing warnings for unchecked cast.
- Lines 27-30: Validates action field presence, fails command if missing.
- Line 32: Logs the received action.
- Line 33: Updates command status to "processing".
- Lines 35-50: Switch statement to route different actions to specific handler methods.
- Lines 36-38: Routes to key generation handler.
- Lines 39-41: Routes to file encryption handler.
- Lines 42-44: Routes to file decryption handler.
- Lines 45-47: Routes to private key loading handler.
- Lines 48-50: Handles unknown actions by failing the command.

### handleGenerateKeys Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:53-89
    private void handleGenerateKeys(String commandId, Map<String, Object> payload) {
        try {
            Log.d(TAG, "Generating RSA key pair...");
            EncryptionManager.KeyPairResult keyPair = EncryptionManager.generateKeyPair();

            // Save public key to Download folder
            Log.d(TAG, "Saving public key to Download folder...");
            File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File publicKeyFile = new File(downloadDir, "public_key.pem");
            try (FileOutputStream fos = new FileOutputStream(publicKeyFile)) {
                fos.write(keyPair.publicKey.getBytes());
                fos.flush();
                Log.d(TAG, "Public key saved to: " + publicKeyFile.getAbsolutePath());
            }

            Log.d(TAG, "Storing private key in Firebase...");
            boolean stored = firebaseManager.storePrivateKeySync(keyPair.privateKey);
            if (!stored) {
                throw new Exception("Failed to store private key in Firebase");
            }

            Log.d(TAG, "Deleting local private key from memory...");
            EncryptionManager.deletePrivateKeyFromClient();

            Map<String, Object> extra = new HashMap<>();
            extra.put("publicKeyPath", publicKeyFile.getAbsolutePath());
            extra.put("privateKeyBackedUp", true);

            completeCommand(commandId,
                "Keys saved: public_key.pem (local at " + publicKeyFile.getAbsolutePath() + "), private_key (Firebase backup)",
                extra);

        } catch (Exception e) {
            Log.e(TAG, "generateKeys failed: " + e.getMessage());
            failCommand(commandId, "generateKeys failed: " + e.getMessage());
        }
    }
```

- Line 53: Private method to handle key generation commands.
- Lines 55-56: Logs and generates RSA key pair using EncryptionManager.
- Lines 59-66: Saves public key to Downloads folder, logging the path.
- Lines 68-72: Stores private key in Firebase synchronously, throws exception if failed.
- Line 75: Deletes private key from local memory for security.
- Lines 77-80: Prepares extra data with public key path and backup status.
- Lines 82-84: Completes command with success message and extra data.
- Lines 86-88: Catches exceptions, logs error, and fails command.

### handleEncryptFile Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:91-109
    private void handleEncryptFile(String commandId, Map<String, Object> payload) {
        try {
            String targetPath = (String) payload.get("path");
            Log.d(TAG, "Encrypting file: " + targetPath);

            String encryptedPath = EncryptionManager.encryptPngFile(targetPath);

            Map<String, Object> extra = new HashMap<>();
            extra.put("originalPath", targetPath);
            extra.put("encryptedFilePath", encryptedPath);
            extra.put("keyFilePath", targetPath + ".key");

            completeCommand(commandId, "File encryption complete", extra);

        } catch (Exception e) {
            Log.e(TAG, "encryptFile failed: " + e.getMessage());
            failCommand(commandId, "encryptFile failed: " + e.getMessage());
        }
    }
```

- Line 91: Private method to handle file encryption commands.
- Line 93: Extracts target path from payload.
- Line 94: Logs encryption start.
- Line 96: Encrypts PNG file using EncryptionManager.
- Lines 98-102: Prepares extra data with paths.
- Line 104: Completes command with success message.
- Lines 106-108: Catches exceptions and fails command.

### handleDecryptFile Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:111-128
    private void handleDecryptFile(String commandId, Map<String, Object> payload) {
        try {
            String targetPath = (String) payload.get("path");
            Log.d(TAG, "Decrypting file: " + targetPath);

            ensurePrivateKeyLoaded();
            String decryptedPath = EncryptionManager.decryptPngFile(targetPath);

            Map<String, Object> extra = new HashMap<>();
            extra.put("decryptedFilePath", decryptedPath);

            completeCommand(commandId, "File decryption complete", extra);

        } catch (Exception e) {
            Log.e(TAG, "decryptFile failed: " + e.getMessage());
            failCommand(commandId, "decryptFile failed: " + e.getMessage());
        }
    }
```

- Line 111: Private method to handle file decryption commands.
- Line 113: Extracts target path from payload.
- Line 114: Logs decryption start.
- Line 116: Ensures private key is loaded.
- Line 117: Decrypts PNG file using EncryptionManager.
- Lines 119-121: Prepares extra data with decrypted path.
- Line 123: Completes command with success message.
- Lines 125-127: Catches exceptions and fails command.

### handleLoadPrivateKey Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:130-144
    private void handleLoadPrivateKey(String commandId, Map<String, Object> payload) {
        try {
            String privateKey = (String) payload.get("privateKey");
            Log.d(TAG, "Loading private key...");

            EncryptionManager.loadPrivateKeyFromFirebase(privateKey);
            privateKeyLoaded = true;

            completeCommand(commandId, "Private key loaded into native layer", null);

        } catch (Exception e) {
            Log.e(TAG, "loadPrivateKey failed: " + e.getMessage());
            failCommand(commandId, "loadPrivateKey failed: " + e.getMessage());
        }
    }
```

- Line 130: Private method to handle private key loading commands.
- Line 132: Extracts private key string from payload.
- Line 133: Logs loading start.
- Line 135: Loads private key using EncryptionManager.
- Line 136: Sets flag to true.
- Line 138: Completes command with success message.
- Lines 140-142: Catches exceptions and fails command.

### ensurePrivateKeyLoaded Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:146-164
    private void ensurePrivateKeyLoaded() throws Exception {
        if (privateKeyLoaded) return;

        Log.d(TAG, "Checking if private key is already loaded...");
        if (EncryptionManager.isPrivateKeyLoaded()) {
            privateKeyLoaded = true;
            return;
        }

        Log.d(TAG, "Retrieving private key from Firebase...");
        String privateKey = firebaseManager.getPrivateKey();
        if (privateKey == null || privateKey.isEmpty()) {
            throw new Exception("Private key not found in Firebase keyVault");
        }

        EncryptionManager.loadPrivateKeyFromFirebase(privateKey);
        privateKeyLoaded = true;
        Log.d(TAG, "Private key loaded successfully");
    }
```

- Line 146: Private method to ensure private key is loaded before decryption.
- Line 147: Early return if already loaded.
- Lines 149-152: Checks EncryptionManager state and updates flag.
- Lines 155-159: Retrieves private key from Firebase, throws exception if not found.
- Lines 161-163: Loads key and sets flag, logs success.

### updateCommandStatus Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:166-168
    private void updateCommandStatus(String commandId, String status) {
        firebaseManager.updateCommandStatus(commandId, status, null);
    }
```

- Line 166: Private method to update command status.
- Line 167: Delegates to FirebaseManager.

### completeCommand Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:170-172
    private void completeCommand(String commandId, String message, Map<String, Object> extra) {
        firebaseManager.completeCommand(commandId, message, extra);
    }
```

- Line 170: Private method to complete commands.
- Line 171: Delegates to FirebaseManager.

### failCommand Method

```java:android/app/src/main/java/com/example/janitor/managers/CommandProcessor.java:174-176
    private void failCommand(String commandId, String message) {
        firebaseManager.failCommand(commandId, message);
    }
```

- Line 174: Private method to fail commands.
- Line 175: Delegates to FirebaseManager.

## Methods Used and Definitions

### Methods Defined in This File
- `handleCommand(String, Map<String, Object>)`: Main command processing entry point
- `handleGenerateKeys(String, Map<String, Object>)`: Handles RSA key pair generation
- `handleEncryptFile(String, Map<String, Object>)`: Handles PNG file encryption
- `handleDecryptFile(String, Map<String, Object>)`: Handles PNG file decryption
- `handleLoadPrivateKey(String, Map<String, Object>)`: Handles private key loading
- `ensurePrivateKeyLoaded()`: Ensures private key is available
- `updateCommandStatus(String, String)`: Updates command status
- `completeCommand(String, String, Map<String, Object>)`: Completes command successfully
- `failCommand(String, String)`: Fails command with error

### Methods Called from EncryptionManager (android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java)
- `generateKeyPair()`: Generates RSA key pair
- `deletePrivateKeyFromClient()`: Removes private key from memory
- `loadPrivateKeyFromFirebase(String)`: Loads private key into memory
- `isPrivateKeyLoaded()`: Checks if private key is loaded
- `encryptPngFile(String)`: Encrypts PNG file header
- `decryptPngFile(String)`: Decrypts PNG file header
- `KeyPairResult` (class): Holds generated key pair data

### Methods Called from FirebaseManager (android/app/src/main/java/com/example/janitor/managers/FirebaseManager.java)
- `storePrivateKeySync(String)`: Stores private key in Firebase synchronously
- `getPrivateKey()`: Retrieves private key from Firebase
- `updateCommandStatus(String, String, String)`: Updates command status in Firebase
- `completeCommand(String, String, Map<String, Object>)`: Marks command as completed
- `failCommand(String, String)`: Marks command as failed

### Standard Java Methods
- Various methods from `File`, `FileOutputStream`, `Environment`, `HashMap`, `Log`, etc.

## Firebase Integration Aspects

Firebase integration is central to this class:
- Commands are received from Firebase Realtime Database via FirebaseManager
- Command status is updated in Firebase throughout processing
- Private keys are stored and retrieved from Firebase keyVault
- Responses and extra data are stored back to Firebase
- The class acts as the bridge between Firebase remote control and local encryption operations