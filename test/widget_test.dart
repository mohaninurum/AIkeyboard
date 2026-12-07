import 'package:AIkeyboard/main.dart';
import 'package:AIkeyboard/models/keyboard_settings.dart';
import 'package:AIkeyboard/services/ai_service.dart';
import 'package:AIkeyboard/services/gif_api_service.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('HomeScreen renders setup steps and feature grid', (WidgetTester tester) async {
    await tester.pumpWidget(const SystemKeyboardApp());
    await tester.pumpAndSettle();

    expect(find.text('Welcome to AIKeyboard'), findsOneWidget);
    expect(find.text('Step 1: Enable Keyboard'), findsOneWidget);
    expect(find.text('Step 2: Select Keyboard'), findsOneWidget);
    expect(find.text('Themes & Layout'), findsOneWidget);
    expect(find.text('Sounds & Haptics'), findsOneWidget);
    expect(find.byTooltip('AI Smart Studio'), findsNothing);
    expect(find.byTooltip('Privacy Controls'), findsOneWidget);
    expect(find.byTooltip('Themes & Layout'), findsOneWidget);
    expect(find.byTooltip('Sounds & Haptics'), findsOneWidget);
  });

  test('AiService offline grammar fix and sensitive data guard', () async {
    const settings = KeyboardSettings(aiProvider: 'offline');

    final grammar = await AiService.run(
      mode: AiStudioMode.fixGrammar,
      input: 'hey im going tommorow becuase i cant wait',
      settings: settings,
    );
    expect(grammar.suggestions, isNotEmpty);
    expect(grammar.suggestions.first, contains("I'm"));
    expect(grammar.suggestions.first, contains('tomorrow'));
    expect(grammar.suggestions.first, contains('because'));

    final blocked = await AiService.run(
      mode: AiStudioMode.rewriteTone,
      input: 'my card is 4532 1234 5678 9012 cvv 123',
      settings: settings,
      option: 'Friendly',
    );
    expect(blocked.suggestions, isEmpty);
    expect(blocked.statusNote, contains('Privacy Shield'));
  });

  test('GifApiService search matches curated funny and savage tags', () async {
    const settings = KeyboardSettings();
    final savage = await GifApiService.search('savage', settings);
    expect(savage, isNotEmpty);
    expect(savage.any((g) => g.category == 'Savage' || g.tags.contains('savage')), isTrue);
  });

  test('KeyboardSettings round-trip serialization', () {
    const original = KeyboardSettings(
      theme: 'cyberpunk',
      waveStyle: 'rainbow',
      neonWaveEnabled: true,
      customWaveEnabled: true,
      customWaveStyle: 'cross',
      customWaveColor1: '#39FF14',
      keyboardHeightDp: 350.0,
      incognitoMode: true,
      swipeTypingEnabled: false,
    );
    final restored = KeyboardSettings.fromMap(original.toMap());
    expect(restored.theme, 'cyberpunk');
    expect(restored.waveStyle, 'rainbow');
    expect(restored.neonWaveEnabled, isTrue);
    expect(restored.customWaveEnabled, isTrue);
    expect(restored.customWaveStyle, 'cross');
    expect(restored.customWaveColor1, '#39FF14');
    expect(restored.keyboardHeightDp, 350.0);
    expect(restored.incognitoMode, isTrue);
    expect(restored.swipeTypingEnabled, isFalse);
  });
}
