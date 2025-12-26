# RSAUtil.java Analysis

## Overview
`RSAUtil.java` is a utility class in the Android application that provides RSA encryption and decryption functionality. It handles key pair generation, key loading from Base64-encoded strings, and cryptographic operations. The class integrates with Firebase by allowing private keys to be loaded from Firebase for decryption operations, enabling secure communication and data handling.

## Imports and Constants
```java
package com.example.janitor.utils;

import android.util.Base64;
import android.util.Log;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.security.KeyFactory;

import javax.crypto.Cipher;
```
- **Package declaration**: Places the class in the `com.example.janitor.utils` package.
- **Android imports**: [`Base64`](android/util/Base64.html) for encoding/decoding binary data to/from Base64 strings; [`Log`](android/util/Log.html) for logging debug and error messages.
- **Java security imports**: Classes from `java.security` package for RSA key management and cryptographic operations.
  - [`KeyPair`](https://docs.oracle.com/javase/8/docs/api/java/security/KeyPair.html): Holds public and private key pairs.
  - [`KeyPairGenerator`](https://docs.oracle.com/javase/8/docs/api/java/security/KeyPairGenerator.html): Generates RSA key pairs.
  - [`PrivateKey`](https://docs.oracle.com/javase/8/docs/api/java/security/PrivateKey.html) and [`PublicKey`](https://docs.oracle.com/javase/8/docs/api/java/security/PublicKey.html): Interfaces for asymmetric keys.
  - [`PKCS8EncodedKeySpec`](https://docs.oracle.com/javase/8/docs/api/java/security/spec/PKCS8EncodedKeySpec.html) and [`X509EncodedKeySpec`](https://docs.oracle.com/javase/8/docs/api/java/security/spec/X509EncodedKeySpec.html): Specifications for encoding private and public keys.
  - [`KeyFactory`](https://docs.oracle.com/javase/8/docs/api/java/security/KeyFactory.html): Generates keys from specifications.
- **Crypto import**: [`Cipher`](https://docs.oracle.com/javase/8/docs/api/javax/crypto/Cipher.html) for encryption and decryption operations.

```java
public class RSAUtil {
    private static final String TAG = "RSAUtil";
    private static final String RSA_ALGORITHM = "RSA";
    private static final String RSA_TRANSFORMATION = "RSA/ECB/PKCS1Padding";
    private static final int RSA_KEY_SIZE = 2048;
```
- **Class declaration**: Public class `RSAUtil` for RSA utilities.
- **Constants**:
  - `TAG`: Logging tag for Android Log class.
  - `RSA_ALGORITHM`: Specifies RSA algorithm.
  - `RSA_TRANSFORMATION`: Transformation string for Cipher, using RSA with ECB mode and PKCS1 padding.
  - `RSA_KEY_SIZE`: 2048-bit key size for security.

## Static Fields
```java
    // Store keys in memory (will be cleared after use)
    private static PublicKey currentPublicKey = null;
    private static PrivateKey currentPrivateKey = null;
```
- **Instance fields**: Static fields to hold current public and private keys in memory. Keys are managed in-memory and can be cleared for security.

## Inner Class: KeyPairData
```java
    public static class KeyPairData {
        public String publicKey;
        public String privateKey;

        public KeyPairData(String publicKey, String privateKey) {
            this.publicKey = publicKey;
            this.privateKey = privateKey;
        }
    }
```
- **Inner class**: Holds Base64-encoded public and private key strings. Constructor initializes both fields.

## Methods

### generateRSAKeyPair()
```java
    // Generate RSA key pair and return both keys as Base64 strings
    public static KeyPairData generateRSAKeyPair() throws Exception {
        try {
            Log.d(TAG, "Generating RSA key pair in memory...");
            
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance(RSA_ALGORITHM);
            keyPairGenerator.initialize(RSA_KEY_SIZE);
            KeyPair keyPair = keyPairGenerator.generateKeyPair();
            
            currentPublicKey = keyPair.getPublic();
            currentPrivateKey = keyPair.getPrivate();
            
            String publicKeyStr = Base64.encodeToString(currentPublicKey.getEncoded(), Base64.DEFAULT);
            String privateKeyStr = Base64.encodeToString(currentPrivateKey.getEncoded(), Base64.DEFAULT);
            
            Log.d(TAG, "RSA key pair generated successfully");
            return new KeyPairData(publicKeyStr, privateKeyStr);
        } catch (Exception e) {
            Log.e(TAG, "Error generating RSA key pair: " + e.getMessage());
            throw e;
        }
    }
```
- **Purpose**: Generates a new RSA key pair, stores keys in memory, and returns Base64-encoded strings.
- **Steps**:
  - Logs start of generation.
  - Creates KeyPairGenerator instance for RSA.
  - Initializes with 2048-bit size.
  - Generates KeyPair.
  - Extracts and stores public/private keys.
  - Encodes keys to Base64 strings using Android Base64.
  - Logs success and returns KeyPairData.
- **Exception handling**: Catches and re-throws exceptions, logging errors.

### deletePrivateKey()
```java
    // Delete private key from memory
    public static void deletePrivateKey() {
        currentPrivateKey = null;
        Log.d(TAG, "Private key deleted from memory");
    }
```
- **Purpose**: Clears the private key from memory for security.
- **Action**: Sets `currentPrivateKey` to null and logs the action.

### isPrivateKeyLoaded()
```java
    public static boolean isPrivateKeyLoaded() {
        return currentPrivateKey != null;
    }
```
- **Purpose**: Checks if a private key is currently loaded in memory.
- **Return**: Boolean indicating presence of private key.

### loadPrivateKey(String)
```java
    // Load private key from Base64 string (for decryption from Firebase)
    public static void loadPrivateKey(String privateKeyStr) throws Exception {
        try {
            byte[] keyBytes = Base64.decode(privateKeyStr, Base64.DEFAULT);
            PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance(RSA_ALGORITHM);
            currentPrivateKey = keyFactory.generatePrivate(keySpec);
            Log.d(TAG, "Private key loaded from string");
        } catch (Exception e) {
            Log.e(TAG, "Error loading private key: " + e.getMessage());
            throw e;
        }
    }
```
- **Purpose**: Loads private key from Base64 string into memory, typically from Firebase storage.
- **Firebase integration**: Comment indicates this is for loading keys retrieved from Firebase for decryption.
- **Steps**:
  - Decodes Base64 string to bytes.
  - Creates PKCS8 key specification.
  - Uses KeyFactory to generate PrivateKey.
  - Stores in memory and logs success.
- **Exception handling**: Catches and logs errors.

### loadPublicKey(String)
```java
    // Load public key from Base64 string
    public static void loadPublicKey(String publicKeyStr) throws Exception {
        try {
            byte[] keyBytes = Base64.decode(publicKeyStr, Base64.DEFAULT);
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance(RSA_ALGORITHM);
            currentPublicKey = keyFactory.generatePublic(keySpec);
            Log.d(TAG, "Public key loaded from string");
        } catch (Exception e) {
            Log.e(TAG, "Error loading public key: " + e.getMessage());
            throw e;
        }
    }
```
- **Purpose**: Loads public key from Base64 string into memory.
- **Steps**: Similar to loadPrivateKey, but uses X509 specification for public key.
- **Exception handling**: Catches and logs errors.

### encrypt(byte[])
```java
    public static String encrypt(byte[] data) throws Exception {
        try {
            if (currentPublicKey == null) {
                throw new Exception("Public key not available. Generate or load key first.");
            }
            
            Log.d(TAG, "Starting RSA encryption...");
            Cipher cipher = Cipher.getInstance(RSA_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, currentPublicKey);
            
            byte[] encryptedBytes = cipher.doFinal(data);
            String encryptedData = Base64.encodeToString(encryptedBytes, Base64.DEFAULT);
            
            Log.d(TAG, "RSA encryption completed");
            return encryptedData;
        } catch (Exception e) {
            Log.e(TAG, "Error during RSA encryption: " + e.getMessage());
            throw e;
        }
    }
```
- **Purpose**: Encrypts byte data using RSA with the current public key.
- **Steps**:
  - Checks if public key is available.
  - Logs start of encryption.
  - Creates and initializes Cipher for encryption.
  - Performs encryption and encodes result to Base64 string.
  - Logs completion and returns encrypted string.
- **Exception handling**: Throws exception if no key, logs errors.

### decrypt(String)
```java
    public static byte[] decrypt(String encryptedData) throws Exception {
        try {
            if (currentPrivateKey == null) {
                throw new Exception("Private key not available. Load key from Firebase first.");
            }
            
            Log.d(TAG, "Starting RSA decryption...");
            Cipher cipher = Cipher.getInstance(RSA_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, currentPrivateKey);
            
            byte[] encryptedBytes = Base64.decode(encryptedData, Base64.DEFAULT);
            byte[] decryptedBytes = cipher.doFinal(encryptedBytes);
            
            Log.d(TAG, "RSA decryption completed");
            return decryptedBytes;
        } catch (Exception e) {
            Log.e(TAG, "Error during RSA decryption: " + e.getMessage());
        }
    }
```
- **Purpose**: Decrypts Base64-encoded encrypted data using RSA with the current private key.
- **Firebase integration**: Comment suggests loading private key from Firebase before decryption.
- **Steps**:
  - Checks if private key is available.
  - Logs start of decryption.
  - Creates and initializes Cipher for decryption.
  - Decodes Base64 and performs decryption.
  - Logs completion and returns decrypted bytes.
- **Exception handling**: Throws exception if no key, logs errors.

## Firebase Integration Aspects
While `RSAUtil.java` does not directly import or use Firebase SDK classes, it is designed to integrate with Firebase for secure key management:
- Private keys are loaded from Base64 strings, which can be retrieved from Firebase Realtime Database or Firestore.
- The `loadPrivateKey` method is specifically noted for "decryption from Firebase," indicating that encrypted data and keys are managed through Firebase services.
- Public keys can be shared or stored via Firebase for encryption on the sender side.
- This setup allows for secure remote control and data transmission in the Janitor application, where keys are distributed through Firebase for asymmetric encryption workflows.