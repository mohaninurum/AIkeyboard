import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/keyboard_settings.dart';

enum AiStudioMode {
  smartReply,
  fixGrammar,
  rewriteTone,
  translate,
  shorten,
  expand,
  messageGenerator,
  toneChanger,
  emojiSuggest,
}

class AiResult {
  final List<String> suggestions;
  final bool usedCloud;
  final String statusNote;

  const AiResult({
    required this.suggestions,
    required this.usedCloud,
    required this.statusNote,
  });
}

class AiService {
  static final _cardRegex = RegExp(r'\b(?:\d[ -]*?){13,19}\b');
  static final _keyRegex = RegExp(r'\b(?:sk-[A-Za-z0-9]{16,}|AIza[0-9A-Za-z\-_]{20,})\b');

  static bool containsSensitiveInfo(String text) {
    if (_cardRegex.hasMatch(text) || _keyRegex.hasMatch(text)) return true;
    final lower = text.toLowerCase();
    if ((lower.contains('cvv') || lower.contains('password') || lower.contains('pin')) &&
        text.contains(RegExp(r'\d'))) {
      return true;
    }
    return false;
  }

  static Future<AiResult> run({
    required AiStudioMode mode,
    required String input,
    required KeyboardSettings settings,
    String option = '',
  }) async {
    if (containsSensitiveInfo(input)) {
      return const AiResult(
        suggestions: [],
        usedCloud: false,
        statusNote: 'Blocked by Privacy Shield: sensitive payment or password details detected.',
      );
    }

    final canCloud = !settings.incognitoMode &&
        settings.aiCloudEnabled &&
        settings.aiProvider != 'offline' &&
        settings.aiApiKey.trim().isNotEmpty;

    if (!canCloud) {
      return AiResult(
        suggestions: _runOffline(mode, input, option),
        usedCloud: false,
        statusNote: settings.incognitoMode
            ? 'Incognito Mode active — Offline Smart AI used'
            : 'Offline Smart Engine (configure API key above for Cloud AI)',
      );
    }

    try {
      final prompt = _buildPrompt(mode, input, option);
      final raw = await _callProvider(settings, prompt);
      final parsed = _parseArray(raw);
      if (parsed.isNotEmpty) {
        return AiResult(
          suggestions: parsed,
          usedCloud: true,
          statusNote: 'Powered by ${settings.aiProvider.toUpperCase()}',
        );
      }
    } catch (e) {
      return AiResult(
        suggestions: _runOffline(mode, input, option),
        usedCloud: false,
        statusNote: 'Offline fallback (API error: $e)',
      );
    }

    return AiResult(
      suggestions: _runOffline(mode, input, option),
      usedCloud: false,
      statusNote: 'Offline fallback',
    );
  }

  static String _buildPrompt(AiStudioMode mode, String text, String option) {
    switch (mode) {
      case AiStudioMode.smartReply:
        return 'Return ONLY a JSON array of 3 smart, natural replies to: "$text"';
      case AiStudioMode.fixGrammar:
        return 'Fix spelling, grammar, and punctuation. Return ONLY a JSON array with 1-2 corrected versions of: "$text"';
      case AiStudioMode.rewriteTone:
      case AiStudioMode.toneChanger:
        return 'Rewrite this in a $option tone. Return ONLY a JSON array of 3 variations: "$text"';
      case AiStudioMode.translate:
        return 'Translate this accurately to $option. Return ONLY a JSON array with the translated text: "$text"';
      case AiStudioMode.shorten:
        return 'Make this message concise and shorter. Return ONLY a JSON array of 2 versions: "$text"';
      case AiStudioMode.expand:
        return 'Expand this short text into 2 complete, well-written messages. Return ONLY a JSON array: "$text"';
      case AiStudioMode.messageGenerator:
        return 'Generate 3 ready-to-send $option messages for this topic: "$text". Return ONLY a JSON array.';
      case AiStudioMode.emojiSuggest:
        return 'Suggest 3 relevant emoji combinations for: "$text". Return ONLY a JSON array of emoji strings.';
    }
  }

  static Future<String> _callProvider(KeyboardSettings s, String prompt) async {
    if (s.aiProvider == 'gemini') {
      final model = s.aiModel.trim().isEmpty ? 'gemini-2.0-flash' : s.aiModel.trim();
      final uri = Uri.parse(
        'https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${s.aiApiKey.trim()}',
      );
      final resp = await http
          .post(
            uri,
            headers: {'Content-Type': 'application/json'},
            body: jsonEncode({
              'contents': [
                {
                  'parts': [
                    {'text': prompt}
                  ]
                }
              ]
            }),
          )
          .timeout(const Duration(seconds: 12));
      if (resp.statusCode < 200 || resp.statusCode >= 300) {
        throw Exception('HTTP ${resp.statusCode}');
      }
      final data = jsonDecode(resp.body) as Map<String, dynamic>;
      return data['candidates'][0]['content']['parts'][0]['text'].toString();
    }

    final url = s.aiProvider == 'groq'
        ? 'https://api.groq.com/openai/v1/chat/completions'
        : (s.aiBaseUrl.trim().isNotEmpty ? s.aiBaseUrl.trim() : 'https://api.openai.com/v1/chat/completions');
    final model = s.aiModel.trim().isNotEmpty
        ? s.aiModel.trim()
        : (s.aiProvider == 'groq' ? 'llama-3.1-8b-instant' : 'gpt-4o-mini');

    final resp = await http
        .post(
          Uri.parse(url),
          headers: {
            'Content-Type': 'application/json',
            'Authorization': 'Bearer ${s.aiApiKey.trim()}',
          },
          body: jsonEncode({
            'model': model,
            'temperature': 0.7,
            'messages': [
              {'role': 'system', 'content': 'Reply strictly with a JSON array of strings.'},
              {'role': 'user', 'content': prompt},
            ],
          }),
        )
        .timeout(const Duration(seconds: 12));

    if (resp.statusCode < 200 || resp.statusCode >= 300) {
      throw Exception('HTTP ${resp.statusCode}');
    }
    final data = jsonDecode(resp.body) as Map<String, dynamic>;
    return data['choices'][0]['message']['content'].toString();
  }

  static List<String> _parseArray(String raw) {
    final cleaned = raw
        .trim()
        .replaceAll('```json', '')
        .replaceAll('```', '')
        .trim();
    try {
      final decoded = jsonDecode(cleaned);
      if (decoded is List) {
        return decoded.map((e) => e.toString().trim()).where((s) => s.isNotEmpty).toList();
      }
    } catch (_) {}
    return cleaned
        .split('\n')
        .map((l) => l.trim().replaceFirst(RegExp(r'^[\d\-\*\.\)]+\s*'), ''))
        .where((l) => l.isNotEmpty)
        .take(4)
        .toList();
  }

  static List<String> _runOffline(AiStudioMode mode, String raw, String option) {
    final text = raw.trim();
    switch (mode) {
      case AiStudioMode.fixGrammar:
        return [_fixGrammarOffline(text)];
      case AiStudioMode.smartReply:
        return _smartRepliesOffline(text);
      case AiStudioMode.rewriteTone:
      case AiStudioMode.toneChanger:
        return _rewriteToneOffline(text, option.isEmpty ? 'Friendly' : option);
      case AiStudioMode.translate:
        return [_translateOffline(text, option.isEmpty ? 'Hindi' : option)];
      case AiStudioMode.shorten:
        if (text.isEmpty) return [];
        final stripped = text
            .replaceAll(RegExp(r'\b(actually|basically|literally|just|really|very)\b', caseSensitive: false), '')
            .replaceAll(RegExp(r'\s+'), ' ')
            .trim();
        final words = stripped.split(' ');
        final short2 = words.length > 9 ? '${words.take(8).join(' ')}...' : stripped;
        return {stripped, short2}.toList();
      case AiStudioMode.expand:
        if (text.isEmpty) return [];
        return [
          'Hi! Just wanted to share an update about "$text". Let me know your thoughts whenever you get a moment.',
          'Hey there! Hope your day is going great. Regarding $text — I would love to catch up and finalize the details soon.',
        ];
      case AiStudioMode.messageGenerator:
        final app = option.isEmpty ? 'WhatsApp' : option;
        final topic = text.isEmpty ? 'catching up' : text;
        return [
          '[$app] Hey! Quick message regarding $topic 😊 Let me know when you are free!',
          '[$app] Hi! Hope you are doing well — wanted to check in on $topic 👍',
          '[$app] Hey there! Let’s sync up on $topic soon ✨',
        ];
      case AiStudioMode.emojiSuggest:
        return _emojiSuggestOffline(text);
    }
  }

  static String _fixGrammarOffline(String input) {
    if (input.isEmpty) return '';
    var out = input.replaceAll(RegExp(r'\s+'), ' ').trim();
    const fixes = {
      'im': "I'm",
      'dont': "don't",
      'cant': "can't",
      'wont': "won't",
      'didnt': "didn't",
      'ive': "I've",
      'youre': "you're",
      'teh': 'the',
      'recieve': 'receive',
      'tommorow': 'tomorrow',
      'definately': 'definitely',
      'becuase': 'because',
      'plz': 'please',
      'thx': 'thanks',
      'u': 'you',
    };
    fixes.forEach((k, v) {
      out = out.replaceAll(RegExp('\\b$k\\b', caseSensitive: false), v);
    });
    out = out.replaceAll(RegExp(r'\bi\b'), 'I');
    out = out[0].toUpperCase() + out.substring(1);
    if (!out.endsWith('.') && !out.endsWith('!') && !out.endsWith('?')) {
      out = '$out.';
    }
    return out;
  }

  static List<String> _smartRepliesOffline(String text) {
    final l = text.toLowerCase();
    if (l.contains('how are') || l.contains('kaise')) {
      return [
        "Doing great! How about you? 😊",
        "All good here! What's up?",
        "Great, thanks for asking! ✨",
      ];
    }
    if (l.contains('thank')) {
      return ["You're welcome! 😊", "Anytime! 🙌", "Happy to help!"];
    }
    if (l.contains('sorry') || l.contains('late')) {
      return ["No worries at all! 👍", "Totally fine, take your time!", "All good 😊"];
    }
    if (l.contains('birthday') || l.contains('bday')) {
      return ["Thank you so much! 🥳🎂", "Means a lot! ❤️", "Let's celebrate soon! 🎉"];
    }
    return [
      "Sounds great! 👍",
      "Got it, thanks for the update! ✨",
      "Let me check and get back to you shortly 😊",
    ];
  }

  static List<String> _rewriteToneOffline(String input, String tone) {
    final clean = _fixGrammarOffline(input).replaceFirst(RegExp(r'\.$'), '');
    if (clean.isEmpty) return [];
    switch (tone.toLowerCase()) {
      case 'professional':
      case 'formal':
        return [
          'Hello, $clean. Please let me know your thoughts at your convenience.',
          'Kindly note that $clean. Thank you for your time and support.',
        ];
      case 'casual':
        return ['Hey! Just a heads up — $clean 👍', 'Yo, $clean 😊'];
      case 'funny':
      case 'savage':
        return ['Plot twist: $clean 😂💀', 'Not to be dramatic, but $clean 👀🔥'];
      default:
        return ['Hey! 😊 $clean ✨', 'Just wanted to share: $clean 💛'];
    }
  }

  static String _translateOffline(String input, String lang) {
    const map = {
      'hindi': {
        'hello': 'नमस्ते',
        'how are you': 'आप कैसे हैं?',
        'good morning': 'सुप्रभात!',
        'good night': 'शुभ रात्रि!',
        'thank you': 'धन्यवाद!',
      },
      'spanish': {
        'hello': '¡Hola!',
        'how are you': '¿Cómo estás?',
        'good morning': '¡Buenos días!',
        'thank you': '¡Muchas gracias!',
      },
      'french': {
        'hello': 'Bonjour !',
        'how are you': 'Comment allez-vous ?',
        'thank you': 'Merci beaucoup !',
      },
    };
    final hit = map[lang.toLowerCase()]?[input.toLowerCase().trim()];
    if (hit != null) return hit;
    return '[$lang] $input (Add an AI API key above for full neural translation)';
  }

  static List<String> _emojiSuggestOffline(String text) {
    final l = text.toLowerCase();
    if (l.contains('love') || l.contains('miss')) return ['❤️🫶✨', '😍💕🥰', '💖😘'];
    if (l.contains('birthday') || l.contains('party')) return ['🎂🥳🎉', '🎁🎈✨', '🥂🎊'];
    if (l.contains('funny') || l.contains('lol') || l.contains('haha')) return ['😂💀🤣', '😭😂🔥', '🤡👀'];
    if (l.contains('work') || l.contains('meeting')) return ['💻☕⚡', '🤝📈✅', '🚀💼'];
    return ['✨🔥💯', '😊👍🌟', '🫶🎉✨'];
  }
}
