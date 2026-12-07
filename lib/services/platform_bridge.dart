import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import '../models/keyboard_settings.dart';

class KeyboardStatus {
  final bool isEnabled;
  final bool isSelected;
  const KeyboardStatus({this.isEnabled = false, this.isSelected = false});
}

class PlatformBridge {
  static const MethodChannel _channel = MethodChannel('com.example.keyboard/settings');

  static Future<void> openKeyboardSettings() async {
    try {
      await _channel.invokeMethod('openKeyboardSettings');
    } catch (e) {
      debugPrint('openKeyboardSettings error: $e');
    }
  }

  static Future<void> showInputMethodPicker() async {
    try {
      await _channel.invokeMethod('showInputMethodPicker');
    } catch (e) {
      debugPrint('showInputMethodPicker error: $e');
    }
  }

  static Future<KeyboardStatus> getKeyboardStatus() async {
    try {
      final res = await _channel.invokeMapMethod<String, dynamic>('getKeyboardStatus');
      if (res != null) {
        return KeyboardStatus(
          isEnabled: res['isEnabled'] == true,
          isSelected: res['isSelected'] == true,
        );
      }
    } catch (e) {
      debugPrint('getKeyboardStatus error: $e');
    }
    return const KeyboardStatus();
  }

  static Future<KeyboardSettings> getSettings() async {
    try {
      final map = await _channel.invokeMapMethod<String, dynamic>('getSettings');
      if (map != null) {
        return KeyboardSettings.fromMap(map);
      }
    } catch (e) {
      debugPrint('getSettings error: $e');
    }
    return const KeyboardSettings();
  }

  static Future<void> updateSettings(Map<String, dynamic> patch) async {
    try {
      await _channel.invokeMethod('updateSettings', patch);
    } catch (e) {
      debugPrint('updateSettings error: $e');
    }
  }

  static Future<void> setTheme(String themeName) async {
    try {
      await _channel.invokeMethod('setTheme', {'themeName': themeName});
    } catch (e) {
      debugPrint('setTheme error: $e');
    }
  }

  static Future<void> setSound(String soundName) async {
    try {
      await _channel.invokeMethod('setSound', {'soundName': soundName});
    } catch (e) {
      debugPrint('setSound error: $e');
    }
  }

  static Future<void> playDemoSound(String soundName) async {
    try {
      await _channel.invokeMethod('playDemoSound', {'soundName': soundName});
    } catch (e) {
      debugPrint('playDemoSound error: $e');
    }
  }

  static Future<void> setSoundEnabled(bool enabled) async {
    try {
      await _channel.invokeMethod('setSoundEnabled', {'enabled': enabled});
    } catch (e) {
      debugPrint('setSoundEnabled error: $e');
    }
  }

  static Future<void> setHapticEnabled(bool enabled) async {
    try {
      await _channel.invokeMethod('setHapticEnabled', {'enabled': enabled});
    } catch (e) {
      debugPrint('setHapticEnabled error: $e');
    }
  }

  static Future<String?> saveCustomBgImage(String sourcePath) async {
    try {
      return await _channel.invokeMethod<String>('saveCustomBgImage', {'sourcePath': sourcePath});
    } catch (e) {
      debugPrint('saveCustomBgImage error: $e');
      return null;
    }
  }

  static Future<void> clearCustomBgImage() async {
    try {
      await _channel.invokeMethod('clearCustomBgImage');
    } catch (e) {
      debugPrint('clearCustomBgImage error: $e');
    }
  }

  static Future<List<ClipboardEntry>> getClipboardHistory() async {
    try {
      final list = await _channel.invokeListMethod<dynamic>('getClipboardHistory');
      if (list != null) {
        return list.whereType<Map>().map(ClipboardEntry.fromMap).toList();
      }
    } catch (e) {
      debugPrint('getClipboardHistory error: $e');
    }
    return [];
  }

  static Future<void> copyToClipboard(String text) async {
    try {
      await _channel.invokeMethod('copyToSystemClipboard', {'text': text});
    } catch (_) {
      await Clipboard.setData(ClipboardData(text: text));
    }
  }

  static Future<void> togglePinClipboard(String id) async {
    try {
      await _channel.invokeMethod('togglePinClipboard', {'id': id});
    } catch (_) {}
  }

  static Future<void> deleteClipboardItem(String id) async {
    try {
      await _channel.invokeMethod('deleteClipboardItem', {'id': id});
    } catch (_) {}
  }

  static Future<void> clearClipboardHistory({bool keepPinned = true}) async {
    try {
      await _channel.invokeMethod('clearClipboardHistory', {'keepPinned': keepPinned});
    } catch (_) {}
  }

  static Future<List<TemplateEntry>> getTemplates() async {
    try {
      final list = await _channel.invokeListMethod<dynamic>('getTemplates');
      if (list != null) {
        return list.whereType<Map>().map(TemplateEntry.fromMap).toList();
      }
    } catch (e) {
      debugPrint('getTemplates error: $e');
    }
    return [];
  }

  static Future<void> saveTemplates(List<TemplateEntry> templates) async {
    try {
      await _channel.invokeMethod('saveTemplates', templates.map((t) => t.toMap()).toList());
    } catch (e) {
      debugPrint('saveTemplates error: $e');
    }
  }

  static Future<Map<String, String>> getShortcuts() async {
    try {
      final map = await _channel.invokeMapMethod<String, dynamic>('getShortcuts');
      if (map != null) {
        return map.map((k, v) => MapEntry(k, v?.toString() ?? ''));
      }
    } catch (e) {
      debugPrint('getShortcuts error: $e');
    }
    return {};
  }

  static Future<void> saveShortcuts(Map<String, String> shortcuts) async {
    try {
      await _channel.invokeMethod('saveShortcuts', shortcuts);
    } catch (e) {
      debugPrint('saveShortcuts error: $e');
    }
  }

  static Future<List<String>> getCustomDictionary() async {
    try {
      final list = await _channel.invokeListMethod<String>('getCustomDictionary');
      return list ?? [];
    } catch (e) {
      debugPrint('getCustomDictionary error: $e');
      return [];
    }
  }

  static Future<void> addCustomWord(String word) async {
    try {
      await _channel.invokeMethod('addCustomWord', {'word': word});
    } catch (_) {}
  }

  static Future<void> removeCustomWord(String word) async {
    try {
      await _channel.invokeMethod('removeCustomWord', {'word': word});
    } catch (_) {}
  }

  static Future<Map<String, List<String>>> getEmojiData() async {
    try {
      final map = await _channel.invokeMapMethod<String, dynamic>('getEmojiData');
      if (map != null) {
        return map.map((k, v) => MapEntry(k, (v as List?)?.map((e) => e.toString()).toList() ?? []));
      }
    } catch (e) {
      debugPrint('getEmojiData error: $e');
    }
    return {};
  }

  static Future<bool> toggleFavoriteEmoji(String emoji) async {
    try {
      return (await _channel.invokeMethod<bool>('toggleFavoriteEmoji', {'emoji': emoji})) ?? false;
    } catch (_) {
      return false;
    }
  }

  static Future<void> saveCustomEmojiCombos(List<String> combos) async {
    try {
      await _channel.invokeMethod('saveCustomEmojiCombos', combos);
    } catch (_) {}
  }

  static Future<Map<String, dynamic>> getGifData() async {
    try {
      return (await _channel.invokeMapMethod<String, dynamic>('getGifData')) ?? {};
    } catch (_) {
      return {};
    }
  }

  static Future<bool> toggleFavoriteGif(String url) async {
    try {
      return (await _channel.invokeMethod<bool>('toggleFavoriteGif', {'url': url})) ?? false;
    } catch (_) {
      return false;
    }
  }

  static Future<void> recordGifUse(String url) async {
    try {
      await _channel.invokeMethod('recordGifUse', {'url': url});
    } catch (_) {}
  }

  static Future<void> clearAllUserData() async {
    try {
      await _channel.invokeMethod('clearAllUserData');
    } catch (_) {}
  }
}
