import 'package:flutter/material.dart';

class KeyboardSettings {
  final String theme;
  final bool useCustomTheme;
  final String customBgColor;
  final String customBgGradientEnd;
  final bool useGradientBg;
  final String customKeyBgColor;
  final String customKeyTextColor;
  final String customBorderColor;
  final String customGlowColor;
  final double keyCornerRadiusDp;
  final double keyBorderWidthDp;
  final double keySpacingDp;
  final double keyboardHeightDp;
  final double keyTextSizeSp;
  final String fontStyle;
  final String customBgImagePath;
  final double bgImageDimAlpha;
  final bool neonWaveEnabled;
  final String waveStyle;
  final String waveColor1;
  final String waveColor2;
  final String waveColor3;
  final double waveDurationMs;
  final double waveRadiusDp;
  final double waveKeyOpacity;
  final bool customWaveEnabled;
  final String customWaveStyle;
  final String customWaveColor1;
  final String customWaveColor2;
  final String customWaveColor3;
  final double customWaveDurationMs;
  final double customWaveRadiusDp;
  final double customWaveKeyOpacity;
  final String sound;
  final bool soundEnabled;
  final double soundVolume;
  final bool hapticEnabled;
  final int hapticStrength;
  final bool showNumberRow;
  final String activeLanguage;
  final bool autoDetectLanguage;
  final List<String> enabledLanguages;
  final bool autoCorrectEnabled;
  final bool autoCapsEnabled;
  final bool nextWordPredictionEnabled;
  final bool swipeTypingEnabled;
  final bool emojiPredictionEnabled;
  final String aiProvider;
  final String aiApiKey;
  final String aiModel;
  final String aiBaseUrl;
  final String targetTranslateLang;
  final String giphyApiKey;
  final String tenorApiKey;
  final bool incognitoMode;
  final bool aiCloudEnabled;
  final bool clipboardCaptureEnabled;
  final bool learnFromTyping;
  final String appLanguage;
  final bool appLanguageChosen;

  const KeyboardSettings({
    this.theme = 'default_standard',
    this.useCustomTheme = false,
    this.customBgColor = '#0A0F1E',
    this.customBgGradientEnd = '#1C1033',
    this.useGradientBg = false,
    this.customKeyBgColor = '#182238',
    this.customKeyTextColor = '#FFFFFF',
    this.customBorderColor = '#335588',
    this.customGlowColor = '#00E5FF',
    this.keyCornerRadiusDp = 8.0,
    this.keyBorderWidthDp = 1.0,
    this.keySpacingDp = 2.5,
    this.keyboardHeightDp = 320.0,
    this.keyTextSizeSp = 19.0,
    this.fontStyle = 'sans',
    this.customBgImagePath = '',
    this.bgImageDimAlpha = 0.55,
    this.neonWaveEnabled = false,
    this.waveStyle = 'radial',
    this.waveColor1 = '#00F5FF',
    this.waveColor2 = '#7B61FF',
    this.waveColor3 = '#FF2CF5',
    this.waveDurationMs = 800.0,
    this.waveRadiusDp = 145.0,
    this.waveKeyOpacity = 0.72,
    this.customWaveEnabled = false,
    this.customWaveStyle = 'radial',
    this.customWaveColor1 = '#00E5FF',
    this.customWaveColor2 = '#7B61FF',
    this.customWaveColor3 = '#FF2CF5',
    this.customWaveDurationMs = 750.0,
    this.customWaveRadiusDp = 140.0,
    this.customWaveKeyOpacity = 0.78,
    this.sound = 'default',
    this.soundEnabled = true,
    this.soundVolume = 1.0,
    this.hapticEnabled = true,
    this.hapticStrength = 2,
    this.showNumberRow = true,
    this.activeLanguage = 'en_IN',
    this.autoDetectLanguage = true,
    this.enabledLanguages = const ['en_IN', 'hinglish', 'hi_IN'],
    this.autoCorrectEnabled = true,
    this.autoCapsEnabled = true,
    this.nextWordPredictionEnabled = true,
    this.swipeTypingEnabled = true,
    this.emojiPredictionEnabled = true,
    this.aiProvider = 'offline',
    this.aiApiKey = '',
    this.aiModel = 'gemini-2.0-flash',
    this.aiBaseUrl = '',
    this.targetTranslateLang = 'Hindi',
    this.giphyApiKey = '',
    this.tenorApiKey = '',
    this.incognitoMode = false,
    this.aiCloudEnabled = true,
    this.clipboardCaptureEnabled = true,
    this.learnFromTyping = true,
    this.appLanguage = 'en',
    this.appLanguageChosen = false,
  });

  factory KeyboardSettings.fromMap(Map<String, dynamic> m) {
    double toD(dynamic v, double fallback) =>
        v is num ? v.toDouble() : fallback;
    int toI(dynamic v, int fallback) => v is num ? v.toInt() : fallback;
    bool toB(dynamic v, bool fallback) => v is bool ? v : fallback;
    String toS(dynamic v, String fallback) => v is String ? v : fallback;

    return KeyboardSettings(
      theme: toS(m['theme'], 'default_standard'),
      useCustomTheme: toB(m['useCustomTheme'], false),
      customBgColor: toS(m['customBgColor'], '#0A0F1E'),
      customBgGradientEnd: toS(m['customBgGradientEnd'], '#1C1033'),
      useGradientBg: toB(m['useGradientBg'], false),
      customKeyBgColor: toS(m['customKeyBgColor'], '#182238'),
      customKeyTextColor: toS(m['customKeyTextColor'], '#FFFFFF'),
      customBorderColor: toS(m['customBorderColor'], '#335588'),
      customGlowColor: toS(m['customGlowColor'], '#00E5FF'),
      keyCornerRadiusDp: toD(m['keyCornerRadiusDp'], 8.0),
      keyBorderWidthDp: toD(m['keyBorderWidthDp'], 1.0),
      keySpacingDp: toD(m['keySpacingDp'], 2.5),
      keyboardHeightDp: toD(m['keyboardHeightDp'], 320.0),
      keyTextSizeSp: toD(m['keyTextSizeSp'], 19.0),
      fontStyle: toS(m['fontStyle'], 'sans'),
      customBgImagePath: toS(m['customBgImagePath'], ''),
      bgImageDimAlpha: toD(m['bgImageDimAlpha'], 0.55),
      neonWaveEnabled: toB(m['neonWaveEnabled'], false),
      waveStyle: toS(m['waveStyle'], 'radial'),
      waveColor1: toS(m['waveColor1'], '#00F5FF'),
      waveColor2: toS(m['waveColor2'], '#7B61FF'),
      waveColor3: toS(m['waveColor3'], '#FF2CF5'),
      waveDurationMs: toD(m['waveDurationMs'], 800.0),
      waveRadiusDp: toD(m['waveRadiusDp'], 145.0),
      waveKeyOpacity: toD(m['waveKeyOpacity'], 0.72),
      customWaveEnabled: toB(m['customWaveEnabled'], false),
      customWaveStyle: toS(m['customWaveStyle'], 'radial'),
      customWaveColor1: toS(m['customWaveColor1'], '#00E5FF'),
      customWaveColor2: toS(m['customWaveColor2'], '#7B61FF'),
      customWaveColor3: toS(m['customWaveColor3'], '#FF2CF5'),
      customWaveDurationMs: toD(m['customWaveDurationMs'], 750.0),
      customWaveRadiusDp: toD(m['customWaveRadiusDp'], 140.0),
      customWaveKeyOpacity: toD(m['customWaveKeyOpacity'], 0.78),
      sound: toS(m['sound'], 'default'),
      soundEnabled: toB(m['soundEnabled'], true),
      soundVolume: toD(m['soundVolume'], 1.0),
      hapticEnabled: toB(m['hapticEnabled'], true),
      hapticStrength: toI(m['hapticStrength'], 2),
      showNumberRow: toB(m['showNumberRow'], true),
      activeLanguage: toS(m['activeLanguage'], 'en_IN'),
      autoDetectLanguage: toB(m['autoDetectLanguage'], true),
      enabledLanguages: (m['enabledLanguages'] is List)
          ? (m['enabledLanguages'] as List).map((e) => e.toString()).toList()
          : const ['en_IN', 'hinglish', 'hi_IN'],
      autoCorrectEnabled: toB(m['autoCorrectEnabled'], true),
      autoCapsEnabled: toB(m['autoCapsEnabled'], true),
      nextWordPredictionEnabled: toB(m['nextWordPredictionEnabled'], true),
      swipeTypingEnabled: toB(m['swipeTypingEnabled'], true),
      emojiPredictionEnabled: toB(m['emojiPredictionEnabled'], true),
      aiProvider: toS(m['aiProvider'], 'offline'),
      aiApiKey: toS(m['aiApiKey'], ''),
      aiModel: toS(m['aiModel'], 'gemini-2.0-flash'),
      aiBaseUrl: toS(m['aiBaseUrl'], ''),
      targetTranslateLang: toS(m['targetTranslateLang'], 'Hindi'),
      giphyApiKey: toS(m['giphyApiKey'], ''),
      tenorApiKey: toS(m['tenorApiKey'], ''),
      incognitoMode: toB(m['incognitoMode'], false),
      aiCloudEnabled: toB(m['aiCloudEnabled'], true),
      clipboardCaptureEnabled: toB(m['clipboardCaptureEnabled'], true),
      learnFromTyping: toB(m['learnFromTyping'], true),
      appLanguage: toS(m['appLanguage'], 'en'),
      appLanguageChosen: toB(m['appLanguageChosen'], false),
    );
  }

  Map<String, dynamic> toMap() => {
        'theme': theme,
        'useCustomTheme': useCustomTheme,
        'customBgColor': customBgColor,
        'customBgGradientEnd': customBgGradientEnd,
        'useGradientBg': useGradientBg,
        'customKeyBgColor': customKeyBgColor,
        'customKeyTextColor': customKeyTextColor,
        'customBorderColor': customBorderColor,
        'customGlowColor': customGlowColor,
        'keyCornerRadiusDp': keyCornerRadiusDp,
        'keyBorderWidthDp': keyBorderWidthDp,
        'keySpacingDp': keySpacingDp,
        'keyboardHeightDp': keyboardHeightDp,
        'keyTextSizeSp': keyTextSizeSp,
        'fontStyle': fontStyle,
        'customBgImagePath': customBgImagePath,
        'bgImageDimAlpha': bgImageDimAlpha,
        'neonWaveEnabled': neonWaveEnabled,
        'waveStyle': waveStyle,
        'waveColor1': waveColor1,
        'waveColor2': waveColor2,
        'waveColor3': waveColor3,
        'waveDurationMs': waveDurationMs,
        'waveRadiusDp': waveRadiusDp,
        'waveKeyOpacity': waveKeyOpacity,
        'customWaveEnabled': customWaveEnabled,
        'customWaveStyle': customWaveStyle,
        'customWaveColor1': customWaveColor1,
        'customWaveColor2': customWaveColor2,
        'customWaveColor3': customWaveColor3,
        'customWaveDurationMs': customWaveDurationMs,
        'customWaveRadiusDp': customWaveRadiusDp,
        'customWaveKeyOpacity': customWaveKeyOpacity,
        'sound': sound,
        'soundEnabled': soundEnabled,
        'soundVolume': soundVolume,
        'hapticEnabled': hapticEnabled,
        'hapticStrength': hapticStrength,
        'showNumberRow': showNumberRow,
        'activeLanguage': activeLanguage,
        'autoDetectLanguage': autoDetectLanguage,
        'enabledLanguages': enabledLanguages,
        'autoCorrectEnabled': autoCorrectEnabled,
        'autoCapsEnabled': autoCapsEnabled,
        'nextWordPredictionEnabled': nextWordPredictionEnabled,
        'swipeTypingEnabled': swipeTypingEnabled,
        'emojiPredictionEnabled': emojiPredictionEnabled,
        'aiProvider': aiProvider,
        'aiApiKey': aiApiKey,
        'aiModel': aiModel,
        'aiBaseUrl': aiBaseUrl,
        'targetTranslateLang': targetTranslateLang,
        'giphyApiKey': giphyApiKey,
        'tenorApiKey': tenorApiKey,
        'incognitoMode': incognitoMode,
        'aiCloudEnabled': aiCloudEnabled,
        'clipboardCaptureEnabled': clipboardCaptureEnabled,
        'learnFromTyping': learnFromTyping,
        'appLanguage': appLanguage,
        'appLanguageChosen': appLanguageChosen,
      };

  KeyboardSettings copyWith({
    String? theme,
    bool? useCustomTheme,
    String? customBgColor,
    String? customBgGradientEnd,
    bool? useGradientBg,
    String? customKeyBgColor,
    String? customKeyTextColor,
    String? customBorderColor,
    String? customGlowColor,
    double? keyCornerRadiusDp,
    double? keyBorderWidthDp,
    double? keySpacingDp,
    double? keyboardHeightDp,
    double? keyTextSizeSp,
    String? fontStyle,
    String? customBgImagePath,
    double? bgImageDimAlpha,
    bool? neonWaveEnabled,
    String? waveStyle,
    String? waveColor1,
    String? waveColor2,
    String? waveColor3,
    double? waveDurationMs,
    double? waveRadiusDp,
    double? waveKeyOpacity,
    bool? customWaveEnabled,
    String? customWaveStyle,
    String? customWaveColor1,
    String? customWaveColor2,
    String? customWaveColor3,
    double? customWaveDurationMs,
    double? customWaveRadiusDp,
    double? customWaveKeyOpacity,
    String? sound,
    bool? soundEnabled,
    double? soundVolume,
    bool? hapticEnabled,
    int? hapticStrength,
    bool? showNumberRow,
    String? activeLanguage,
    bool? autoDetectLanguage,
    List<String>? enabledLanguages,
    bool? autoCorrectEnabled,
    bool? autoCapsEnabled,
    bool? nextWordPredictionEnabled,
    bool? swipeTypingEnabled,
    bool? emojiPredictionEnabled,
    String? aiProvider,
    String? aiApiKey,
    String? aiModel,
    String? aiBaseUrl,
    String? targetTranslateLang,
    String? giphyApiKey,
    String? tenorApiKey,
    bool? incognitoMode,
    bool? aiCloudEnabled,
    bool? clipboardCaptureEnabled,
    bool? learnFromTyping,
    String? appLanguage,
    bool? appLanguageChosen,
  }) {
    return KeyboardSettings(
      theme: theme ?? this.theme,
      useCustomTheme: useCustomTheme ?? this.useCustomTheme,
      customBgColor: customBgColor ?? this.customBgColor,
      customBgGradientEnd: customBgGradientEnd ?? this.customBgGradientEnd,
      useGradientBg: useGradientBg ?? this.useGradientBg,
      customKeyBgColor: customKeyBgColor ?? this.customKeyBgColor,
      customKeyTextColor: customKeyTextColor ?? this.customKeyTextColor,
      customBorderColor: customBorderColor ?? this.customBorderColor,
      customGlowColor: customGlowColor ?? this.customGlowColor,
      keyCornerRadiusDp: keyCornerRadiusDp ?? this.keyCornerRadiusDp,
      keyBorderWidthDp: keyBorderWidthDp ?? this.keyBorderWidthDp,
      keySpacingDp: keySpacingDp ?? this.keySpacingDp,
      keyboardHeightDp: keyboardHeightDp ?? this.keyboardHeightDp,
      keyTextSizeSp: keyTextSizeSp ?? this.keyTextSizeSp,
      fontStyle: fontStyle ?? this.fontStyle,
      customBgImagePath: customBgImagePath ?? this.customBgImagePath,
      bgImageDimAlpha: bgImageDimAlpha ?? this.bgImageDimAlpha,
      neonWaveEnabled: neonWaveEnabled ?? this.neonWaveEnabled,
      waveStyle: waveStyle ?? this.waveStyle,
      waveColor1: waveColor1 ?? this.waveColor1,
      waveColor2: waveColor2 ?? this.waveColor2,
      waveColor3: waveColor3 ?? this.waveColor3,
      waveDurationMs: waveDurationMs ?? this.waveDurationMs,
      waveRadiusDp: waveRadiusDp ?? this.waveRadiusDp,
      waveKeyOpacity: waveKeyOpacity ?? this.waveKeyOpacity,
      customWaveEnabled: customWaveEnabled ?? this.customWaveEnabled,
      customWaveStyle: customWaveStyle ?? this.customWaveStyle,
      customWaveColor1: customWaveColor1 ?? this.customWaveColor1,
      customWaveColor2: customWaveColor2 ?? this.customWaveColor2,
      customWaveColor3: customWaveColor3 ?? this.customWaveColor3,
      customWaveDurationMs: customWaveDurationMs ?? this.customWaveDurationMs,
      customWaveRadiusDp: customWaveRadiusDp ?? this.customWaveRadiusDp,
      customWaveKeyOpacity: customWaveKeyOpacity ?? this.customWaveKeyOpacity,
      sound: sound ?? this.sound,
      soundEnabled: soundEnabled ?? this.soundEnabled,
      soundVolume: soundVolume ?? this.soundVolume,
      hapticEnabled: hapticEnabled ?? this.hapticEnabled,
      hapticStrength: hapticStrength ?? this.hapticStrength,
      showNumberRow: showNumberRow ?? this.showNumberRow,
      activeLanguage: activeLanguage ?? this.activeLanguage,
      autoDetectLanguage: autoDetectLanguage ?? this.autoDetectLanguage,
      enabledLanguages: enabledLanguages ?? this.enabledLanguages,
      autoCorrectEnabled: autoCorrectEnabled ?? this.autoCorrectEnabled,
      autoCapsEnabled: autoCapsEnabled ?? this.autoCapsEnabled,
      nextWordPredictionEnabled: nextWordPredictionEnabled ?? this.nextWordPredictionEnabled,
      swipeTypingEnabled: swipeTypingEnabled ?? this.swipeTypingEnabled,
      emojiPredictionEnabled: emojiPredictionEnabled ?? this.emojiPredictionEnabled,
      aiProvider: aiProvider ?? this.aiProvider,
      aiApiKey: aiApiKey ?? this.aiApiKey,
      aiModel: aiModel ?? this.aiModel,
      aiBaseUrl: aiBaseUrl ?? this.aiBaseUrl,
      targetTranslateLang: targetTranslateLang ?? this.targetTranslateLang,
      giphyApiKey: giphyApiKey ?? this.giphyApiKey,
      tenorApiKey: tenorApiKey ?? this.tenorApiKey,
      incognitoMode: incognitoMode ?? this.incognitoMode,
      aiCloudEnabled: aiCloudEnabled ?? this.aiCloudEnabled,
      clipboardCaptureEnabled: clipboardCaptureEnabled ?? this.clipboardCaptureEnabled,
      learnFromTyping: learnFromTyping ?? this.learnFromTyping,
      appLanguage: appLanguage ?? this.appLanguage,
      appLanguageChosen: appLanguageChosen ?? this.appLanguageChosen,
    );
  }
}

class ClipboardEntry {
  final String id;
  final String text;
  final int timestamp;
  final bool pinned;

  const ClipboardEntry({
    required this.id,
    required this.text,
    required this.timestamp,
    this.pinned = false,
  });

  factory ClipboardEntry.fromMap(Map<dynamic, dynamic> map) => ClipboardEntry(
        id: map['id']?.toString() ?? '',
        text: map['text']?.toString() ?? '',
        timestamp: (map['timestamp'] is num) ? (map['timestamp'] as num).toInt() : 0,
        pinned: map['pinned'] == true,
      );
}

class TemplateEntry {
  final String id;
  final String title;
  final String content;
  final String category;

  const TemplateEntry({
    required this.id,
    required this.title,
    required this.content,
    required this.category,
  });

  factory TemplateEntry.fromMap(Map<dynamic, dynamic> map) => TemplateEntry(
        id: map['id']?.toString() ?? '',
        title: map['title']?.toString() ?? '',
        content: map['content']?.toString() ?? '',
        category: map['category']?.toString() ?? 'General',
      );

  Map<String, dynamic> toMap() => {
        'id': id,
        'title': title,
        'content': content,
        'category': category,
      };
}

class GifMediaItem {
  final String id;
  final String url;
  final String title;
  final String category;
  final List<String> tags;
  final bool isSticker;

  const GifMediaItem({
    required this.id,
    required this.url,
    required this.title,
    required this.category,
    required this.tags,
    this.isSticker = false,
  });
}

class KeyboardThemePreset {
  final String id;
  final String name;
  final Color bgColor;
  final Color? bgGradientEnd;
  final Color keyColor;
  final Color keyTextColor;
  final Color borderColor;
  final Color glowColor;
  final bool isLight;

  const KeyboardThemePreset({
    required this.id,
    required this.name,
    required this.bgColor,
    this.bgGradientEnd,
    required this.keyColor,
    required this.keyTextColor,
    required this.borderColor,
    required this.glowColor,
    this.isLight = false,
  });
}

String colorToHex(Color color) {
  final argb = color.toARGB32();
  final rgb = argb & 0x00FFFFFF;
  return '#${rgb.toRadixString(16).padLeft(6, '0').toUpperCase()}';
}

Color hexToColor(String hex, Color fallback) {
  try {
    final cleaned = hex.replaceFirst('#', '');
    if (cleaned.length == 6) {
      return Color(int.parse('FF$cleaned', radix: 16));
    }
    if (cleaned.length == 8) {
      return Color(int.parse(cleaned, radix: 16));
    }
  } catch (_) {}
  return fallback;
}
