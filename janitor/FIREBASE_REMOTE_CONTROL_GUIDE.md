# Firebase Remote Control Guide

## Setup Instructions

### 1. Firebase Database Structure

Your Firebase Realtime Database should have this structure:

```
devices/
  └── {USER_ID}/
      ├── metadata/
      │   ├── lastSeen: timestamp
      │   └── platform: "android"
      ├── commands/
      │   └── {COMMAND_ID}/
      │       ├── action: "string"
      │       ├── payload: {...}
      │       └── status/
      │           ├── value: "pending|processing|completed|failed"
      │           ├── timestamp: timestamp
      │           └── message: "string"
      ├── responses/
      │   └── {COMMAND_ID}/
      │       └── {...response data...}
      ├── state/
      │   ├── maintenanceMode: boolean
      │   └── refreshTrigger: {...}
      └── keyVault/
          ├── privateKeyHandle: "string"
          └── storedAt: timestamp
```

### 2. Firebase Database Rules

Set these security rules in Firebase Console:

```json
{
  "rules": {
    "devices": {
      "$uid": {
        ".read": "auth != null && auth.uid == $uid",
        ".write": "auth != null && auth.uid == $uid",
        "commands": {
          ".read": "auth != null",
          ".write": "auth != null"
        },
        "responses": {
          ".read": "auth != null",
          ".write": "auth != null && auth.uid == $uid"
        },
        "state": {
          ".read": "auth != null",
          ".write": "auth != null"
        }
      }
    }
  }
}
```

**⚠️ IMPORTANT:** Your app uses **anonymous authentication**, so make sure Firebase Authentication anonymous sign-in is enabled!

---

## How to Send Commands from Firebase Console

### Step 1: Get Your User ID

1. Run your app and check the logs for: `Signed in as: {USER_ID}`
2. Or check Firebase Authentication console for the anonymous user ID

### Step 2: Send Commands

Go to Firebase Console → Realtime Database and navigate to:
```
devices/{YOUR_USER_ID}/commands/
```

Click the **+** button to add a new child with a unique ID (e.g., `cmd001`, `cmd002`, etc.)

---

## Available Commands

### 1. ✅ Show Toast Message

```json
{
  "action": "showToast",
  "payload": {
    "message": "Hello from Firebase!"
  }
}
```

**Result:** Displays a toast message and logs it to console

---

### 2. 🔧 Set Maintenance Mode

**Enable maintenance mode:**
```json
{
  "action": "setMaintenanceMode",
  "payload": {
    "enabled": true
  }
}
```

**Disable maintenance mode:**
```json
{
  "action": "setMaintenanceMode",
  "payload": {
    "enabled": false
  }
}
```

**Result:** Updates the UI to show/hide maintenance banner and disables/enables encryption features

---

### 3. 🔄 Refresh UI

```json
{
  "action": "refreshUI",
  "payload": {}
}
```

**Result:** Refreshes the file explorer UI and shows a snackbar notification

---

### 4. 📱 Get Device Info

```json
{
  "action": "getDeviceInfo",
  "payload": {}
}
```

**Result:** Returns device information in `responses/{commandId}`:
```json
{
  "platform": "android",
  "timestamp": 1234567890,
  "initialized": true,
  "completedAt": 1234567890
}
```

---

### 5. ⚡ Execute Custom Action

```json
{
  "action": "executeCustom",
  "payload": {
    "customAction": "clearCache",
    "params": {
      "deep": true,
      "includeImages": false
    }
  }
}
```

**Result:** Executes custom logic based on the action name

---

### 6. 🔐 Generate Encryption Keys

```json
{
  "action": "generateKeys",
  "payload": {}
}
```

**Result:** Generates RSA key pair in Android KeyStore and updates `keyVault`

---

### 7. 🔒 Encrypt Message

```json
{
  "action": "encrypt",
  "payload": {
    "plaintext": "Secret message to encrypt"
  }
}
```

**Result:** Returns encrypted data in `responses/{commandId}`:
```json
{
  "ciphertext": "base64_encoded_encrypted_data",
  "encryptedAESKey": "base64_encoded_encrypted_aes_key",
  "completedAt": 1234567890
}
```

---

### 8. 🔓 Decrypt Message

```json
{
  "action": "decrypt",
  "payload": {
    "encryptedMessage": "base64_encrypted_data",
    "encryptedAESKey": "base64_encrypted_key"
  }
}
```

**Result:** Returns decrypted plaintext in `responses/{commandId}`:
```json
{
  "plaintext": "Decrypted message",
  "completedAt": 1234567890
}
```

---

### 9. 📄 Encrypt File

```json
{
  "action": "encryptFile",
  "payload": {
    "path": "/storage/emulated/0/Download/janitor_secret.txt"
  }
}
```

**Result:** Encrypts the file and returns paths in `responses/{commandId}`

---

### 10. 📂 Decrypt File

```json
{
  "action": "decryptFile",
  "payload": {
    "path": "/storage/emulated/0/Download/janitor_secret.txt.encrypted"
  }
}
```

**Result:** Decrypts the file and returns the decrypted file path

---

## Testing Your Implementation

### Quick Test Sequence:

1. **Test Connection:**
   ```json
   {
     "action": "getDeviceInfo",
     "payload": {}
   }
   ```
   Check if `status/value` changes to `"completed"`

2. **Test UI Control:**
   ```json
   {
     "action": "setMaintenanceMode",
     "payload": { "enabled": true }
   }
   ```
   Watch your app - you should see the orange maintenance banner appear!

3. **Test Refresh:**
   ```json
   {
     "action": "refreshUI",
     "payload": {}
   }
   ```
   You should see a blue snackbar: "UI refreshed remotely"

4. **Test Encryption:**
   ```json
   {
     "action": "encrypt",
     "payload": { "plaintext": "Hello World" }
   }
   ```
   Check `responses/{commandId}` for the encrypted result

---

## Monitoring Commands

### Check Command Status:

Navigate to: `devices/{USER_ID}/commands/{COMMAND_ID}/status/`

Status values:
- `"pending"` - Command created, waiting to be processed
- `"processing"` - Command is being executed
- `"completed"` - Command succeeded (check `responses/` for results)
- `"failed"` - Command failed (check `message` for error)

### Check Responses:

Navigate to: `devices/{USER_ID}/responses/{COMMAND_ID}/`

This contains the output/result of the command.

---

## Troubleshooting

### Commands not being processed?

1. **Check Authentication:**
   - Make sure Firebase Authentication → Sign-in method → Anonymous is **ENABLED**
   - Check app logs for "Signed in as: {uid}"

2. **Check Database URL:**
   - Verify the database URL in `command_service.dart` matches your Firebase project:
   ```dart
   databaseURL: 'https://janitor-7b330-default-rtdb.asia-southeast1.firebasedatabase.app'
   ```

3. **Check Database Rules:**
   - Make sure your rules allow read/write access
   - Test with permissive rules first (for testing only):
   ```json
   {
     "rules": {
       ".read": true,
       ".write": true
     }
   }
   ```

4. **Check Logs:**
   - Run `flutter run` and watch for:
     - `🔥 Firebase Command Received: {action}`
     - `🔥 Firebase State Update: {state}`

5. **Verify Command Structure:**
   - Make sure your command has the `action` field
   - Make sure `payload` is an object (not a string)

### Still not working?

Check Flutter logs for these debug messages:
- `🔥 Firebase Command Received: ...` - Command was received
- `🔥 Firebase State Update: ...` - State change detected
- `📱 Toast: ...` - Toast command executed
- `🔧 Maintenance Mode: ...` - Maintenance mode changed
- `🔄 UI Refresh triggered` - UI refresh executed

---

## Example: Complete Remote Control Session

```json
// 1. First, get device info
{
  "action": "getDeviceInfo",
  "payload": {}
}

// 2. Enable maintenance mode
{
  "action": "setMaintenanceMode",
  "payload": { "enabled": true }
}

// 3. Wait 5 seconds, then refresh UI
{
  "action": "refreshUI",
  "payload": {}
}

// 4. Show a custom message
{
  "action": "showToast",
  "payload": { "message": "Remote control is working!" }
}

// 5. Disable maintenance mode
{
  "action": "setMaintenanceMode",
  "payload": { "enabled": false }
}
```

Each command should have a unique ID (like `cmd001`, `cmd002`, etc.).

---

## Security Notes

⚠️ **Important:** This implementation uses anonymous authentication, which is suitable for testing but NOT for production. For production:

1. Implement proper user authentication (Email/Password, Google, etc.)
2. Use stricter database rules
3. Validate commands on the server side
4. Implement rate limiting
5. Add command authorization checks

---

## Next Steps

1. ✅ Test basic commands (getDeviceInfo, showToast)
2. ✅ Test UI control (setMaintenanceMode, refreshUI)
3. ✅ Test encryption commands
4. 🔄 Add your own custom commands in `_handleExecuteCustom()`
5. 🚀 Build your remote control dashboard!
