# Firebase Realtime Database Structure Example

This is what your Firebase Realtime Database should look like when properly set up and receiving commands.

## Complete Database Structure

```json
{
  "devices": {
    "aBC123xyz...": {
      "commands": {
        "cmd001": {
          "action": "setMaintenanceMode",
          "payload": {
            "enabled": true
          },
          "status": {
            "message": "Maintenance mode set to true",
            "timestamp": 1732550400000,
            "value": "completed"
          }
        },
        "cmd002": {
          "action": "refreshUI",
          "payload": {},
          "status": {
            "message": "UI refresh triggered",
            "timestamp": 1732550450000,
            "value": "completed"
          }
        },
        "cmd003": {
          "action": "encrypt",
          "payload": {
            "plaintext": "Hello World"
          },
          "status": {
            "message": "Encryption complete",
            "timestamp": 1732550500000,
            "value": "completed"
          }
        }
      },
      "keyVault": {
        "note": "Private key stored securely in AndroidKeyStore",
        "privateKeyHandle": "AndroidKeyStore:JanitorRSAKey",
        "storedAt": 1732550300000
      },
      "metadata": {
        "lastSeen": 1732550600000,
        "platform": "android"
      },
      "responses": {
        "cmd003": {
          "ciphertext": "U2FsdGVkX1+vupppZksvRf5pq5g5XjFRlipRk...",
          "completedAt": 1732550500000,
          "encryptedAESKey": "gY3vH8DnPqmKJF9xZ2..."
        },
        "cmd004": {
          "completedAt": 1732550550000,
          "initialized": true,
          "platform": "android",
          "timestamp": 1732550550000
        }
      },
      "state": {
        "maintenanceMode": true,
        "refreshTrigger": {
          "commandId": "cmd002",
          "timestamp": 1732550450000
        }
      }
    }
  }
}
```

## How to Set This Up

### Option 1: Manual Setup in Firebase Console

1. **Go to Firebase Console**
   - https://console.firebase.google.com/
   - Select your project: `janitor-7b330`
   - Click on "Realtime Database" in the left menu

2. **Navigate to Root**
   - You should see the database URL
   - Click on it to open the data view

3. **Create the Structure**
   - Click the "+" button next to the database name
   - Add a child called `devices`
   - Click the "+" button next to `devices`
   - Add a child with your User ID (get from app)
   - The app will create the rest automatically!

### Option 2: Let the App Create It

1. **Just run your app**
   ```bash
   flutter run
   ```

2. **The app automatically creates:**
   - `metadata/` - Device info
   - `keyVault/` - After generating keys
   - `state/` - When commands update state
   - `responses/` - When commands return data

3. **You only need to create:**
   - `commands/{commandId}` - When you send commands

## Step-by-Step: Send Your First Command

### 1. Get Your User ID
Run the app and check one of:
- Debug screen (🐛 icon)
- Flutter logs: "Signed in as: {uid}"
- Firebase Authentication console

Let's say your UID is: `aBC123xyz789`

### 2. Navigate in Firebase Console
```
Realtime Database
  └── devices
      └── aBC123xyz789  ← Your user ID
          └── commands   ← Click here!
```

### 3. Add Your First Command
Click the "+" button next to `commands`

**Name:** `test001`

**Value:**
```json
{
  "action": "getDeviceInfo",
  "payload": {}
}
```

Click "Add"

### 4. Watch It Execute!

The structure will automatically expand to:
```
commands
  └── test001
      ├── action: "getDeviceInfo"
      ├── payload: {}
      └── status
          ├── message: "Device info retrieved"
          ├── timestamp: 1732550600000
          └── value: "completed"
```

And a response will appear:
```
responses
  └── test001
      ├── completedAt: 1732550600000
      ├── initialized: true
      ├── platform: "android"
      └── timestamp: 1732550600000
```

## Command Template

Use this template for all commands:

```json
{
  "action": "ACTION_NAME_HERE",
  "payload": {
    "key1": "value1",
    "key2": "value2"
  }
}
```

**Available actions:**
- `getDeviceInfo`
- `showToast`
- `setMaintenanceMode`
- `refreshUI`
- `generateKeys`
- `encrypt`
- `decrypt`
- `encryptFile`
- `decryptFile`
- `executeCustom`

## Real Example Sequence

Here's a real sequence of commands you can try:

### Command 1: Verify Connection
**Path:** `devices/{uid}/commands/cmd001`
```json
{
  "action": "getDeviceInfo",
  "payload": {}
}
```

### Command 2: Enable Maintenance Mode
**Path:** `devices/{uid}/commands/cmd002`
```json
{
  "action": "setMaintenanceMode",
  "payload": {
    "enabled": true
  }
}
```
**You'll see:** Orange banner appears in app!

### Command 3: Show Message
**Path:** `devices/{uid}/commands/cmd003`
```json
{
  "action": "showToast",
  "payload": {
    "message": "Firebase remote control is working!"
  }
}
```
**You'll see:** Message in logs

### Command 4: Refresh UI
**Path:** `devices/{uid}/commands/cmd004`
```json
{
  "action": "refreshUI",
  "payload": {}
}
```
**You'll see:** Blue snackbar + file list refreshes

### Command 5: Disable Maintenance Mode
**Path:** `devices/{uid}/commands/cmd005`
```json
{
  "action": "setMaintenanceMode",
  "payload": {
    "enabled": false
  }
}
```
**You'll see:** Banner disappears + green snackbar

## Tips

1. **Use meaningful command IDs** like `cmd001`, `cmd002` instead of random strings
2. **Commands are processed once** - The app listens to `onChildAdded` events
3. **Check the status** to know if command succeeded or failed
4. **Check responses** for command output (like encryption results)
5. **Monitor in real-time** using the debug screen in the app

## Database Rules (Important!)

Make sure your database rules allow access. Here's a secure setup:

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
        }
      }
    }
  }
}
```

Or for testing (less secure):
```json
{
  "rules": {
    ".read": true,
    ".write": true
  }
}
```

## Firebase Authentication

**IMPORTANT:** Make sure Anonymous Authentication is enabled!

1. Go to Firebase Console
2. Click "Authentication" in left menu
3. Go to "Sign-in method" tab
4. Enable "Anonymous"

Without this, the app can't sign in and commands won't work!

## What's Next?

Now that you understand the structure:
1. Try the test commands above
2. Monitor them in the debug screen
3. Create your own custom commands
4. Build your remote control dashboard!

Happy commanding! 🚀
