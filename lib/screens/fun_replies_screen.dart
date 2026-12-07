import 'package:flutter/material.dart';
import '../data/fun_content.dart';
import '../services/platform_bridge.dart';

class FunRepliesScreen extends StatefulWidget {
  const FunRepliesScreen({super.key});

  @override
  State<FunRepliesScreen> createState() => _FunRepliesScreenState();
}

class _FunRepliesScreenState extends State<FunRepliesScreen> {
  String _selectedCat = kFunContentCategories.keys.first;
  String _query = '';

  @override
  Widget build(BuildContext context) {
    final items = _query.trim().isEmpty
        ? (kFunContentCategories[_selectedCat] ?? [])
        : kFunContentCategories.values
            .expand((list) => list)
            .where((line) => line.toLowerCase().contains(_query.trim().toLowerCase()))
            .toList();

    return Scaffold(
      appBar: AppBar(title: const Text('Fun, Savage & Wishes')),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 10, 16, 8),
            child: TextField(
              onChanged: (v) => setState(() => _query = v),
              decoration: InputDecoration(
                hintText: 'Search savage, birthday, flirty, captions, slang...',
                prefixIcon: const Icon(Icons.search),
                border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
              ),
            ),
          ),
          SizedBox(
            height: 44,
            child: ListView.separated(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.symmetric(horizontal: 16),
              itemCount: kFunContentCategories.length,
              separatorBuilder: (_, _) => const SizedBox(width: 8),
              itemBuilder: (_, idx) {
                final cat = kFunContentCategories.keys.elementAt(idx);
                return ChoiceChip(
                  label: Text(cat),
                  selected: _query.trim().isEmpty && _selectedCat == cat,
                  onSelected: (_) => setState(() {
                    _query = '';
                    _selectedCat = cat;
                  }),
                );
              },
            ),
          ),
          const SizedBox(height: 8),
          Expanded(
            child: items.isEmpty
                ? const Center(child: Text('No matching replies found.'))
                : ListView.builder(
                    padding: const EdgeInsets.all(14),
                    itemCount: items.length,
                    itemBuilder: (_, idx) {
                      final line = items[idx];
                      return Card(
                        margin: const EdgeInsets.only(bottom: 10),
                        child: ListTile(
                          title: Text(line),
                          trailing: IconButton(
                            icon: const Icon(Icons.copy),
                            onPressed: () async {
                              await PlatformBridge.copyToClipboard(line);
                              if (!context.mounted) return;
                              ScaffoldMessenger.of(context).showSnackBar(
                                const SnackBar(
                                  content: Text('Copied! Also available directly in the keyboard 💬 tab.'),
                                  duration: Duration(seconds: 1),
                                ),
                              );
                            },
                          ),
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
