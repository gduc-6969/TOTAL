# EncryptionManager.java Analysis

## Overview
The `EncryptionManager.java` file is a Java class in the `com.example.janitor.managers` package. It handles hybrid AES/RSA operations focused on encrypting and decrypting PNG file headers in place while managing RSA key pairs. The class ensures that private keys can be generated, loaded, and deleted on demand; PNG headers are overwritten with encrypted bytes and restored using the stored AES key metadata.

The file uses two utility classes: `AESUtil` for AES operations and `RSAUtil` for RSA operations. No direct Firebase SDK calls are made in this file; Firebase integration is indirect through key management methods that assume keys are fetched from or stored to Firebase elsewhere (e.g., via `FirebaseManager.java`).

## Line-by-Line Code Explanation

Explanations are grouped by logical sections. Each code block shows the relevant lines with line numbers, followed by detailed explanations.

### Package Declaration and Imports

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:1-17
package com.example.janitor.managers;

import android.util.Log;

import com.example.janitor.utils.AESUtil;
import com.example.janitor.utils.RSAUtil;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
```

- Line 1: Declares the package for the class.
- Line 3: Imports Android's logging utility for debug/error messages.
- Lines 5-6: Imports custom utility classes for AES and RSA operations.
- Lines 8-16: Imports standard Java classes for cryptography (SecretKey, SecretKeySpec) and file I/O (various streams and File).

### Class Declaration and Constants

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:18-21
public class EncryptionManager {
    private static final String TAG = "EncryptionManager";
    private static final String KEY_EXTENSION = ".key";
    private static final int PNG_HEADER_SIZE = 8; // PNG signature: 8 bytes
```

- Line 18: Defines the public class `EncryptionManager`.
- Line 19: Constant for logging tag.
- Line 20: File extension for key files (used in PNG encryption).
- Line 21: Size of PNG file header (8 bytes for the signature).

### Inner Classes

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:22-33
    public static class KeyPairResult {
        public String publicKey;
        public String privateKey;

        public KeyPairResult(String publicKey, String privateKey) {
            this.publicKey = publicKey;
            this.privateKey = privateKey;
        }
    }
```

- Lines 22-33: `KeyPairResult` holds RSA public/private key strings returned by `generateKeyPair()`.

### Key Management Methods

These methods handle RSA key pair generation, loading, deletion, and checking.

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:50-80
    // Generate RSA key pair for encryption/decryption
    public static KeyPairResult generateKeyPair() throws Exception {
        try {
            Log.d(TAG, "Generating new RSA key pair...");
            RSAUtil.KeyPairData keyPair = RSAUtil.generateRSAKeyPair();
            Log.d(TAG, "Key pair generated successfully");
            return new KeyPairResult(keyPair.publicKey, keyPair.privateKey);
        } catch (Exception e) {
            Log.e(TAG, "Error generating key pair: " + e.getMessage());
            throw e;
        }
    }

    // Delete private key from client after storing to Firebase
    public static void deletePrivateKeyFromClient() {
        RSAUtil.deletePrivateKey();
        Log.d(TAG, "Private key deleted from client");
    }

    // Load private key into memory for decryption operations
    public static void loadPrivateKeyFromFirebase(String privateKeyStr) throws Exception {
        RSAUtil.loadPrivateKey(privateKeyStr);
        Log.d(TAG, "Private key loaded into memory");
    }
    
    // Check whether a private key is loaded in memory
    public static boolean isPrivateKeyLoaded() {
        boolean loaded = RSAUtil.isPrivateKeyLoaded();
        Log.d(TAG, "isPrivateKeyLoaded? " + loaded);
        return loaded;
    }
```

- Lines 51-61: `generateKeyPair()`: Generates RSA key pair via `RSAUtil.generateRSAKeyPair()`, wraps in `KeyPairResult`. The private key is intended to be stored in Firebase after this (not done here).
- Lines 64-67: `deletePrivateKeyFromClient()`: Deletes private key from local memory after Firebase storage, enhancing security.
- Lines 70-73: `loadPrivateKeyFromFirebase()`: Loads private key from Firebase (passed as string) into memory for decryption.
- Lines 76-80: `isPrivateKeyLoaded()`: Checks if private key is loaded, useful for conditional operations.

### PNG File Encryption/Decryption Methods

These methods encrypt/decrypt only the PNG header in place, appending the encrypted header and saving the AES key separately.

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:130-197
    // Encrypt PNG file header only
    public static String encryptPngFile(String pngFilePath) throws Exception {
        File pngFile = new File(pngFilePath);
        
        if (!pngFile.exists()) {
            throw new IOException("File not found: " + pngFilePath);
        }
        
        if (!pngFilePath.toLowerCase().endsWith(".png")) {
            throw new IllegalArgumentException("File must be a .png file");
        }
        
        try {
            Log.d(TAG, "Encrypting PNG file header in place: " + pngFilePath);
            
            // Read PNG header (first 8 bytes) + remaining data
            byte[] header = new byte[PNG_HEADER_SIZE];
            FileInputStream fis = new FileInputStream(pngFile);
            int bytesRead = fis.read(header);
            if (bytesRead != PNG_HEADER_SIZE) {
                fis.close();
                throw new IOException("Failed to read PNG header");
            }
            ByteArrayOutputStream remainderStream = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int len;
            while ((len = fis.read(buffer)) != -1) {
                remainderStream.write(buffer, 0, len);
            }
            fis.close();

            Log.d(TAG, "PNG header read successfully");
            
            // Encrypt header using AES
            SecretKey aesKey = AESUtil.generateAESKey();
            byte[] encryptedHeader = AESUtil.encrypt(header, aesKey);
            
            // Encrypt AES key with RSA
            byte[] aesKeyBytes = AESUtil.getKeyBytes(aesKey);
            String encryptedAESKey = RSAUtil.encrypt(aesKeyBytes);
            
            byte[] encryptedHeaderBytes = encryptedHeader;
            byte[] remainderBytes = remainderStream.toByteArray();

            // Write metadata + original content back into the same file
            FileOutputStream fos = new FileOutputStream(pngFilePath, false);
            DataOutputStream dos = new DataOutputStream(fos);
            dos.writeInt(encryptedHeaderBytes.length);
            dos.write(encryptedHeaderBytes);
            dos.write(remainderBytes);
            dos.flush();
            dos.close();

            Log.d(TAG, "PNG file overwritten with encrypted header");
            
            // Save encrypted AES key
            String keyFilePath = pngFilePath + KEY_EXTENSION;
            writeToFile(keyFilePath, encryptedAESKey);
            Log.d(TAG, "Encrypted AES key saved to: " + keyFilePath);
            
            Log.d(TAG, "PNG header encryption completed");
            return pngFilePath;
            
        } catch (Exception e) {
            Log.e(TAG, "Error encrypting PNG file: " + e.getMessage());
            throw e;
        }
    }
```

- Lines 131-197: `encryptPngFile()`: Reads PNG header, encrypts it with AES, overwrites file with encrypted header + original body, saves AES key to `.key` file.

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:135-203
    // Decrypt PNG file (Streamed version)
    public static String decryptPngFile(String pngFilePath) throws Exception {
        File pngFile = new File(pngFilePath);
        String keyFilePath = pngFilePath + KEY_EXTENSION;
        File keyFile = new File(keyFilePath);

        if (!pngFile.exists()) {
            throw new IOException("File not found: " + pngFilePath);
        }

        if (!pngFilePath.toLowerCase().endsWith(".png")) {
            throw new IllegalArgumentException("File must be a .png file");
        }

        if (!keyFile.exists()) {
            throw new IOException("Key file not found: " + keyFilePath);
        }

        try {
            Log.d(TAG, "Decrypting PNG file in place: " + pngFilePath);

            // 1. Read and Decrypt AES Key
            String encryptedAESKeyStr = readTextFile(keyFile);
            byte[] aesKeyBytes = RSAUtil.decrypt(encryptedAESKeyStr);
            SecretKey aesKey = new SecretKeySpec(aesKeyBytes, "AES");

            File tempFile = new File(pngFilePath + ".dec");

            try (DataInputStream dis = new DataInputStream(new FileInputStream(pngFile));
                 FileOutputStream fos = new FileOutputStream(tempFile)) {

                // A. Read Encrypted Header
                int headerLen = dis.readInt();
                byte[] encryptedHeader = new byte[headerLen];
                dis.readFully(encryptedHeader);

                // B. Decrypt Header
                byte[] decryptedHeader = AESUtil.decrypt(encryptedHeader, aesKey);
                fos.write(decryptedHeader);

                // C. Stream the rest
                byte[] buffer = new byte[8192];
                int len;
                while ((len = dis.read(buffer)) != -1) {
                    fos.write(buffer, 0, len);
                }
            }

            // 2. Cleanup
            if (deleteOriginalFile(pngFilePath)) {
                if (tempFile.renameTo(pngFile)) {
                    keyFile.delete(); // Delete the key file after successful decryption
                } else {
                     throw new IOException("Failed to rename temp file to original file");
                }
            } else {
                 throw new IOException("Failed to delete original file");
            }

            Log.d(TAG, "PNG file restored with original header");
            Log.d(TAG, "PNG header decryption completed");

            return pngFilePath;

        } catch (Exception e) {
            Log.e(TAG, "Error decrypting PNG file: " + e.getMessage());
            throw e;
        }
    }
```

- Lines 135-203: `decryptPngFile()`: Reads encrypted AES key from sidecar file, decrypts with RSA, reads encrypted header length and data, decrypts header with AES, streams decrypted header + rest of file to temp file, replaces original using rename and deletes key file.

### Utility Methods

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:262-295
    private static String readTextFile(File file) throws IOException {
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(file);
            byte[] data = new byte[(int) file.length()];
            fis.read(data);
            return new String(data, "UTF-8");
        } finally {
            if (fis != null) {
                try {
                    fis.close();
                } catch (IOException e) {
                    Log.e(TAG, "Error closing file input stream: " + e.getMessage());
                }
            }
        }
    }
    
    private static void writeToFile(String filePath, String content) throws IOException {
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(filePath);
            fos.write(content.getBytes("UTF-8"));
            fos.flush();
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException e) {
                    Log.e(TAG, "Error closing file output stream: " + e.getMessage());
                }
            }
        }
    }
```

- Lines 262-278: `readTextFile()`: Reads entire file as UTF-8 string.
- Lines 280-295: `writeToFile()`: Writes string to file as UTF-8.

```java:android/app/src/main/java/com/example/janitor/managers/EncryptionManager.java:298-316
    public static boolean deleteOriginalFile(String filePath) {
        try {
            File file = new File(filePath);
            if (file.exists()) {
                boolean deleted = file.delete();
                if (deleted) {
                    Log.d(TAG, "Original file deleted: " + filePath);
                } else {
                    Log.w(TAG, "Failed to delete original file: " + filePath);
                }
                return deleted;
            }
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error deleting original file: " + e.getMessage());
            return false;
        }
    }
```

- Lines 298-316: `deleteOriginalFile()`: Deletes a file, logging success/failure.

## Methods Used and Their Definitions

### Methods Defined in This File
- `generateKeyPair()`: Generates RSA key pair.
- `deletePrivateKeyFromClient()`: Deletes private key from local memory.
- `loadPrivateKeyFromFirebase(String)`: Loads private key into memory.
- `isPrivateKeyLoaded()`: Checks if private key is loaded.
- `encryptPngFile(String)`: Encrypts PNG header in place.
- `decryptPngFile(String)`: Decrypts PNG header in place.
- `readTextFile(File)` (private): Reads file as string.
- `writeToFile(String, String)` (private): Writes string to file.
- `deleteOriginalFile(String)`: Deletes a file.

### Methods Called from AESUtil (android/app/src/main/java/com/example/janitor/utils/AESUtil.java)
- `generateAESKey()`: Generates AES secret key.
- `getKeyBytes(SecretKey)`: Gets byte array from AES key.
- `encrypt(byte[], SecretKey)`: Encrypts byte array with AES.
- `decrypt(byte[], SecretKey)`: Decrypts byte array with AES.

### Methods Called from RSAUtil (android/app/src/main/java/com/example/janitor/utils/RSAUtil.java)
- `generateRSAKeyPair()`: Generates RSA key pair.
- `deletePrivateKey()`: Deletes private key from memory.
- `loadPrivateKey(String)`: Loads private key into memory.
- `isPrivateKeyLoaded()`: Checks if private key is loaded.
- `encrypt(byte[])`: Encrypts byte array with RSA public key.
- `decrypt(String)`: Decrypts string with RSA private key.

### Standard Java Methods (from java.* and javax.*)
- Various constructors and methods from `File`, `FileInputStream`, `FileOutputStream`, `DataInputStream`, `DataOutputStream`, `ByteArrayOutputStream`, `SecretKeySpec`, `Log`, etc.

## Firebase Integration Aspects

While no direct Firebase SDK calls are in this file, integration is evident in key management:
- `generateKeyPair()` creates keys; the private key is stored in Firebase (handled elsewhere, e.g., `FirebaseManager.java`).
- `deletePrivateKeyFromClient()` removes the private key locally after Firebase storage for security.
- `loadPrivateKeyFromFirebase(String)` loads the private key from Firebase into memory for decryption.
- `isPrivateKeyLoaded()` ensures the key is available before decryption.

This design separates crypto logic from Firebase operations, relying on external code (likely `FirebaseManager.java`) to handle database interactions for key storage/retrieval.