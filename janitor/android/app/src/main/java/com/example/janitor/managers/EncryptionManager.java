package com.example.janitor.managers;

import android.util.Log;

import com.example.janitor.utils.AESUtil;
import com.example.janitor.utils.RSAUtil;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

public class EncryptionManager {
    private static final String TAG = "EncryptionManager";
    private static final String KEY_EXTENSION = ".key";
    private static final int PNG_HEADER_SIZE = 8; // PNG signature: 8 bytes

    public static class KeyPairResult {
        public String publicKey;
        public String privateKey;

        public KeyPairResult(String publicKey, String privateKey) {
            this.publicKey = publicKey;
            this.privateKey = privateKey;
        }
    }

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
 
    // Encrypt PNG file header only (in-place, whole-file buffering)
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
            
            // 1. Generate AES key
            SecretKey aesKey = AESUtil.generateAESKey();
            byte[] aesKeyBytes = AESUtil.getKeyBytes(aesKey);

            // 2. Encrypt AES key with RSA Public Key
            String encryptedAESKey = RSAUtil.encrypt(aesKeyBytes);

            // 3. Save encrypted AES key to sidecar file
            String keyFilePath = pngFilePath + KEY_EXTENSION;
            writeToFile(keyFilePath, encryptedAESKey);
            Log.d(TAG, "Encrypted AES key saved to: " + keyFilePath);

            byte[] originalBytes = readFileBytes(pngFile);
            if (originalBytes.length < PNG_HEADER_SIZE) {
                throw new IOException("Invalid PNG file: header too small");
            }

            byte[] header = new byte[PNG_HEADER_SIZE];
            System.arraycopy(originalBytes, 0, header, 0, PNG_HEADER_SIZE);
            byte[] encryptedHeaderBytes = AESUtil.encrypt(header, aesKey);

            ByteArrayOutputStream baos = new ByteArrayOutputStream(originalBytes.length + encryptedHeaderBytes.length);
            try (DataOutputStream dos = new DataOutputStream(baos)) {
                dos.writeInt(encryptedHeaderBytes.length);
                dos.write(encryptedHeaderBytes);
                dos.write(originalBytes, PNG_HEADER_SIZE, originalBytes.length - PNG_HEADER_SIZE);
                dos.flush();
            }

            try (FileOutputStream fos = new FileOutputStream(pngFile)) {
                fos.write(baos.toByteArray());
                fos.flush();
            }

            Log.d(TAG, "PNG header encryption completed");
            return pngFilePath;
            
        } catch (Exception e) {
            Log.e(TAG, "Error encrypting PNG file: " + e.getMessage());
            throw e;
        }
    }
    
    // Decrypt PNG file (in-place, whole-file buffering)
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

            byte[] encryptedBytes = readFileBytes(pngFile);
            byte[] decryptedHeader;
            int payloadOffset;

            try (DataInputStream dis = new DataInputStream(new ByteArrayInputStream(encryptedBytes))) {
                int headerLen = dis.readInt();
                if (headerLen <= 0 || headerLen > encryptedBytes.length - Integer.BYTES) {
                    throw new IOException("Invalid encrypted header length: " + headerLen);
                }
                byte[] encryptedHeader = new byte[headerLen];
                dis.readFully(encryptedHeader);
                decryptedHeader = AESUtil.decrypt(encryptedHeader, aesKey);
                if (decryptedHeader.length != PNG_HEADER_SIZE) {
                    throw new IOException("Decrypted header has unexpected length: " + decryptedHeader.length);
                }
                payloadOffset = Integer.BYTES + headerLen;
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream(encryptedBytes.length);
            baos.write(decryptedHeader);
            if (payloadOffset < encryptedBytes.length) {
                baos.write(encryptedBytes, payloadOffset, encryptedBytes.length - payloadOffset);
            }

            try (FileOutputStream fos = new FileOutputStream(pngFile)) {
                fos.write(baos.toByteArray());
                fos.flush();
            }

            if (!keyFile.delete()) {
                Log.w(TAG, "Failed to delete key file: " + keyFilePath);
            }
            
            Log.d(TAG, "PNG file restored with original header");
            Log.d(TAG, "PNG header decryption completed");
            
            return pngFilePath;
            
        } catch (Exception e) {
            Log.e(TAG, "Error decrypting PNG file: " + e.getMessage());
            throw e;
        }
    }
    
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

    private static byte[] readFileBytes(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = fis.read(buffer)) != -1) {
                baos.write(buffer, 0, len);
            }
            return baos.toByteArray();
        }
    }

    
}
