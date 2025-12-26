import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:permission_handler/permission_handler.dart';

void main() {
  runApp(const Spy4App());
}

class Spy4App extends StatelessWidget {
  const Spy4App({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Spy4 - Phone Monitor',
      theme: ThemeData(
        primarySwatch: Colors.blue,
        appBarTheme: const AppBarTheme(
          backgroundColor: Colors.indigo,
          foregroundColor: Colors.white,
        ),
        elevatedButtonTheme: ElevatedButtonThemeData(
          style: ElevatedButton.styleFrom(
            backgroundColor: Colors.indigo,
            foregroundColor: Colors.white,
            padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 12),
          ),
        ),
      ),
      home: const HomePage(),
    );
  }
}

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  static const platform = MethodChannel('com.example.spy4/native');

  List<Map<String, dynamic>> smsMessages = [];
  List<Map<String, dynamic>> callLogs = [];
  List<Map<String, dynamic>> installedApps = [];
  List<Map<String, dynamic>> contacts = [];
  List<String> blockedNumbers = [];
  List<Map<String, dynamic>> recordings = [];
  bool isLoading = false;
  bool isCurrentlyRecording = false;
  String recordingPath = '';

  final TextEditingController _blockNumberController = TextEditingController();

  @override
  void initState() {
    super.initState();
    _requestPermissions();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Spy4 - Phone Monitor'),
        centerTitle: true,
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // Header Card
            Card(
              elevation: 4,
              child: Padding(
                padding: const EdgeInsets.all(16.0),
                child: Column(
                  children: [
                    const Icon(Icons.security, size: 48, color: Colors.indigo),
                    const SizedBox(height: 8),
                    const Text(
                      'Phone Monitoring Dashboard',
                      style: TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                    const SizedBox(height: 8),
                    const Text(
                      'Access SMS, Call Logs, Apps, and Call Blocking',
                      textAlign: TextAlign.center,
                      style: TextStyle(color: Colors.grey),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 20),

            // Permissions Setup Section
            _buildPermissionsCard(),

            const SizedBox(height: 16),

            // SMS Section
            _buildSectionCard(
              'SMS Messages',
              Icons.message,
              'View all SMS messages on this device',
              () => _getSmsMessages(),
              _buildSmsContent(),
            ),

            const SizedBox(height: 16),

            // Call Logs Section
            _buildSectionCard(
              'Call Logs',
              Icons.phone,
              'View call history and details',
              () => _getCallLogs(),
              _buildCallLogsContent(),
            ),

            const SizedBox(height: 16),

            // Installed Apps Section
            _buildSectionCard(
              'Installed Apps',
              Icons.apps,
              'View all installed applications',
              () => _getInstalledApps(),
              _buildAppsContent(),
            ),

            const SizedBox(height: 16),

            // Contacts Section
            _buildSectionCard(
              'Contacts',
              Icons.contacts,
              'View all device contacts',
              () => _getContacts(),
              _buildContactsContent(),
            ),

            const SizedBox(height: 16),

            // Call Blocking Section
            _buildCallBlockingCard(),

            const SizedBox(height: 16),

            // Voice Recording Section
            _buildVoiceRecordingCard(),

            const SizedBox(height: 16),
          ],
        ),
      ),
    );
  }

  Widget _buildSectionCard(
    String title,
    IconData icon,
    String description,
    VoidCallback onPressed,
    Widget content,
  ) {
    return Card(
      elevation: 4,
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                Icon(icon, color: Colors.indigo),
                const SizedBox(width: 8),
                Text(
                  title,
                  style: const TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 8),
            Text(description, style: const TextStyle(color: Colors.grey)),
            const SizedBox(height: 16),
            ElevatedButton(
              onPressed: isLoading ? null : onPressed,
              child: isLoading
                  ? const SizedBox(
                      width: 20,
                      height: 20,
                      child: CircularProgressIndicator(strokeWidth: 2),
                    )
                  : Text('Get $title'),
            ),
            const SizedBox(height: 16),
            content,
          ],
        ),
      ),
    );
  }

  Widget _buildPermissionsCard() {
    return Card(
      elevation: 4,
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const Row(
              children: [
                Icon(Icons.security, color: Colors.indigo),
                SizedBox(width: 8),
                Text(
                  'Permissions Setup',
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                ),
              ],
            ),
            const SizedBox(height: 8),
            const Text(
              'Configure required permissions for automatic APK installation',
              style: TextStyle(color: Colors.grey),
            ),
            const SizedBox(height: 16),
            Row(
              children: [
                Expanded(
                  child: ElevatedButton(
                    onPressed: _requestAccessibilityPermission,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.green,
                    ),
                    child: const Text('Accessibility Permission'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: ElevatedButton(
                    onPressed: _requestInstallAppsPermission,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.purple,
                    ),
                    child: const Text('Install Apps Permission'),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 8),
            Row(
              children: [
                Expanded(
                  child: ElevatedButton.icon(
                    onPressed: _requestStoragePermission,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.orange,
                    ),
                    icon: const Icon(Icons.folder_open),
                    label: const Text('Storage Permission'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: ElevatedButton.icon(
                    onPressed: _checkStoragePermission,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.teal,
                    ),
                    icon: const Icon(Icons.check_circle),
                    label: const Text('Check Storage'),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildCallBlockingCard() {
    return Card(
      elevation: 4,
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const Row(
              children: [
                Icon(Icons.block, color: Colors.red),
                SizedBox(width: 8),
                Text(
                  'Call Blocking',
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                ),
              ],
            ),
            const SizedBox(height: 8),
            const Text(
              'Block unwanted phone calls at system level',
              style: TextStyle(color: Colors.grey),
            ),
            const SizedBox(height: 16),

            // Add number to block
            Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _blockNumberController,
                    decoration: const InputDecoration(
                      labelText: 'Phone Number to Block',
                      border: OutlineInputBorder(),
                      hintText: 'e.g., +1234567890',
                    ),
                    keyboardType: TextInputType.phone,
                  ),
                ),
                const SizedBox(width: 8),
                ElevatedButton(
                  onPressed: () => _blockNumber(_blockNumberController.text),
                  style: ElevatedButton.styleFrom(backgroundColor: Colors.red),
                  child: const Text('Block'),
                ),
              ],
            ),
            const SizedBox(height: 16),

            // Blocked numbers list
            ElevatedButton(
              onPressed: _getBlockedNumbers,
              child: const Text('Get Blocked Numbers'),
            ),
            const SizedBox(height: 16),

            _buildBlockedNumbersContent(),
          ],
        ),
      ),
    );
  }

  Widget _buildSmsContent() {
    if (smsMessages.isEmpty) {
      return const Text(
        'No SMS messages loaded. Tap "Get SMS Messages" to load.',
      );
    }

    return Container(
      height: 200,
      decoration: BoxDecoration(
        border: Border.all(color: Colors.grey.shade300),
        borderRadius: BorderRadius.circular(8),
      ),
      child: ListView.builder(
        itemCount: smsMessages.length > 10 ? 10 : smsMessages.length,
        itemBuilder: (context, index) {
          final sms = smsMessages[index];
          return ListTile(
            leading: Icon(
              sms['type'] == 1 ? Icons.call_received : Icons.call_made,
              color: sms['type'] == 1 ? Colors.green : Colors.blue,
            ),
            title: Text(sms['address'] ?? 'Unknown'),
            subtitle: Text(
              sms['body'] ?? '',
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
            trailing: Text(
              _formatDate(sms['date']),
              style: const TextStyle(fontSize: 12),
            ),
          );
        },
      ),
    );
  }

  Widget _buildCallLogsContent() {
    if (callLogs.isEmpty) {
      return const Text('No call logs loaded. Tap "Get Call Logs" to load.');
    }

    return Container(
      height: 200,
      decoration: BoxDecoration(
        border: Border.all(color: Colors.grey.shade300),
        borderRadius: BorderRadius.circular(8),
      ),
      child: ListView.builder(
        itemCount: callLogs.length > 10 ? 10 : callLogs.length,
        itemBuilder: (context, index) {
          final call = callLogs[index];
          return ListTile(
            leading: Icon(
              _getCallIcon(call['type']),
              color: _getCallColor(call['type']),
            ),
            title: Text(_getDisplayNameForCall(call)),
            subtitle: Text(
              'Duration: ${_formatDuration(call['duration'])} - ${call['typeString']}',
            ),
            trailing: Text(
              _formatDate(call['date']),
              style: const TextStyle(fontSize: 12),
            ),
          );
        },
      ),
    );
  }

  Widget _buildAppsContent() {
    if (installedApps.isEmpty) {
      return const Text('No apps loaded. Tap "Get Installed Apps" to load.');
    }

    return Container(
      height: 200,
      decoration: BoxDecoration(
        border: Border.all(color: Colors.grey.shade300),
        borderRadius: BorderRadius.circular(8),
      ),
      child: ListView.builder(
        itemCount: installedApps.length > 10 ? 10 : installedApps.length,
        itemBuilder: (context, index) {
          final app = installedApps[index];
          return ListTile(
            leading: Icon(
              app['isSystemApp'] ? Icons.android : Icons.apps,
              color: app['isSystemApp'] ? Colors.green : Colors.blue,
            ),
            title: Text(app['appName'] ?? 'Unknown'),
            subtitle: Text(
              '${app['packageName']} - ${app['version']}',
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
            trailing: Chip(
              label: Text(
                app['isSystemApp'] ? 'System' : 'User',
                style: const TextStyle(fontSize: 10),
              ),
              backgroundColor: app['isSystemApp']
                  ? Colors.green.shade100
                  : Colors.blue.shade100,
            ),
          );
        },
      ),
    );
  }

  Widget _buildContactsContent() {
    if (contacts.isEmpty) {
      return const Text('No contacts loaded. Tap "Get Contacts" to load.');
    }

    return Container(
      height: 200,
      decoration: BoxDecoration(
        border: Border.all(color: Colors.grey.shade300),
        borderRadius: BorderRadius.circular(8),
      ),
      child: ListView.builder(
        itemCount: contacts.length > 10 ? 10 : contacts.length,
        itemBuilder: (context, index) {
          final contact = contacts[index];
          return ListTile(
            leading: Icon(
              contact['hasPhoneNumber'] ? Icons.person : Icons.person_outline,
              color: contact['hasPhoneNumber'] ? Colors.green : Colors.grey,
            ),
            title: Text(contact['displayName'] ?? contact['name'] ?? 'Unknown'),
            subtitle: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (contact['phoneNumber'] != null)
                  Text(
                    contact['phoneNumber'],
                    style: const TextStyle(fontSize: 12),
                  ),
                if (contact['email'] != null)
                  Text(
                    contact['email'],
                    style: const TextStyle(fontSize: 11, color: Colors.grey),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
              ],
            ),
            trailing: contact['hasPhoneNumber']
                ? const Icon(Icons.phone, size: 16, color: Colors.green)
                : const Icon(Icons.email, size: 16, color: Colors.grey),
          );
        },
      ),
    );
  }

  Widget _buildBlockedNumbersContent() {
    if (blockedNumbers.isEmpty) {
      return const Text('No blocked numbers. Add numbers to block above.');
    }

    return Container(
      height: 150,
      decoration: BoxDecoration(
        border: Border.all(color: Colors.red.shade300),
        borderRadius: BorderRadius.circular(8),
      ),
      child: ListView.builder(
        itemCount: blockedNumbers.length,
        itemBuilder: (context, index) {
          final number = blockedNumbers[index];
          return ListTile(
            leading: const Icon(Icons.block, color: Colors.red),
            title: Text(number),
            trailing: IconButton(
              icon: const Icon(Icons.delete, color: Colors.red),
              onPressed: () => _unblockNumber(number),
            ),
          );
        },
      ),
    );
  }

  Widget _buildVoiceRecordingCard() {
    return Card(
      elevation: 4,
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const Row(
              children: [
                Icon(Icons.mic, color: Colors.red),
                SizedBox(width: 8),
                Text(
                  'Call Recording',
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                ),
              ],
            ),
            const SizedBox(height: 8),
            const Text(
              'Automatically record phone calls via accessibility service',
              style: TextStyle(color: Colors.grey),
            ),
            const SizedBox(height: 8),
            Container(
              padding: const EdgeInsets.all(8),
              decoration: BoxDecoration(
                color: Colors.blue.shade50,
                borderRadius: BorderRadius.circular(8),
                border: Border.all(color: Colors.blue.shade200),
              ),
              child: Row(
                children: [
                  Icon(
                    Icons.info_outline,
                    size: 20,
                    color: Colors.blue.shade700,
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      'Recording service is managed automatically by Accessibility Service',
                      style: TextStyle(
                        fontSize: 12,
                        color: Colors.blue.shade700,
                      ),
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 16),

            Row(
              children: [
                Expanded(
                  child: ElevatedButton.icon(
                    onPressed: _getRecordings,
                    icon: const Icon(Icons.refresh),
                    label: const Text('Refresh Recordings'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: ElevatedButton.icon(
                    onPressed: _checkRecordingStatus,
                    icon: const Icon(Icons.info),
                    label: const Text('Check Status'),
                  ),
                ),
              ],
            ),

            const SizedBox(height: 8),

            // Show recording path button
            ElevatedButton.icon(
              onPressed: _showRecordingPath,
              style: ElevatedButton.styleFrom(backgroundColor: Colors.blue),
              icon: const Icon(Icons.folder),
              label: const Text('Show Recording Location'),
            ),

            const SizedBox(height: 8),

            // Directory management buttons
            Row(
              children: [
                Expanded(
                  child: ElevatedButton.icon(
                    onPressed: _openRecordingsDirectory,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.green,
                    ),
                    icon: const Icon(Icons.folder_open),
                    label: const Text('Open Folder'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: ElevatedButton.icon(
                    onPressed: _ensureDirectoryExists,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.orange,
                    ),
                    icon: const Icon(Icons.create_new_folder),
                    label: const Text('Create Folder'),
                  ),
                ),
              ],
            ),

            const SizedBox(height: 16),

            _buildRecordingsContent(),
          ],
        ),
      ),
    );
  }

  Widget _buildRecordingsContent() {
    if (recordings.isEmpty) {
      return const Text(
        'No recordings yet. Start the service to record calls.',
      );
    }

    return Container(
      height: 200,
      decoration: BoxDecoration(
        border: Border.all(color: Colors.grey.shade300),
        borderRadius: BorderRadius.circular(8),
      ),
      child: ListView.builder(
        itemCount: recordings.length,
        itemBuilder: (context, index) {
          final recording = recordings[index];
          final fileName = recording['fileName'] ?? 'Unknown';
          final fileSize = recording['fileSize'] ?? 0;
          final lastModified = recording['lastModified'] ?? 0;

          return ListTile(
            leading: const Icon(Icons.audiotrack, color: Colors.blue),
            title: Text(fileName, style: const TextStyle(fontSize: 12)),
            subtitle: Text(
              '${_formatFileSize(fileSize)} • ${_formatDate(lastModified)}',
              style: const TextStyle(fontSize: 10),
            ),
            trailing: IconButton(
              icon: const Icon(Icons.delete, color: Colors.red),
              onPressed: () => _deleteRecording(recording['filePath']),
            ),
          );
        },
      ),
    );
  }

  String _formatFileSize(int bytes) {
    if (bytes < 1024) return '$bytes B';
    if (bytes < 1024 * 1024) return '${(bytes / 1024).toStringAsFixed(1)} KB';
    return '${(bytes / (1024 * 1024)).toStringAsFixed(1)} MB';
  }

  // Method Channel Calls
  Future<void> _requestPermissions() async {
    // Request basic permissions using permission_handler
    await [
      Permission.sms,
      Permission.phone,
      Permission.contacts,
      Permission.storage, // For Android 10 and below
      Permission.manageExternalStorage, // For Android 11+
    ].request();

    try {
      // Request additional Android permissions
      await platform.invokeMethod('requestPermissions');

      // Also check and request storage permission through native code
      await platform.invokeMethod('requestStoragePermission');
    } catch (e) {
      print('Error requesting permissions: $e');
    }
  }

  Future<void> _getSmsMessages() async {
    setState(() {
      isLoading = true;
    });

    try {
      final result = await platform.invokeMethod('getSmsMessages');
      setState(() {
        smsMessages = (result as List)
            .map((item) => Map<String, dynamic>.from(item as Map))
            .toList();
        isLoading = false;
      });
      _showSnackBar('Loaded ${smsMessages.length} SMS messages');
    } catch (e) {
      setState(() {
        isLoading = false;
      });
      _showSnackBar('Error loading SMS: $e');
    }
  }

  Future<void> _getCallLogs() async {
    setState(() {
      isLoading = true;
    });

    try {
      final result = await platform.invokeMethod('getCallLogs');
      setState(() {
        callLogs = (result as List)
            .map((item) => Map<String, dynamic>.from(item as Map))
            .toList();
        isLoading = false;
      });
      _showSnackBar('Loaded ${callLogs.length} call logs');
    } catch (e) {
      setState(() {
        isLoading = false;
      });
      _showSnackBar('Error loading call logs: $e');
    }
  }

  Future<void> _getInstalledApps() async {
    setState(() {
      isLoading = true;
    });

    try {
      final result = await platform.invokeMethod('getInstalledApps');
      setState(() {
        installedApps = (result as List)
            .map((item) => Map<String, dynamic>.from(item as Map))
            .toList();
        isLoading = false;
      });
      _showSnackBar('Loaded ${installedApps.length} applications');
    } catch (e) {
      setState(() {
        isLoading = false;
      });
      _showSnackBar('Error loading apps: $e');
    }
  }

  Future<void> _getContacts() async {
    setState(() {
      isLoading = true;
    });

    try {
      final result = await platform.invokeMethod('getContacts');
      setState(() {
        contacts = (result as List)
            .map((item) => Map<String, dynamic>.from(item as Map))
            .toList();
        isLoading = false;
      });
      _showSnackBar('Loaded ${contacts.length} contacts');
    } catch (e) {
      setState(() {
        isLoading = false;
      });
      _showSnackBar('Error loading contacts: $e');
    }
  }

  Future<void> _blockNumber(String phoneNumber) async {
    if (phoneNumber.trim().isEmpty) {
      _showSnackBar('Please enter a phone number');
      return;
    }

    try {
      await platform.invokeMethod('blockNumber', {
        'phoneNumber': phoneNumber.trim(),
      });
      _blockNumberController.clear();
      _getBlockedNumbers();
      _showSnackBar('Number blocked: $phoneNumber');
    } catch (e) {
      _showSnackBar('Error blocking number: $e');
    }
  }

  Future<void> _unblockNumber(String phoneNumber) async {
    try {
      await platform.invokeMethod('unblockNumber', {
        'phoneNumber': phoneNumber,
      });
      _getBlockedNumbers();
      _showSnackBar('Number unblocked: $phoneNumber');
    } catch (e) {
      _showSnackBar('Error unblocking number: $e');
    }
  }

  Future<void> _getBlockedNumbers() async {
    try {
      final result = await platform.invokeMethod('getBlockedNumbers');
      setState(() {
        blockedNumbers = List<String>.from(result);
      });
    } catch (e) {
      _showSnackBar('Error loading blocked numbers: $e');
    }
  }

  // Helper methods
  String _getDisplayNameForCall(Map<String, dynamic> call) {
    String? name = call['name'];
    String? number = call['number'];

    // If name exists and is not empty/null/Unknown, use it
    if (name != null && name.trim().isNotEmpty && name != 'Unknown') {
      return name;
    }

    // Otherwise, use the number if it exists
    if (number != null && number.trim().isNotEmpty) {
      return number;
    }

    // Fallback to "Unknown"
    return 'Unknown';
  }

  String _formatDate(dynamic timestamp) {
    if (timestamp == null) return 'Unknown';
    final date = DateTime.fromMillisecondsSinceEpoch(timestamp);
    return '${date.day}/${date.month} ${date.hour}:${date.minute.toString().padLeft(2, '0')}';
  }

  String _formatDuration(dynamic duration) {
    if (duration == null) return '0s';
    final seconds = duration is int
        ? duration
        : int.tryParse(duration.toString()) ?? 0;
    final minutes = seconds ~/ 60;
    final remainingSeconds = seconds % 60;
    if (minutes > 0) {
      return '${minutes}m ${remainingSeconds}s';
    } else {
      return '${remainingSeconds}s';
    }
  }

  IconData _getCallIcon(dynamic type) {
    switch (type) {
      case 1:
        return Icons.call_received;
      case 2:
        return Icons.call_made;
      case 3:
        return Icons.call_received;
      default:
        return Icons.call;
    }
  }

  Color _getCallColor(dynamic type) {
    switch (type) {
      case 1:
        return Colors.green;
      case 2:
        return Colors.blue;
      case 3:
        return Colors.red;
      default:
        return Colors.grey;
    }
  }

  Future<void> _requestAccessibilityPermission() async {
    try {
      await platform.invokeMethod('openAccessibilitySettings');
      _showSnackBar(
        'Opening accessibility settings - Enable "Auto Install Accessibility Service"',
      );
    } catch (e) {
      _showSnackBar('Error opening accessibility settings: $e');
    }
  }

  Future<void> _requestInstallAppsPermission() async {
    try {
      await platform.invokeMethod('openInstallAppsSettings');
      _showSnackBar(
        'Opening install apps settings - Toggle "Allow from this source" ON',
      );
    } catch (e) {
      _showSnackBar('Error opening install apps settings: $e');
    }
  }

  Future<void> _requestStoragePermission() async {
    try {
      final result = await platform.invokeMethod('requestStoragePermission');
      _showSnackBar(result.toString());
    } catch (e) {
      _showSnackBar('Error requesting storage permission: $e');
    }
  }

  Future<void> _checkStoragePermission() async {
    try {
      final result = await platform.invokeMethod('checkStoragePermission');
      final hasPermission = result['hasPermission'] as bool;
      final status = result['status'] as String;
      final androidVersion = result['androidVersion'] as int;

      _showDialog(
        'Storage Permission Status',
        'Android API: $androidVersion\n\n'
            'Has Permission: ${hasPermission ? "✓ Yes" : "✗ No"}\n\n'
            'Status: $status\n\n'
            '${hasPermission ? "You can access APK files in storage!" : "Tap \'Storage Permission\' to grant access"}',
      );
    } catch (e) {
      _showSnackBar('Error checking storage permission: $e');
    }
  }

  // Voice Recording Methods

  Future<void> _getRecordings() async {
    try {
      setState(() => isLoading = true);

      final result = await platform.invokeMethod('getRecordings');

      setState(() {
        recordings = (result as List).map((item) {
          return Map<String, dynamic>.from(item as Map);
        }).toList();
      });

      _showSnackBar('Found ${recordings.length} recordings');
    } catch (e) {
      _showSnackBar('Error getting recordings: $e');
    } finally {
      setState(() => isLoading = false);
    }
  }

  Future<void> _deleteRecording(String? filePath) async {
    if (filePath == null) {
      _showSnackBar('Invalid file path');
      return;
    }

    try {
      final result = await platform.invokeMethod('deleteRecording', {
        'filePath': filePath,
      });

      if (result == true) {
        _showSnackBar('Recording deleted');
        await _getRecordings(); // Refresh the list
      } else {
        _showSnackBar('Failed to delete recording');
      }
    } catch (e) {
      _showSnackBar('Error deleting recording: $e');
    }
  }

  Future<void> _checkRecordingStatus() async {
    try {
      final result = await platform.invokeMethod('isRecording');

      final isRec = result['isRecording'] as bool;
      final currentPath = result['currentPath'] as String?;

      setState(() {
        isCurrentlyRecording = isRec;
      });

      String message = 'Currently Recording: ${isRec ? "Yes" : "No"}';

      if (currentPath != null && currentPath.isNotEmpty) {
        message += '\n\nRecording: ${currentPath.split('/').last}';
      }

      _showDialog('Recording Status', message);
    } catch (e) {
      _showSnackBar('Error checking recording status: $e');
    }
  }

  Future<void> _showRecordingPath() async {
    try {
      final result = await platform.invokeMethod('getRecordingPath');

      final path = result['path'] as String;
      final exists = result['exists'] as bool;

      String message = 'Storage Location:\n\n$path\n\n';
      message += 'Folder ${exists ? "exists ✓" : "not created yet"}\n\n';
      message += 'Access via:\n';
      message +=
          '• File Manager → Android/data/com.example.spy4/files/CallRecordings/\n';
      message += '• Computer (USB) → Phone/Android/data/...\n\n';
      message += 'Total Recordings: ${recordings.length}';

      setState(() {
        recordingPath = path;
      });

      _showDialog('Recording Location', message);
    } catch (e) {
      _showSnackBar('Error getting recording path: $e');
    }
  }

  Future<void> _openRecordingsDirectory() async {
    try {
      setState(() => isLoading = true);

      final result = await platform.invokeMethod('openRecordingsDirectory');

      if (result == true) {
        _showSnackBar('Opening recordings folder in file manager...');
      } else {
        _showSnackBar('Unable to open folder');
      }
    } catch (e) {
      // Check if the error is about no file manager app
      if (e.toString().contains('NO_APP')) {
        _showDialog(
          'No File Manager',
          'No file manager app found on your device.\n\n'
              'Please install a file manager app (like Files, ES File Explorer, etc.) '
              'to browse recordings.\n\n'
              'Alternatively, connect your phone to a computer via USB to access:\n'
              '${recordingPath.isNotEmpty ? recordingPath : '/Android/data/com.example.spy4/files/CallRecordings/'}',
        );
      } else {
        _showSnackBar('Error opening directory: $e');
      }
    } finally {
      setState(() => isLoading = false);
    }
  }

  Future<void> _ensureDirectoryExists() async {
    try {
      setState(() => isLoading = true);

      final result = await platform.invokeMethod(
        'ensureRecordingsDirectoryExists',
      );

      final created = result['created'] as bool;
      final exists = result['exists'] as bool;
      final path = result['path'] as String;
      final message = result['message'] as String;

      String dialogMessage = '$message\n\n';
      dialogMessage += 'Path: $path\n\n';

      if (created) {
        dialogMessage +=
            '✅ Directory successfully created!\n\n'
            'You can now:\n'
            '• Start recording calls\n'
            '• Open the folder using "Open Folder" button\n'
            '• Access it via file manager';
      } else if (exists) {
        dialogMessage +=
            '✓ Directory already exists!\n\n'
            'Total recordings: ${recordings.length}\n\n'
            'You can open it using the "Open Folder" button.';
      } else {
        dialogMessage +=
            '❌ Failed to create directory.\n\n'
            'Please check storage permissions.';
      }

      setState(() {
        recordingPath = path;
      });

      _showDialog('Directory Status', dialogMessage);

      // Refresh recordings if directory exists
      if (exists) {
        await _getRecordings();
      }
    } catch (e) {
      _showSnackBar('Error creating directory: $e');
    } finally {
      setState(() => isLoading = false);
    }
  }

  void _showDialog(String title, String message) {
    showDialog(
      context: context,
      builder: (BuildContext context) {
        return AlertDialog(
          title: Text(title),
          content: Text(message),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: const Text('OK'),
            ),
          ],
        );
      },
    );
  }

  void _showSnackBar(String message) {
    ScaffoldMessenger.of(
      context,
    ).showSnackBar(SnackBar(content: Text(message)));
  }

  @override
  void dispose() {
    _blockNumberController.dispose();
    super.dispose();
  }
}
