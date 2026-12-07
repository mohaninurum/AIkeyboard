import 'package:AIkeyboard/l10n/app_localizations.dart';
import 'package:AIkeyboard/main.dart';
import 'package:AIkeyboard/models/keyboard_settings.dart';
import 'package:AIkeyboard/services/ai_service.dart';
import 'package:AIkeyboard/services/gif_api_service.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('HomeScreen renders setup steps and feature grid', (WidgetTester tester) async {
    AppLocaleController.instance.setLanguageForTest('en');
    await tester.pumpWidget(const SystemKeyboardApp(showSplash: false));
    await tester.pumpAndSettle();

    expect(find.text('Welcome to Smart Keyboard'), findsOneWidget);
    expect(find.text('Keyboard Enabled'), findsNothing);
    expect(find.text('Not Enabled'), findsNothing);
    expect(find.text('Active Default'), findsNothing);
    expect(find.text('Not Selected'), findsNothing);
    expect(find.text('Step 1: Enable Keyboard'), findsOneWidget);
    expect(find.text('Step 2: Select Keyboard'), findsOneWidget);
    expect(find.text('Themes & Layout'), findsOneWidget);
    expect(find.text('Sounds & Haptics'), findsOneWidget);
    expect(find.text('Test your keyboard (text, emojis & GIFs)'), findsNothing);
    expect(find.byTooltip('AI Smart Studio'), findsNothing);
    expect(find.byTooltip('App Language'), findsOneWidget);
    expect(find.byTooltip('Privacy Controls'), findsOneWidget);
    expect(find.byTooltip('Themes & Layout'), findsOneWidget);
    expect(find.byTooltip('Sounds & Haptics'), findsOneWidget);
  });

  testWidgets('Splash navigates to LanguageSelectionScreen and switches English/Hindi', (WidgetTester tester) async {
    AppLocaleController.instance.setLanguageForTest('en');
    addTearDown(() => AppLocaleController.instance.setLanguageForTest('en'));

    await tester.pumpWidget(const SystemKeyboardApp(showSplash: true));
    expect(find.text('Smart Keyboard'), findsOneWidget);

    await tester.pump(const Duration(milliseconds: 1200));
    await tester.pumpAndSettle();

    expect(find.text('Choose Language / भाषा चुनें'), findsOneWidget);
    expect(find.text('English'), findsOneWidget);
    expect(find.text('हिन्दी (Hindi)'), findsOneWidget);
    expect(find.text('Continue to Smart Keyboard'), findsOneWidget);

    await tester.tap(find.text('हिन्दी (Hindi)'));
    await tester.pumpAndSettle();

    expect(find.text('अपनी पसंदीदा ऐप भाषा चुनें (English डिफ़ॉल्ट है)'), findsOneWidget);
    expect(find.text('Smart Keyboard में आगे बढ़ें'), findsOneWidget);

    await tester.ensureVisible(find.text('Smart Keyboard में आगे बढ़ें'));
    await tester.tap(find.text('Smart Keyboard में आगे बढ़ें'));
    await tester.pumpAndSettle();

    expect(find.text('Smart Keyboard में आपका स्वागत है'), findsOneWidget);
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
      appLanguage: 'hi',
      appLanguageChosen: true,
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
    expect(restored.appLanguage, 'hi');
    expect(restored.appLanguageChosen, isTrue);
  });
}
