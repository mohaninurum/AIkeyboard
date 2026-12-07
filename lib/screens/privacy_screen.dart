import 'package:flutter/material.dart';
import '../l10n/app_localizations.dart';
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
        title: Text(AppL10n.clearDialogTitle),
        content: Text(AppL10n.clearDialogBody),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(AppL10n.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(AppL10n.clearAll)),
        ],
      ),
    );
    if (confirmed != true) return;
    await PlatformBridge.clearAllUserData();
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(AppL10n.historyClearedMsg)),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(AppL10n.privacyTitle)),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Card(
                  color: Theme.of(context).colorScheme.primaryContainer.withValues(alpha: 0.4),
                  child: ListTile(
                    leading: const Icon(Icons.verified_user),
                    title: Text(AppL10n.privacyShieldTitle),
                    subtitle: Text(AppL10n.privacyShieldSub),
                  ),
                ),
                const SizedBox(height: 12),
                SwitchListTile(
                  title: Text(AppL10n.incognitoMode),
                  subtitle: Text(AppL10n.incognitoModeSub),
                  value: _settings.incognitoMode,
                  secondary: const Icon(Icons.visibility_off_outlined),
                  onChanged: (v) => _update(_settings.copyWith(incognitoMode: v)),
                ),
                SwitchListTile(
                  title: Text(AppL10n.allowCloudAi),
                  subtitle: Text(AppL10n.allowCloudAiSub),
                  value: _settings.aiCloudEnabled,
                  secondary: const Icon(Icons.cloud_outlined),
                  onChanged: (v) => _update(_settings.copyWith(aiCloudEnabled: v)),
                ),
                SwitchListTile(
                  title: Text(AppL10n.clipboardCapture),
                  subtitle: Text(AppL10n.clipboardCaptureSub),
                  value: _settings.clipboardCaptureEnabled,
                  secondary: const Icon(Icons.content_paste),
                  onChanged: (v) => _update(_settings.copyWith(clipboardCaptureEnabled: v)),
                ),
                SwitchListTile(
                  title: Text(AppL10n.personalizedLearning),
                  subtitle: Text(AppL10n.personalizedLearningSub),
                  value: _settings.learnFromTyping,
                  secondary: const Icon(Icons.psychology_outlined),
                  onChanged: (v) => _update(_settings.copyWith(learnFromTyping: v)),
                ),
                const Divider(height: 28),
                FilledButton.tonalIcon(
                  onPressed: _wipeData,
                  icon: const Icon(Icons.delete_forever),
                  label: Text(AppL10n.clearHistoryBtn),
                ),
              ],
            ),
    );
  }
}
