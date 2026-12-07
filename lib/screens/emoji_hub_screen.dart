import 'package:flutter/material.dart';
import '../services/platform_bridge.dart';

class EmojiHubScreen extends StatefulWidget {
  const EmojiHubScreen({super.key});

  @override
  State<EmojiHubScreen> createState() => _EmojiHubScreenState();
}

class _EmojiHubScreenState extends State<EmojiHubScreen> {
  List<String> _trending = const ['😭', '💀', '🔥', '✨', '❤️', '🫶', '🥺', '😂', '💯', '🥳', '🫡', '🤯'];
  List<String> _recent = const [];
  List<String> _favorites = const [];
  List<String> _customCombos = const [];
  List<String> _curatedCombos = const ['😂💀', '✨🔥💯', '🥺👉👈', '❤️‍🔥🫶', '🎉🥳🎂', '😎🔥🚀'];
  bool _loading = true;

  final _comboCtrl = TextEditingController();
  final _searchCtrl = TextEditingController();

  static const _searchable = <String, List<String>>{
    '😂': ['laugh', 'funny', 'lol', 'haha'],
    '❤️': ['love', 'heart', 'romance'],
    '🔥': ['fire', 'lit', 'hot', 'savage'],
    '✨': ['sparkle', 'magic', 'new'],
    '💯': ['100', 'facts', 'perfect'],
    '🥳': ['party', 'birthday', 'celebrate'],
    '🎂': ['cake', 'birthday'],
    '🙏': ['please', 'thanks', 'namaste'],
    '😎': ['cool', 'attitude', 'swag'],
    '💀': ['dead', 'funny', 'savage'],
    '🫶': ['love', 'care', 'heart'],
    '🚀': ['launch', 'fast', 'rocket'],
    '☕': ['coffee', 'tea', 'morning'],
    '🌙': ['night', 'moon', 'sleep'],
  };

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _comboCtrl.dispose();
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final data = await PlatformBridge.getEmojiData();
    if (!mounted) return;
    setState(() {
      if (data['trending']?.isNotEmpty == true) _trending = data['trending']!;
      _recent = data['recent'] ?? [];
      _favorites = data['favorites'] ?? [];
      _customCombos = data['customCombos'] ?? [];
      if (data['curatedCombos']?.isNotEmpty == true) _curatedCombos = data['curatedCombos']!;
      _loading = false;
    });
  }

  Future<void> _copy(String text) async {
    await PlatformBridge.copyToClipboard(text);
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('Copied "$text"'), duration: const Duration(seconds: 1)),
    );
  }

  Future<void> _addCombo() async {
    final val = _comboCtrl.text.trim();
    if (val.isEmpty) return;
    final updated = [val, ..._customCombos.where((e) => e != val)];
    await PlatformBridge.saveCustomEmojiCombos(updated);
    _comboCtrl.clear();
    if (mounted) setState(() => _customCombos = updated);
  }

  @override
  Widget build(BuildContext context) {
    final q = _searchCtrl.text.trim().toLowerCase();
    final filtered = q.isEmpty
        ? _searchable.keys.toList()
        : _searchable.entries
            .where((e) => e.value.any((k) => k.contains(q)) || e.key == q)
            .map((e) => e.key)
            .toList();

    return Scaffold(
      appBar: AppBar(title: const Text('Emoji & Combos Studio')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                TextField(
                  controller: _searchCtrl,
                  onChanged: (_) => setState(() {}),
                  decoration: InputDecoration(
                    hintText: 'Search emojis by keyword (love, fire, birthday...)',
                    prefixIcon: const Icon(Icons.search),
                    border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
                  ),
                ),
                if (q.isNotEmpty) ...[
                  const SizedBox(height: 12),
                  const Text('Search Results', style: TextStyle(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 8),
                  _emojiWrap(filtered),
                ],
                const SizedBox(height: 16),
                const Text('Create Custom Emoji Combination', style: TextStyle(fontWeight: FontWeight.bold)),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: TextField(
                        controller: _comboCtrl,
                        decoration: const InputDecoration(
                          hintText: 'e.g. ☕💻🔥',
                          border: OutlineInputBorder(),
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    FilledButton(onPressed: _addCombo, child: const Text('Save')),
                  ],
                ),
                const SizedBox(height: 16),
                const Text('Custom Combinations', style: TextStyle(fontWeight: FontWeight.bold)),
                const SizedBox(height: 8),
                _comboWrap(_customCombos, removable: true),
                const SizedBox(height: 16),
                const Text('Curated Combinations', style: TextStyle(fontWeight: FontWeight.bold)),
                const SizedBox(height: 8),
                _comboWrap(_curatedCombos),
                const SizedBox(height: 16),
                const Text('Trending Emojis (long-press to favorite)', style: TextStyle(fontWeight: FontWeight.bold)),
                const SizedBox(height: 8),
                _emojiWrap(_trending),
                if (_favorites.isNotEmpty) ...[
                  const SizedBox(height: 16),
                  const Text('Favorite Emojis', style: TextStyle(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 8),
                  _emojiWrap(_favorites),
                ],
                if (_recent.isNotEmpty) ...[
                  const SizedBox(height: 16),
                  const Text('Recently Used', style: TextStyle(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 8),
                  _emojiWrap(_recent),
                ],
              ],
            ),
    );
  }

  Widget _emojiWrap(List<String> list) {
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: list.map((e) {
        final isFav = _favorites.contains(e);
        return GestureDetector(
          onTap: () => _copy(e),
          onLongPress: () async {
            final added = await PlatformBridge.toggleFavoriteEmoji(e);
            setState(() {
              if (added) {
                _favorites = [e, ..._favorites];
              } else {
                _favorites = _favorites.where((x) => x != e).toList();
              }
            });
          },
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: Theme.of(context).colorScheme.surfaceContainerHighest,
              borderRadius: BorderRadius.circular(12),
              border: isFav ? Border.all(color: Theme.of(context).colorScheme.primary) : null,
            ),
            child: Text(e, style: const TextStyle(fontSize: 24)),
          ),
        );
      }).toList(),
    );
  }

  Widget _comboWrap(List<String> list, {bool removable = false}) {
    if (list.isEmpty) {
      return const Text('No custom combinations yet.');
    }
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: list.map((combo) {
        return InputChip(
          label: Text(combo, style: const TextStyle(fontSize: 18)),
          onPressed: () => _copy(combo),
          onDeleted: removable
              ? () async {
                  final updated = _customCombos.where((c) => c != combo).toList();
                  await PlatformBridge.saveCustomEmojiCombos(updated);
                  setState(() => _customCombos = updated);
                }
              : null,
        );
      }).toList(),
    );
  }
}
