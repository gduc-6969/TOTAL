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

public class RSAUtil {
    private static final String TAG = "RSAUtil";
    private static final String RSA_ALGORITHM = "RSA";
    private static final String RSA_TRANSFORMATION = "RSA/ECB/PKCS1Padding";
    private static final int RSA_KEY_SIZE = 2048;

    // Store keys in memory (will be cleared after use)
    private static PublicKey currentPublicKey = null;
    private static PrivateKey currentPrivateKey = null;

    public static class KeyPairData {
        public String publicKey;
        public String privateKey;

        public KeyPairData(String publicKey, String privateKey) {
            this.publicKey = publicKey;
            this.privateKey = privateKey;
        }
    }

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

    // Delete private key from memory
    public static void deletePrivateKey() {
        currentPrivateKey = null;
        Log.d(TAG, "Private key deleted from memory");
    }

    public static boolean isPrivateKeyLoaded() {
        return currentPrivateKey != null;
    }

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
            throw e;
        }
    }
}
