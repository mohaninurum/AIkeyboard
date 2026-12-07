import 'package:flutter/material.dart';
import '../models/keyboard_settings.dart';
import '../services/gif_api_service.dart';
import '../services/platform_bridge.dart';

class GifHubScreen extends StatefulWidget {
  const GifHubScreen({super.key});

  @override
  State<GifHubScreen> createState() => _GifHubScreenState();
}

class _GifHubScreenState extends State<GifHubScreen> {
  KeyboardSettings _settings = const KeyboardSettings();
  String _selectedCategory = 'Trending';
  List<GifMediaItem> _items = [];
  Set<String> _favorites = {};
  List<String> _recent = [];
  Map<String, int> _usageCounts = {};
  bool _loading = true;
  bool _searching = false;

  final _searchCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final s = await PlatformBridge.getSettings();
    final gifData = await PlatformBridge.getGifData();
    if (!mounted) return;

    final favs = (gifData['favorites'] as List?)?.map((e) => e.toString()).toSet() ?? {};
    final rec = (gifData['recent'] as List?)?.map((e) => e.toString()).toList() ?? [];
    final countsRaw = gifData['usageCounts'] as Map?;
    final counts = <String, int>{};
    countsRaw?.forEach((k, v) {
      if (v is num) counts[k.toString()] = v.toInt();
    });

    setState(() {
      _settings = s;
      _favorites = favs;
      _recent = rec;
      _usageCounts = counts;
      _loading = false;
    });
    _applyCategory(_selectedCategory);
  }

  void _applyCategory(String category) {
    setState(() {
      _selectedCategory = category;
      _searchCtrl.clear();
    });

    final all = GifApiService.curatedCatalog;
    List<GifMediaItem> filtered;
    switch (category) {
      case 'Trending':
        filtered = all.where((e) => !e.isSticker && (e.category == 'Trending' || e.category == 'Reactions')).toList();
      case 'Most Used':
        final sorted = _usageCounts.entries.toList()..sort((a, b) => b.value.compareTo(a.value));
        if (sorted.isEmpty) {
          filtered = all.where((e) => !e.isSticker).take(8).toList();
        } else {
          filtered = sorted.map((e) {
            return all.firstWhere(
              (item) => item.url == e.key,
              orElse: () => GifMediaItem(id: e.key, url: e.key, title: 'Used GIF', category: 'Most Used', tags: const []),
            );
          }).toList();
        }
      case 'Recent':
        filtered = _recent
            .map((url) => all.firstWhere(
                  (item) => item.url == url,
                  orElse: () => GifMediaItem(id: url, url: url, title: 'Recent GIF', category: 'Recent', tags: const []),
                ))
            .toList();
      case 'Favorites':
        filtered = _favorites
            .map((url) => all.firstWhere(
                  (item) => item.url == url,
                  orElse: () => GifMediaItem(id: url, url: url, title: 'Favorite GIF', category: 'Favorites', tags: const []),
                ))
            .toList();
      case 'For You':
        final favCats = all.where((e) => _favorites.contains(e.url) || (_usageCounts[e.url] ?? 0) > 0).map((e) => e.category).toSet();
        filtered = List.of(all.where((e) => !e.isSticker));
        if (favCats.isNotEmpty) {
          filtered.sort((a, b) {
            final sa = (_usageCounts[a.url] ?? 0) * 3 + (favCats.contains(a.category) ? 5 : 0);
            final sb = (_usageCounts[b.url] ?? 0) * 3 + (favCats.contains(b.category) ? 5 : 0);
            return sb.compareTo(sa);
          });
        }
      case 'Stickers':
        filtered = all.where((e) => e.isSticker).toList();
      default:
        filtered = all.where((e) => e.category == category).toList();
    }
    setState(() => _items = filtered);
  }

  Future<void> _runSearch(String query) async {
    setState(() => _searching = true);
    final results = await GifApiService.search(query, _settings);
    if (!mounted) return;
    setState(() {
      _searching = false;
      _items = results;
    });
  }

  void _openApiKeyDialog() {
    final giphyCtrl = TextEditingController(text: _settings.giphyApiKey);
    final tenorCtrl = TextEditingController(text: _settings.tenorApiKey);
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('GIF Search API Keys'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Text('Optional: add a GIPHY or Tenor API key to unlock live search across millions of GIFs in the keyboard & app.'),
            const SizedBox(height: 12),
            TextField(controller: giphyCtrl, decoration: const InputDecoration(labelText: 'GIPHY API Key')),
            const SizedBox(height: 8),
            TextField(controller: tenorCtrl, decoration: const InputDecoration(labelText: 'Tenor API Key')),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancel')),
          FilledButton(
            onPressed: () async {
              final updated = _settings.copyWith(
                giphyApiKey: giphyCtrl.text.trim(),
                tenorApiKey: tenorCtrl.text.trim(),
              );
              await PlatformBridge.updateSettings(updated.toMap());
              if (!mounted) return;
              setState(() => _settings = updated);
              if (ctx.mounted) Navigator.pop(ctx);
            },
            child: const Text('Save'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('GIFs, Memes & Stickers'),
        actions: [
          IconButton(
            icon: const Icon(Icons.key),
            tooltip: 'Configure GIPHY/Tenor API Key',
            onPressed: _openApiKeyDialog,
          ),
        ],
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : Column(
              children: [
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                  child: TextField(
                    controller: _searchCtrl,
                    textInputAction: TextInputAction.search,
                    onSubmitted: _runSearch,
                    decoration: InputDecoration(
                      hintText: 'Search funny, savage, reaction, birthday GIFs...',
                      prefixIcon: const Icon(Icons.search),
                      suffixIcon: _searchCtrl.text.isNotEmpty
                          ? IconButton(
                              icon: const Icon(Icons.clear),
                              onPressed: () => _applyCategory(_selectedCategory),
                            )
                          : null,
                      border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
                    ),
                  ),
                ),
                SizedBox(
                  height: 44,
                  child: ListView.separated(
                    scrollDirection: Axis.horizontal,
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    itemCount: GifApiService.gifCategories.length,
                    separatorBuilder: (_, _) => const SizedBox(width: 8),
                    itemBuilder: (_, idx) {
                      final cat = GifApiService.gifCategories[idx];
                      return ChoiceChip(
                        label: Text(cat),
                        selected: _searchCtrl.text.isEmpty && _selectedCategory == cat,
                        onSelected: (_) => _applyCategory(cat),
                      );
                    },
                  ),
                ),
                const SizedBox(height: 8),
                if (_searching) const LinearProgressIndicator(),
                Expanded(
                  child: _items.isEmpty
                      ? Center(
                          child: Text(
                            _selectedCategory == 'Favorites'
                                ? 'Tap the heart on any GIF to save it to Favorites.'
                                : 'No GIFs found. Try another keyword or category.',
                            textAlign: TextAlign.center,
                          ),
                        )
                      : GridView.builder(
                          padding: const EdgeInsets.all(12),
                          gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                            crossAxisCount: 2,
                            crossAxisSpacing: 10,
                            mainAxisSpacing: 10,
                            childAspectRatio: 1.15,
                          ),
                          itemCount: _items.length,
                          itemBuilder: (_, idx) {
                            final item = _items[idx];
                            final isFav = _favorites.contains(item.url);
                            return ClipRRect(
                              borderRadius: BorderRadius.circular(14),
                              child: Stack(
                                fit: StackFit.expand,
                                children: [
                                  Image.network(
                                    item.url,
                                    fit: item.isSticker ? BoxFit.contain : BoxFit.cover,
                                    loadingBuilder: (_, child, progress) {
                                      if (progress == null) return child;
                                      return const Center(child: CircularProgressIndicator(strokeWidth: 2));
                                    },
                                    errorBuilder: (_, _, _) => const Center(
                                      child: Icon(Icons.broken_image_outlined, size: 32),
                                    ),
                                  ),
                                  Positioned(
                                    left: 0,
                                    right: 0,
                                    bottom: 0,
                                    child: Container(
                                      color: Colors.black54,
                                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                                      child: Row(
                                        children: [
                                          Expanded(
                                            child: Text(
                                              item.title,
                                              maxLines: 1,
                                              overflow: TextOverflow.ellipsis,
                                              style: const TextStyle(color: Colors.white, fontSize: 12),
                                            ),
                                          ),
                                          InkWell(
                                            onTap: () async {
                                              await PlatformBridge.copyToClipboard(item.url);
                                              await PlatformBridge.recordGifUse(item.url);
                                              if (!context.mounted) return;
                                              ScaffoldMessenger.of(context).showSnackBar(
                                                const SnackBar(
                                                  content: Text('GIF link copied! Or send directly from keyboard GIF tab.'),
                                                  duration: Duration(seconds: 1),
                                                ),
                                              );
                                            },
                                            child: const Padding(
                                              padding: EdgeInsets.all(4),
                                              child: Icon(Icons.copy, color: Colors.white, size: 16),
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                  ),
                                  Positioned(
                                    top: 6,
                                    right: 6,
                                    child: CircleAvatar(
                                      radius: 16,
                                      backgroundColor: Colors.black54,
                                      child: IconButton(
                                        padding: EdgeInsets.zero,
                                        icon: Icon(
                                          isFav ? Icons.favorite : Icons.favorite_border,
                                          color: isFav ? Colors.redAccent : Colors.white,
                                          size: 18,
                                        ),
                                        onPressed: () async {
                                          final added = await PlatformBridge.toggleFavoriteGif(item.url);
                                          setState(() {
                                            if (added) {
                                              _favorites.add(item.url);
                                            } else {
                                              _favorites.remove(item.url);
                                            }
                                          });
                                        },
                                      ),
                                    ),
                                  ),
                                ],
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
