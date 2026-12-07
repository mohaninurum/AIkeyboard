import 'package:flutter/material.dart';
import 'services/platform_bridge.dart';

class SoundsScreen extends StatefulWidget {
  const SoundsScreen({super.key});

  @override
  State<SoundsScreen> createState() => _SoundsScreenState();
}

class _SoundsScreenState extends State<SoundsScreen> {
  String _currentSound = 'default';
  bool _isSoundEnabled = true;
  double _soundVolume = 1.0;
  bool _isHapticEnabled = true;
  int _hapticStrength = 2;
  bool _isLoading = true;

  @override
  void initState() {
    super.initState();
    _loadSettings();
  }

  Future<void> _loadSettings() async {
    final settings = await PlatformBridge.getSettings();
    if (!mounted) return;
    setState(() {
      _currentSound = settings.sound;
      _isSoundEnabled = settings.soundEnabled;
      _soundVolume = settings.soundVolume;
      _isHapticEnabled = settings.hapticEnabled;
      _hapticStrength = settings.hapticStrength;
      _isLoading = false;
    });
  }

  final List<Map<String, String>> _sounds = const [
    {'name': 'Default Click', 'id': 'default', 'icon': 'touch_app'},
    {'name': 'Mechanical', 'id': 'mechanical', 'icon': 'keyboard'},
    {'name': 'Typewriter', 'id': 'typewriter', 'icon': 'type_specimen'},
    {'name': 'Water Drop', 'id': 'water_drop', 'icon': 'water_drop'},
    {'name': 'Wood Tap', 'id': 'wood', 'icon': 'forest'},
    {'name': 'None (Mute)', 'id': 'none', 'icon': 'volume_off'},
  ];

  IconData _getIconData(String iconName) {
    switch (iconName) {
      case 'touch_app':
        return Icons.touch_app;
      case 'keyboard':
        return Icons.keyboard;
      case 'type_specimen':
        return Icons.type_specimen;
      case 'water_drop':
        return Icons.water_drop;
      case 'forest':
        return Icons.forest;
      case 'volume_off':
        return Icons.volume_off;
      default:
        return Icons.music_note;
    }
  }

  Future<void> _applySound(String soundId) async {
    await PlatformBridge.setSound(soundId);
    if (!mounted) return;
    setState(() => _currentSound = soundId);
    await PlatformBridge.playDemoSound(soundId);
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('Keypress sound updated!'), duration: Duration(seconds: 1)),
    );
  }

  Future<void> _toggleSound(bool value) async {
    await PlatformBridge.setSoundEnabled(value);
    if (mounted) setState(() => _isSoundEnabled = value);
  }

  Future<void> _toggleHaptic(bool value) async {
    await PlatformBridge.setHapticEnabled(value);
    if (mounted) setState(() => _isHapticEnabled = value);
  }

  @override
  Widget build(BuildContext context) {
    if (_isLoading) {
      return Scaffold(
        appBar: AppBar(title: const Text('Keypress Sound & Haptics')),
        body: const Center(child: CircularProgressIndicator()),
      );
    }
    return Scaffold(
      appBar: AppBar(
        title: const Text('Keypress Sound & Haptics'),
        centerTitle: true,
      ),
      body: Column(
        children: [
          SwitchListTile(
            title: const Text('Enable Keypress Sounds'),
            subtitle: const Text('Play audio feedback when typing'),
            value: _isSoundEnabled,
            secondary: const Icon(Icons.volume_up),
            onChanged: _toggleSound,
          ),
          if (_isSoundEnabled)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              child: Row(
                children: [
                  const Text('Volume'),
                  Expanded(
                    child: Slider(
                      value: _soundVolume.clamp(0.1, 1.0),
                      min: 0.1,
                      max: 1.0,
                      onChanged: (v) async {
                        setState(() => _soundVolume = v);
                        await PlatformBridge.updateSettings({'soundVolume': v});
                      },
                    ),
                  ),
                  Text('${(_soundVolume * 100).round()}%'),
                ],
              ),
            ),
          SwitchListTile(
            title: const Text('Enable Haptic Feedback'),
            subtitle: const Text('Vibrate on key presses'),
            value: _isHapticEnabled,
            secondary: const Icon(Icons.vibration),
            onChanged: _toggleHaptic,
          ),
          if (_isHapticEnabled)
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
              child: SegmentedButton<int>(
                segments: const [
                  ButtonSegment(value: 1, label: Text('Light')),
                  ButtonSegment(value: 2, label: Text('Medium')),
                  ButtonSegment(value: 3, label: Text('Strong')),
                ],
                selected: {_hapticStrength},
                onSelectionChanged: (sel) async {
                  final strength = sel.first;
                  setState(() => _hapticStrength = strength);
                  await PlatformBridge.updateSettings({'hapticStrength': strength});
                },
              ),
            ),
          const Divider(height: 1),
          Expanded(
            child: ListView.separated(
              padding: const EdgeInsets.all(16),
              itemCount: _sounds.length,
              separatorBuilder: (context, index) => const Divider(),
              itemBuilder: (context, index) {
                final sound = _sounds[index];
                final isSelected = _currentSound == sound['id'];
                final opacity = _isSoundEnabled ? 1.0 : 0.4;

                return Opacity(
                  opacity: opacity,
                  child: ListTile(
                    enabled: _isSoundEnabled,
                    leading: CircleAvatar(
                      backgroundColor: isSelected
                          ? Theme.of(context).colorScheme.primaryContainer
                          : Theme.of(context).colorScheme.surfaceContainerHighest,
                      child: Icon(
                        _getIconData(sound['icon']!),
                        color: isSelected
                            ? Theme.of(context).colorScheme.onPrimaryContainer
                            : Theme.of(context).colorScheme.onSurfaceVariant,
                      ),
                    ),
                    title: Text(
                      sound['name']!,
                      style: TextStyle(fontWeight: isSelected ? FontWeight.bold : FontWeight.normal),
                    ),
                    trailing: isSelected
                        ? const Icon(Icons.check_circle, color: Colors.green)
                        : const Icon(Icons.play_circle_outline, color: Colors.grey),
                    onTap: _isSoundEnabled ? () => _applySound(sound['id']!) : null,
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}
