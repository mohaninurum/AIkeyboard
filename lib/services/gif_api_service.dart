import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/keyboard_settings.dart';

class GifApiService {
  static const List<String> gifCategories = [
    'For You',
    'Trending',
    'Most Used',
    'Funny',
    'Reactions',
    'Savage',
    'Love',
    'Friendship',
    'Attitude',
    'Memes',
    'Festival',
    'Stickers',
    'Recent',
    'Favorites',
  ];

  static const List<GifMediaItem> curatedCatalog = [
    GifMediaItem(id: 'g1', url: 'https://media.giphy.com/media/JIX9t2j0ZTN9S/giphy.gif', title: 'Cat Typing Fast', category: 'Trending', tags: ['cat', 'typing', 'work', 'funny', 'meme']),
    GifMediaItem(id: 'g2', url: 'https://media.giphy.com/media/13CoXDiaCcCoyk/giphy.gif', title: 'Shaq Shimmy', category: 'Funny', tags: ['dance', 'happy', 'funny', 'comedy', 'party']),
    GifMediaItem(id: 'g3', url: 'https://media.giphy.com/media/l3vR4CdLInXOhr3O0/giphy.gif', title: 'Interstellar Cry', category: 'Reactions', tags: ['cry', 'emotional', 'sad', 'reaction']),
    GifMediaItem(id: 'g4', url: 'https://media.giphy.com/media/26AHONQ79FdWZhAI0/giphy.gif', title: 'Mind Blown', category: 'Reactions', tags: ['mind', 'blown', 'wow', 'shock', 'trending']),
    GifMediaItem(id: 'g5', url: 'https://media.giphy.com/media/3o7TKSjRrfIPjeiVyM/giphy.gif', title: 'Shocked Reaction', category: 'Reactions', tags: ['omg', 'shock', 'reaction', 'viral']),
    GifMediaItem(id: 'g6', url: 'https://media.giphy.com/media/xT0xeJpnrWC4XWblWQ/giphy.gif', title: 'Popcorn Watching', category: 'Memes', tags: ['popcorn', 'drama', 'watching', 'meme']),
    GifMediaItem(id: 'g7', url: 'https://media.giphy.com/media/10JhviFuU2gWD6/giphy.gif', title: 'Laughing Hard', category: 'Funny', tags: ['laugh', 'lol', 'haha', 'comedy', 'funny']),
    GifMediaItem(id: 'g8', url: 'https://media.giphy.com/media/ZqlvCTNHpqrio/giphy.gif', title: 'Minions Laughing', category: 'Funny', tags: ['laugh', 'minions', 'haha', 'funny']),
    GifMediaItem(id: 'g9', url: 'https://media.giphy.com/media/3oz8xIsloV7zOmt81G/giphy.gif', title: 'Thank You Claps', category: 'Trending', tags: ['thanks', 'clap', 'respect']),
    GifMediaItem(id: 'g10', url: 'https://media.giphy.com/media/l0MYt5jPR6QX5pnqM/giphy.gif', title: 'Celebration Dance', category: 'Festival', tags: ['party', 'celebrate', 'birthday', 'festival']),
    GifMediaItem(id: 'g11', url: 'https://media.giphy.com/media/g5R9dok94mrIvplmZd/giphy.gif', title: 'Happy Birthday', category: 'Festival', tags: ['birthday', 'bday', 'cake', 'wish']),
    GifMediaItem(id: 'g12', url: 'https://media.giphy.com/media/26u4cqiYI30juCOGY/giphy.gif', title: 'Winner Trophy', category: 'Trending', tags: ['win', 'trophy', 'congrats', 'best']),
    GifMediaItem(id: 'g13', url: 'https://media.giphy.com/media/3o7btPCcdNniyf0ArS/giphy.gif', title: 'Math Confused', category: 'Memes', tags: ['confused', 'what', 'math', 'meme']),
    GifMediaItem(id: 'g14', url: 'https://media.giphy.com/media/5xtDarqlsEW6F7F14Fq/giphy.gif', title: 'Mic Drop', category: 'Savage', tags: ['savage', 'mic drop', 'attitude', 'boss', 'roast']),
    GifMediaItem(id: 'g15', url: 'https://media.giphy.com/media/62PP2yEIAZF6g/giphy.gif', title: 'Deal With It', category: 'Attitude', tags: ['attitude', 'cool', 'deal with it', 'swag', 'savage']),
    GifMediaItem(id: 'g16', url: 'https://media.giphy.com/media/3oEduOnl5IHM5NRodO/giphy.gif', title: 'Sarcastic Clap', category: 'Savage', tags: ['sarcastic', 'savage', 'clap', 'roast']),
    GifMediaItem(id: 'g17', url: 'https://media.giphy.com/media/l0HlvtIPzPdt2usKs/giphy.gif', title: 'Side Eye Sip', category: 'Attitude', tags: ['attitude', 'tea', 'sarcastic']),
    GifMediaItem(id: 'g18', url: 'https://media.giphy.com/media/3o6Zt481isNVuQI1l6/giphy.gif', title: 'Thumbs Up Cat', category: 'Reactions', tags: ['ok', 'yes', 'thumbs up', 'good']),
    GifMediaItem(id: 'g19', url: 'https://media.giphy.com/media/l4pTdcifPZLpDjL1e/giphy.gif', title: 'Sending Love Heart', category: 'Love', tags: ['love', 'heart', 'miss', 'kiss', 'hug']),
    GifMediaItem(id: 'g20', url: 'https://media.giphy.com/media/3oriO0OEd9QIDdllqo/giphy.gif', title: 'Cute Cat Hug', category: 'Love', tags: ['love', 'hug', 'cute', 'cat']),
    GifMediaItem(id: 'g21', url: 'https://media.giphy.com/media/VbawWIGNtKYwOFXF7U/giphy.gif', title: 'Best Friends Hug', category: 'Friendship', tags: ['friend', 'friendship', 'hug', 'bestie']),
    GifMediaItem(id: 'g22', url: 'https://media.giphy.com/media/l3q2FnW3yZRJVZH2g/giphy.gif', title: 'Bro Fist Bump', category: 'Friendship', tags: ['bro', 'friend', 'friendship', 'respect']),
    GifMediaItem(id: 'g23', url: 'https://media.giphy.com/media/26BRv0ThflsHCqDrG/giphy.gif', title: 'Heart Eyes', category: 'Love', tags: ['love', 'crush', 'flirt', 'heart']),
    GifMediaItem(id: 'g24', url: 'https://media.giphy.com/media/10dU7AN7xsi1I4/giphy.gif', title: 'Fireworks Festival', category: 'Festival', tags: ['festival', 'diwali', 'new year', 'fireworks']),
    // Stickers
    GifMediaItem(id: 's1', url: 'https://media.giphy.com/media/fxsqOYnIMEefC/giphy.gif', title: 'Party Parrot Sticker', category: 'Stickers', tags: ['party', 'dance', 'sticker'], isSticker: true),
    GifMediaItem(id: 's2', url: 'https://media.giphy.com/media/3o7abKhOpu0NwenH3O/giphy.gif', title: 'Ok Cool Sticker', category: 'Stickers', tags: ['ok', 'cool', 'sticker'], isSticker: true),
    GifMediaItem(id: 's3', url: 'https://media.giphy.com/media/l0MYEqEzwMWFCg8rm/giphy.gif', title: 'Haha Sticker', category: 'Stickers', tags: ['haha', 'lol', 'funny', 'sticker'], isSticker: true),
    GifMediaItem(id: 's4', url: 'https://media.giphy.com/media/26xBwdIuRJiAIqHwA/giphy.gif', title: 'Love Heart Sticker', category: 'Stickers', tags: ['love', 'heart', 'sticker'], isSticker: true),
    GifMediaItem(id: 's5', url: 'https://media.giphy.com/media/xT5LMHxhOfscxPfIfm/giphy.gif', title: 'Celebration Sticker', category: 'Stickers', tags: ['celebrate', 'win', 'sticker'], isSticker: true),
    GifMediaItem(id: 's6', url: 'https://media.giphy.com/media/3o6ozvv0zsJskzOCbu/giphy.gif', title: 'ROFL Sticker', category: 'Stickers', tags: ['rofl', 'laugh', 'sticker'], isSticker: true),
  ];

  static Future<List<GifMediaItem>> search(String query, KeyboardSettings settings) async {
    final q = query.trim().toLowerCase();
    final local = curatedCatalog.where((item) {
      if (q.isEmpty) return true;
      return item.title.toLowerCase().contains(q) ||
          item.category.toLowerCase().contains(q) ||
          item.tags.any((t) => t.contains(q));
    }).toList();

    if (q.isEmpty || (settings.giphyApiKey.trim().isEmpty && settings.tenorApiKey.trim().isEmpty)) {
      return local;
    }

    try {
      final remote = settings.giphyApiKey.trim().isNotEmpty
          ? await _searchGiphy(q, settings.giphyApiKey.trim())
          : await _searchTenor(q, settings.tenorApiKey.trim());
      final seen = <String>{};
      return [...remote, ...local].where((e) => seen.add(e.url)).toList();
    } catch (_) {
      return local;
    }
  }

  static Future<List<GifMediaItem>> _searchGiphy(String query, String key) async {
    final uri = Uri.parse(
      'https://api.giphy.com/v1/gifs/search?api_key=$key&q=${Uri.encodeComponent(query)}&limit=18&rating=pg-13',
    );
    final resp = await http.get(uri).timeout(const Duration(seconds: 8));
    if (resp.statusCode != 200) return [];
    final json = jsonDecode(resp.body) as Map<String, dynamic>;
    final data = (json['data'] as List?) ?? [];
    return data.map((e) {
      final imgs = e['images'] as Map<String, dynamic>;
      final fixed = (imgs['fixed_height'] ?? imgs['original']) as Map<String, dynamic>;
      return GifMediaItem(
        id: e['id']?.toString() ?? '',
        url: fixed['url']?.toString() ?? '',
        title: e['title']?.toString() ?? 'GIF',
        category: 'Search',
        tags: const [],
      );
    }).where((item) => item.url.isNotEmpty).toList();
  }

  static Future<List<GifMediaItem>> _searchTenor(String query, String key) async {
    final uri = Uri.parse(
      'https://tenor.googleapis.com/v2/search?q=${Uri.encodeComponent(query)}&key=$key&limit=18',
    );
    final resp = await http.get(uri).timeout(const Duration(seconds: 8));
    if (resp.statusCode != 200) return [];
    final json = jsonDecode(resp.body) as Map<String, dynamic>;
    final results = (json['results'] as List?) ?? [];
    return results.map((e) {
      final media = e['media_formats'] as Map<String, dynamic>;
      final gif = (media['tinygif'] ?? media['gif']) as Map<String, dynamic>;
      return GifMediaItem(
        id: e['id']?.toString() ?? '',
        url: gif['url']?.toString() ?? '',
        title: e['content_description']?.toString() ?? 'GIF',
        category: 'Search',
        tags: const [],
      );
    }).where((item) => item.url.isNotEmpty).toList();
  }
}
