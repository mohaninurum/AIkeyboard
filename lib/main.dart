import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'screens/ai_studio_screen.dart';
import 'screens/emoji_hub_screen.dart';
import 'screens/fun_replies_screen.dart';
import 'screens/gif_hub_screen.dart';
import 'screens/privacy_screen.dart';
import 'screens/productivity_screen.dart';
import 'services/platform_bridge.dart';
import 'sounds_screen.dart';
import 'themes_screen.dart';

void main() {
  runApp(const SystemKeyboardApp());
}

class SystemKeyboardApp extends StatelessWidget {
  const SystemKeyboardApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'AIKeyboard',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: Colors.deepPurple,
          brightness: Brightness.light,
        ),
        useMaterial3: true,
      ),
      darkTheme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: Colors.deepPurple,
          brightness: Brightness.dark,
        ),
        useMaterial3: true,
      ),
      themeMode: ThemeMode.system,
      home: const HomeScreen(),
    );
  }
}

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> with WidgetsBindingObserver {
  KeyboardStatus _status = const KeyboardStatus();
  Uint8List? _insertedGifBytes;
  String? _insertedMimeType;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshStatus();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _refreshStatus();
    }
  }

  Future<void> _refreshStatus() async {
    final s = await PlatformBridge.getKeyboardStatus();
    if (mounted) setState(() => _status = s);
  }

  Future<void> _openKeyboardSettings() async {
    await PlatformBridge.openKeyboardSettings();
  }

  Future<void> _showInputMethodPicker() async {
    await PlatformBridge.showInputMethodPicker();
    await Future.delayed(const Duration(milliseconds: 500));
    await _refreshStatus();
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: const Text('AIKeyboard'),
        centerTitle: true,
        actions: [
          IconButton(
            icon: const Icon(Icons.shield_outlined),
            tooltip: 'Privacy & Security',
            onPressed: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const PrivacyScreen()));
            },
          ),
        ],
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Container(
              padding: const EdgeInsets.all(20),
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  colors: [cs.primaryContainer, cs.secondaryContainer],
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                ),
                borderRadius: BorderRadius.circular(20),
              ),
              child: Column(
                children: [
                  Icon(Icons.keyboard_alt_rounded, size: 64, color: cs.onPrimaryContainer),
                  const SizedBox(height: 12),
                  Text(
                    'Welcome to AIKeyboard',
                    style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                          fontWeight: FontWeight.bold,
                          color: cs.onPrimaryContainer,
                        ),
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 6),
                  Text(
                    'AI Smart Reply • Trending GIFs & Memes • Emoji Combos • Custom Studio',
                    style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                          color: cs.onPrimaryContainer.withValues(alpha: 0.85),
                        ),
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    children: [
                      Chip(
                        avatar: Icon(
                          _status.isEnabled ? Icons.check_circle : Icons.radio_button_unchecked,
                          size: 16,
                          color: _status.isEnabled ? Colors.green : cs.onSurfaceVariant,
                        ),
                        label: Text(_status.isEnabled ? 'Keyboard Enabled' : 'Not Enabled'),
                      ),
                      Chip(
                        avatar: Icon(
                          _status.isSelected ? Icons.check_circle : Icons.keyboard_hide_outlined,
                          size: 16,
                          color: _status.isSelected ? Colors.green : cs.onSurfaceVariant,
                        ),
                        label: Text(_status.isSelected ? 'Active Default' : 'Not Selected'),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            const SizedBox(height: 20),
            TextField(
              maxLines: 2,
              contentInsertionConfiguration: ContentInsertionConfiguration(
                allowedMimeTypes: const ['image/gif', 'image/webp', 'image/png'],
                onContentInserted: (KeyboardInsertedContent content) {
                  if (content.hasData && content.data != null) {
                    setState(() {
                      _insertedGifBytes = content.data;
                      _insertedMimeType = content.mimeType;
                    });
                  }
                },
              ),
              decoration: InputDecoration(
                labelText: 'Test your keyboard (text, emojis & GIFs)',
                hintText: 'Tap here to try AI, Swipe, Emoji & GIFs...',
                prefixIcon: const Icon(Icons.edit),
                border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
                filled: true,
                fillColor: cs.surfaceContainerHighest.withValues(alpha: 0.45),
              ),
            ),
            if (_insertedGifBytes != null) ...[
              const SizedBox(height: 12),
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(10),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text('Inserted Rich Content ($_insertedMimeType)',
                              style: Theme.of(context).textTheme.labelMedium),
                          IconButton(
                            icon: const Icon(Icons.close, size: 18),
                            onPressed: () => setState(() => _insertedGifBytes = null),
                          ),
                        ],
                      ),
                      Center(
                        child: ClipRRect(
                          borderRadius: BorderRadius.circular(12),
                          child: Image.memory(_insertedGifBytes!, height: 140, fit: BoxFit.contain),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ],
            const SizedBox(height: 20),
            _buildStepCard(
              context,
              title: 'Step 1: Enable Keyboard',
              description: 'Enable AIKeyboard in your Android input method settings.',
              icon: Icons.settings,
              done: _status.isEnabled,
              onTap: _openKeyboardSettings,
            ),
            const SizedBox(height: 12),
            _buildStepCard(
              context,
              title: 'Step 2: Select Keyboard',
              description: 'Switch your active keyboard to AIKeyboard.',
              icon: Icons.check_circle_outline,
              done: _status.isSelected,
              onTap: _showInputMethodPicker,
            ),
            const SizedBox(height: 24),
            Text(
              'Explore Features & Studios',
              style: Theme.of(context).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 12),
            GridView.count(
              crossAxisCount: 2,
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              crossAxisSpacing: 12,
              mainAxisSpacing: 12,
              childAspectRatio: 1.45,
              children: [
                _featureTile(
                  context,
                  icon: Icons.auto_awesome,
                  title: 'AI Smart Studio',
                  subtitle: 'Reply, Grammar, Rewrite, Translate',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const AiStudioScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.gif_box_outlined,
                  title: 'GIFs & Memes',
                  subtitle: 'Trending, Savage, Stickers, Search',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const GifHubScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.emoji_emotions_outlined,
                  title: 'Emoji & Combos',
                  subtitle: 'Trending, Predictions, Custom Combos',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const EmojiHubScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.palette_outlined,
                  title: 'Themes & Layout',
                  subtitle: 'Gradients, Bg Image, Height & Keys',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const ThemesScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.chat_outlined,
                  title: 'Fun & Captions',
                  subtitle: 'Savage, Flirty, Wishes, Slang',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const FunRepliesScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.content_paste,
                  title: 'Clipboard & Typing',
                  subtitle: 'Templates, Shortcuts, Languages',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const ProductivityScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.volume_up_outlined,
                  title: 'Sounds & Haptics',
                  subtitle: 'Mechanical, Water, Vibration',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const SoundsScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.shield_outlined,
                  title: 'Privacy Controls',
                  subtitle: 'Incognito, Shield & Data Wipe',
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const PrivacyScreen())),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _featureTile(
    BuildContext context, {
    required IconData icon,
    required String title,
    required String subtitle,
    required VoidCallback onTap,
  }) {
    final cs = Theme.of(context).colorScheme;
    return Card(
      elevation: 0,
      color: cs.surfaceContainerHighest.withValues(alpha: 0.55),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(icon, color: cs.primary),
              const Spacer(),
              Text(title, style: const TextStyle(fontWeight: FontWeight.bold), maxLines: 1, overflow: TextOverflow.ellipsis),
              const SizedBox(height: 2),
              Text(
                subtitle,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(color: cs.onSurfaceVariant),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildStepCard(
    BuildContext context, {
    required String title,
    required String description,
    required IconData icon,
    required bool done,
    required VoidCallback onTap,
  }) {
    final cs = Theme.of(context).colorScheme;
    return Card(
      elevation: 0,
      color: cs.surfaceContainerHighest,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(16.0),
          child: Row(
            children: [
              Container(
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(
                  color: done ? Colors.green.withValues(alpha: 0.2) : cs.primaryContainer,
                  shape: BoxShape.circle,
                ),
                child: Icon(
                  done ? Icons.check : icon,
                  color: done ? Colors.green : cs.onPrimaryContainer,
                ),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: Theme.of(context).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.bold),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      description,
                      style: Theme.of(context).textTheme.bodyMedium?.copyWith(color: cs.onSurfaceVariant),
                    ),
                  ],
                ),
              ),
              const Icon(Icons.chevron_right),
            ],
          ),
        ),
      ),
    );
  }
}
