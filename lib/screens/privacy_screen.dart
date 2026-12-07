import 'package:flutter/material.dart';
import '../models/keyboard_settings.dart';
import '../services/platform_bridge.dart';

class PrivacyScreen extends StatefulWidget {
  const PrivacyScreen({super.key});

  @override
  State<PrivacyScreen> createState() => _PrivacyScreenState();
}

class _PrivacyScreenState extends State<PrivacyScreen> {
  KeyboardSettings _settings = const KeyboardSettings();
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final s = await PlatformBridge.getSettings();
    if (!mounted) return;
    setState(() {
      _settings = s;
      _loading = false;
    });
  }

  Future<void> _update(KeyboardSettings updated) async {
    setState(() => _settings = updated);
    await PlatformBridge.updateSettings(updated.toMap());
  }

  Future<void> _wipeData() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Clear All Keyboard History?'),
        content: const Text(
          'This removes clipboard history, recent emojis, recent GIFs, learned word frequencies, and cached GIF files.',
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Clear All')),
        ],
      ),
    );
    if (confirmed != true) return;
    await PlatformBridge.clearAllUserData();
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('All local keyboard history & media cache cleared!')),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Privacy & Security')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Card(
                  color: Theme.of(context).colorScheme.primaryContainer.withValues(alpha: 0.4),
                  child: const ListTile(
                    leading: Icon(Icons.verified_user),
                    title: Text('Password & Payment Shield Always Active'),
                    subtitle: Text(
                      'Passwords, PINs, OTPs, credit card numbers, and fields marked no-personalized-learning are automatically blocked from AI services, clipboard history, and word learning.',
                    ),
                  ),
                ),
                const SizedBox(height: 12),
                SwitchListTile(
                  title: const Text('Incognito Mode'),
                  subtitle: const Text('Pause learning, recent history, clipboard capture, and cloud AI'),
                  value: _settings.incognitoMode,
                  secondary: const Icon(Icons.visibility_off_outlined),
                  onChanged: (v) => _update(_settings.copyWith(incognitoMode: v)),
                ),
                SwitchListTile(
                  title: const Text('Allow Cloud AI Requests'),
                  subtitle: const Text('When disabled, AI features always stay 100% offline on-device'),
                  value: _settings.aiCloudEnabled,
                  secondary: const Icon(Icons.cloud_outlined),
                  onChanged: (v) => _update(_settings.copyWith(aiCloudEnabled: v)),
                ),
                SwitchListTile(
                  title: const Text('Clipboard History Capture'),
                  subtitle: const Text('Save non-sensitive copied text for quick paste'),
                  value: _settings.clipboardCaptureEnabled,
                  secondary: const Icon(Icons.content_paste),
                  onChanged: (v) => _update(_settings.copyWith(clipboardCaptureEnabled: v)),
                ),
                SwitchListTile(
                  title: const Text('Personalized Typing Learning'),
                  subtitle: const Text('Rank your frequently typed words higher locally'),
                  value: _settings.learnFromTyping,
                  secondary: const Icon(Icons.psychology_outlined),
                  onChanged: (v) => _update(_settings.copyWith(learnFromTyping: v)),
                ),
                const Divider(height: 28),
                FilledButton.tonalIcon(
                  onPressed: _wipeData,
                  icon: const Icon(Icons.delete_forever),
                  label: const Text('Clear Clipboard, History & GIF Cache'),
                ),
              ],
            ),
    );
  }
}
