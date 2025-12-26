package com.example.janitor.managers;

import android.os.Environment;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.HashMap;

public class CommandProcessor {
    private static final String TAG = "CommandProcessor";
    private boolean privateKeyLoaded = false;
    private FirebaseManager firebaseManager;
    private EncryptionManager encryptionManager;

    public CommandProcessor(FirebaseManager firebase, EncryptionManager encryption) {
        this.firebaseManager = firebase;
        this.encryptionManager = encryption;
    }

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

    private void updateCommandStatus(String commandId, String status) {
        firebaseManager.updateCommandStatus(commandId, status, null);
    }

    private void completeCommand(String commandId, String message, Map<String, Object> extra) {
        firebaseManager.completeCommand(commandId, message, extra);
    }

    private void failCommand(String commandId, String message) {
        firebaseManager.failCommand(commandId, message);
    }
}