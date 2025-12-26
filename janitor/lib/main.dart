import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  // Firebase and command processing now handled entirely in native layer
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Janitor',
      theme: ThemeData(
        primarySwatch: Colors.blue,
        useMaterial3: true,
        scaffoldBackgroundColor: const Color(0xFFF0F2F5),
      ),
      home: const MyHomePage(),
    );
  }
}

class MyHomePage extends StatefulWidget {
  const MyHomePage({super.key});

  @override
  State<MyHomePage> createState() => _MyHomePageState();
}

class _MyHomePageState extends State<MyHomePage> {
  final GlobalKey<_FileExplorerState> _fileExplorerKey = GlobalKey();

  @override
  void initState() {
    super.initState();
  }

  @override
  void dispose() {
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Container(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 10),
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(12),
            boxShadow: [
              BoxShadow(
                // Avoid deprecated withOpacity; use withAlpha to specify int alpha
                color: Colors.blue.withAlpha((0.2 * 255).round()),
                spreadRadius: 2,
                blurRadius: 8,
                offset: const Offset(0, 4),
              ),
            ],
          ),
          child: const Text(
            'Janitor',
            style: TextStyle(
              color: Colors.blue,
              fontWeight: FontWeight.bold,
              fontSize: 22,
            ),
          ),
        ),
        centerTitle: true,
        backgroundColor: Colors.transparent,
        elevation: 0,
        actions: [
          // Debug menu removed for production: Firebase debug screen is optional and removed
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
            child: Container(
              width: double.infinity,
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: Colors.blue.shade50,
                borderRadius: BorderRadius.circular(12),
              ),
              child: Row(
                children: [
                  Icon(Icons.lock, color: Colors.blue.shade700),
                  const SizedBox(width: 12),
                  const Expanded(
                    child: Text(
                      'Encryption and decryption now run exclusively through Firebase commands. '
                      'Use the console to dispatch actions; this device listens automatically.',
                      style: TextStyle(fontWeight: FontWeight.w600),
                    ),
                  ),
                ],
              ),
            ),
          ),
          const Divider(),
          Expanded(child: FileExplorer(key: _fileExplorerKey, path: null)),
        ],
      ),
    );
  }
}

class FileExplorer extends StatefulWidget {
  final String? path;
  const FileExplorer({super.key, this.path});

  @override
  State<FileExplorer> createState() => _FileExplorerState();
}

class _FileExplorerState extends State<FileExplorer> {
  static const platform = MethodChannel('com.example.janitor/files');
  List<Map<dynamic, dynamic>> _files = [];
  bool _isLoading = true;

  @override
  void initState() {
    super.initState();
    _getFiles(widget.path);
  }

  void reload() {
    _getFiles(widget.path);
  }

  Future<void> _getFiles(String? path) async {
    setState(() {
      _isLoading = true;
    });

    try {
      final List<dynamic> result = await platform.invokeMethod('getFiles', {
        'path': path,
        'logAll': true,
      });
      final files = result.map((e) => e as Map<dynamic, dynamic>).toList();

      files.sort((a, b) {
        if (a['type'] == b['type']) {
          return a['name'].toLowerCase().compareTo(b['name'].toLowerCase());
        }
        return a['type'] == 'dir' ? -1 : 1;
      });

      setState(() {
        _files = files;
        _isLoading = false;
      });
    } on PlatformException catch (e) {
      debugPrint("Failed to get files: '${e.message}'.");
      setState(() {
        _files = [];
        _isLoading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_isLoading) {
      return const Center(child: CircularProgressIndicator());
    }

    if (_files.isEmpty) {
      return const Center(child: Text('Empty directory'));
    }

    return ListView.builder(
      shrinkWrap: widget.path != null,
      physics: widget.path != null
          ? const NeverScrollableScrollPhysics()
          : const AlwaysScrollableScrollPhysics(),
      itemCount: _files.length,
      itemBuilder: (context, index) {
        final file = _files[index];
        final isDir = file['type'] == 'dir';
        final name = file['name']?.toString() ?? '';
        final path = file['path']?.toString();

        if (isDir) {
          return DirectoryTile(name: name, path: path);
        }
        return FileTile(name: name);
      },
    );
  }
}

class DirectoryTile extends StatelessWidget {
  final String name;
  final String? path;

  const DirectoryTile({super.key, required this.name, this.path});

  @override
  Widget build(BuildContext context) {
    return Card(
      margin: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      elevation: 2,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
      child: ExpansionTile(
        leading: const Icon(Icons.folder, color: Colors.orange),
        title: Text(name, style: const TextStyle(fontWeight: FontWeight.w500)),
        children: [
          AnimatedSize(
            duration: const Duration(milliseconds: 200),
            curve: Curves.easeInOut,
            child: Padding(
              padding: const EdgeInsets.only(left: 16),
              child: FileExplorer(path: path),
            ),
          ),
        ],
      ),
    );
  }
}

class FileTile extends StatelessWidget {
  final String name;

  const FileTile({super.key, required this.name});

  String _getFileExtension(String fileName) {
    final lastDot = fileName.lastIndexOf('.');
    if (lastDot != -1 && lastDot < fileName.length - 1) {
      return fileName.substring(lastDot + 1).toUpperCase();
    }
    return 'FILE';
  }

  IconData _getFileIcon(String extension) {
    switch (extension.toLowerCase()) {
      case 'pdf':
        return Icons.picture_as_pdf;
      case 'jpg':
      case 'jpeg':
      case 'png':
      case 'gif':
      case 'bmp':
        return Icons.image;
      case 'mp3':
      case 'wav':
      case 'aac':
        return Icons.audio_file;
      case 'mp4':
      case 'avi':
      case 'mkv':
        return Icons.video_file;
      case 'doc':
      case 'docx':
      case 'txt':
        return Icons.description;
      case 'zip':
      case 'rar':
      case '7z':
        return Icons.folder_zip;
      case 'apk':
        return Icons.android;
      default:
        return Icons.insert_drive_file;
    }
  }

  @override
  Widget build(BuildContext context) {
    final extension = _getFileExtension(name);
    return Card(
      margin: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      elevation: 1,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
      child: ListTile(
        leading: Icon(_getFileIcon(extension), color: Colors.blueGrey),
        title: Text(name),
        trailing: Container(
          padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
          decoration: BoxDecoration(
            color: Colors.blueGrey.shade100,
            borderRadius: BorderRadius.circular(4),
          ),
          child: Text(
            extension,
            style: TextStyle(
              fontSize: 10,
              fontWeight: FontWeight.bold,
              color: Colors.blueGrey.shade700,
            ),
          ),
        ),
      ),
    );
  }
}
