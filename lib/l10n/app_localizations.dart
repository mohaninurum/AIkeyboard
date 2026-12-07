import 'package:flutter/foundation.dart';
import '../services/platform_bridge.dart';

class AppLocaleController extends ChangeNotifier {
  AppLocaleController._();
  static final AppLocaleController instance = AppLocaleController._();

  String _langCode = 'en';
  bool _hasChosenLanguage = false;
  bool _loaded = false;

  String get langCode => _langCode;
  bool get isHindi => _langCode == 'hi';
  bool get hasChosenLanguage => _hasChosenLanguage;

  Future<void> loadSavedLocale() async {
    if (_loaded) return;
    final settings = await PlatformBridge.getSettings();
    final saved = settings.appLanguage == 'hi' ? 'hi' : 'en';
    _langCode = saved;
    _hasChosenLanguage = settings.appLanguageChosen;
    _loaded = true;
    notifyListeners();
  }

  Future<void> setLanguage(String code, {bool markChosen = true}) async {
    final normalized = code == 'hi' ? 'hi' : 'en';
    _langCode = normalized;
    if (markChosen) {
      _hasChosenLanguage = true;
    }
    _loaded = true;
    notifyListeners();
    await PlatformBridge.updateSettings({
      'appLanguage': normalized,
      if (markChosen) 'appLanguageChosen': true,
    });
  }

  void setLanguageForTest(String code, {bool hasChosenLanguage = false}) {
    _langCode = code == 'hi' ? 'hi' : 'en';
    _hasChosenLanguage = hasChosenLanguage;
    _loaded = true;
    notifyListeners();
  }
}

class AppL10n {
  static bool get _hi => AppLocaleController.instance.isHindi;

  static String t(String en, String hi) => _hi ? hi : en;

  // Brand & Intro
  static String get appTitle => 'Smart Keyboard';
  static String get splashSubtitle => t(
        'Fast Typing • Neon Wave • Handwriting • Themes',
        'तेज़ टाइपिंग • नियॉन वेव • हैंडराइटिंग • थीम्स',
      );
  static String get chooseLanguageTitle => 'Choose Language / भाषा चुनें';
  static String get chooseLanguageSubtitle => t(
        'Select your preferred app language (English is default)',
        'अपनी पसंदीदा ऐप भाषा चुनें (English डिफ़ॉल्ट है)',
      );
  static String get englishTitle => 'English';
  static String get englishSubtitle => 'Default • Full app in English';
  static String get hindiTitle => 'हिन्दी (Hindi)';
  static String get hindiSubtitle => 'देवनागरी • पूरा ऐप हिन्दी में';
  static String get continueBtn => t('Continue to Smart Keyboard', 'Smart Keyboard में आगे बढ़ें');

  // Home Screen
  static String get welcomeTitle => t('Welcome to Smart Keyboard', 'Smart Keyboard में आपका स्वागत है');
  static String get heroSubtitle => t(
        'Handwriting • Trending GIFs & Memes • Emoji Combos • Custom Studio',
        'हैंडराइटिंग • ट्रेंडिंग GIFs और मीम्स • इमोजी कॉम्बो • कस्टम स्टूडियो',
      );
  static String get tooltipThemes => t('Themes & Layout', 'थीम और लेआउट');
  static String get tooltipSounds => t('Sounds & Haptics', 'साउंड और हैप्टिक्स');
  static String get tooltipPrivacy => t('Privacy Controls', 'प्राइवेसी कंट्रोल');
  static String get tooltipAppLanguage => t('App Language', 'ऐप भाषा');
  static String get step1Title => t('Step 1: Enable Keyboard', 'चरण 1: कीबोर्ड सक्षम करें');
  static String get step1Desc => t(
        'Enable Smart Keyboard in your Android input method settings.',
        'Android इनपुट मेथड सेटिंग्स में Smart Keyboard को सक्षम करें।',
      );
  static String get step2Title => t('Step 2: Select Keyboard', 'चरण 2: कीबोर्ड चुनें');
  static String get step2Desc => t(
        'Switch your active keyboard to Smart Keyboard.',
        'अपना सक्रिय कीबोर्ड बदलकर Smart Keyboard चुनें।',
      );
  static String get exploreTitle => t('Explore Features & Studios', 'फीचर्स और स्टूडियो देखें');
  static String get themesTileTitle => t('Themes & Layout', 'थीम और लेआउट');
  static String get themesTileSub => t(
        'Gradients, Neon Wave, Bg Image & Keys',
        'ग्रेडिएंट्स, नियॉन वेव, बैकग्राउंड फोटो और कीज़',
      );
  static String get soundsTileTitle => t('Sounds & Haptics', 'साउंड और हैप्टिक्स');
  static String get soundsTileSub => t('Mechanical, Water, Vibration', 'मैकेनिकल, वॉटर, वाइब्रेशन');

  // Themes & Layout Screen
  static String get themesStudioTitle => t('Themes & Layout Studio', 'थीम और लेआउट स्टूडियो');
  static String get tabPresets => t('Presets', 'प्रीसेट');
  static String get tabNeonWave => t('Neon Wave', 'नियॉन वेव');
  static String get tabCustomStudio => t('Custom Studio', 'कस्टम स्टूडियो');
  static String get tapKeys => t('Tap keys', 'की दबाएं');
  static String get apply => t('Apply', 'लागू करें');
  static String get activeCheck => t('Active ✓', 'सक्रिय ✓');
  static String get editNeonWaveTooltip => t('Edit Neon Wave', 'नियॉन वेव संपादित करें');
  static String themeApplied(String name) =>
      _hi ? '$name थीम लागू की गई!' : '$name theme applied!';
  static String get neonResetMsg => t(
        'Neon Wave style & colors reset to default!',
        'नियॉन वेव स्टाइल और रंग डिफ़ॉल्ट पर रीसेट हो गए!',
      );
  static String get customResetMsg => t(
        'Custom Studio reset to default (Neon Wave preserved)!',
        'कस्टम स्टूडियो डिफ़ॉल्ट पर रीसेट हुआ (नियॉन वेव सुरक्षित)!',
      );
  static String get croppedAppliedMsg => t(
        'Cropped keyboard background applied!',
        'क्रॉप किया गया कीबोर्ड बैकग्राउंड लागू हो गया!',
      );
  static String get enableNeonWave => t('Enable Neon Wave Effect', 'नियॉन वेव इफ़ेक्ट चालू करें');
  static String get enableNeonWaveSub => t(
        'Independent Neon Wave preset effect (does not change Custom Studio)',
        'स्वतंत्र नियॉन वेव प्रीसेट इफ़ेक्ट (कस्टम स्टूडियो नहीं बदलेगा)',
      );
  static String get resetDefault => t('Reset Default', 'डिफ़ॉल्ट रीसेट');
  static String get selectWaveType => t('Select Wave Type', 'वेव प्रकार चुनें');
  static String get prismRgbHint => t(
        'Prism RGB uses a full multi-color spectrum wave automatically.',
        'प्रिज़्म RGB स्वचालित रूप से मल्टी-कलर स्पेक्ट्रम वेव दिखाता है।',
      );
  static String get wavePeakColor => t('Wave Peak Color', 'वेव पीक रंग');
  static String get waveMidColor => t('Wave Mid Color', 'वेव मिड रंग');
  static String get waveTrailColor => t('Wave Trail Color', 'वेव ट्रेल रंग');
  static String waveSpeedLabel(int ms) =>
      _hi ? 'वेव स्पीड / अवधि ($ms ms)' : 'Wave Speed / Duration ($ms ms)';
  static String waveReachLabel(int dp) =>
      _hi ? 'वेव पहुँच ($dp dp)' : 'Wave Reach ($dp dp)';
  static String keyOpacityLabel(int pct) =>
      _hi ? 'वेव के ऊपर की पारदर्शिता ($pct%)' : 'Key Opacity over Wave ($pct%)';

  static String waveStyleLabel(String id) {
    switch (id) {
      case 'ring':
        return t('Neon Ring', 'नियॉन रिंग');
      case 'horizontal':
        return t('Laser Sweep', 'लेज़र स्वीप');
      case 'cross':
        return t('Cross Burst', 'क्रॉस बर्स्ट');
      case 'rainbow':
        return t('Prism RGB', 'प्रिज़्म RGB');
      default:
        return t('Radial Glow', 'रेडियल ग्लो');
    }
  }

  static String waveStyleSub(String id) {
    switch (id) {
      case 'ring':
        return t('Sharp shockwave pulse', 'तीखी रिंग शॉकवेव');
      case 'horizontal':
        return t('Row-wide light beam', 'पूरी पंक्ति में लाइट बीम');
      case 'cross':
        return t('4-way cyber beams', 'चारों दिशाओं में बीम');
      case 'rainbow':
        return t('Full spectrum wave', 'इंद्रधनुषी स्पेक्ट्रम वेव');
      default:
        return t('Soft expanding aura', 'सॉफ्ट फैलता नियॉन ग्लो');
    }
  }

  static String presetName(String id, String fallback) {
    switch (id) {
      case 'default_standard':
        return t('Default Standard', 'डिफ़ॉल्ट स्टैंडर्ड');
      case 'neon_wave':
        return t('Neon Light Wave', 'नियॉन लाइट वेव');
      case 'pastel_dream':
        return t('Pastel Dream', 'पेस्टल ड्रीम');
      case 'neon_cyan':
        return t('Neon Cyan', 'नियॉन सियान');
      case 'neon_green':
        return t('Neon Green', 'नियॉन ग्रीन');
      case 'cyberpunk':
        return t('Cyberpunk', 'साइबरपंक');
      case 'blood_red':
        return t('Blood Red', 'ब्लड रेड');
      case 'minimal_light':
        return t('Minimal Light', 'मिनिमल लाइट');
      case 'midnight_oled':
        return t('Midnight OLED', 'मिडनाइट OLED');
      case 'sunset_gradient':
        return t('Sunset Glow', 'सनसेट ग्लो');
      case 'ocean_wave':
        return t('Ocean Wave', 'ओशन वेव');
      case 'aurora':
        return t('Aurora', 'अरोरा');
      case 'rose_gold':
        return t('Rose Gold', 'रोज़ गोल्ड');
      default:
        return fallback;
    }
  }

  static String get useCustomTheme => t('Use Custom Theme', 'कस्टम थीम उपयोग करें');
  static String get useCustomThemeSub => t(
        'Override preset with custom colors, gradients, image & custom wave',
        'प्रीसेट को कस्टम रंग, ग्रेडिएंट, फोटो और कस्टम वेव से बदलें',
      );
  static String get resetCustomStudio => t('Reset Custom Studio to Default', 'कस्टम स्टूडियो डिफ़ॉल्ट करें');
  static String get customWaveTitle => t('Custom Theme Wave Effect', 'कस्टम थीम वेव इफ़ेक्ट');
  static String get customWaveSub => t(
        'Separate wave only for Custom Studio & photo backgrounds',
        'सिर्फ कस्टम स्टूडियो और फोटो बैकग्राउंड के लिए अलग वेव',
      );
  static String get gradientBg => t('Gradient Background', 'ग्रेडिएंट बैकग्राउंड');
  static String get bgColor => t('Background Color', 'बैकग्राउंड रंग');
  static String get gradientEndColor => t('Gradient End Color', 'ग्रेडिएंट अंतिम रंग');
  static String get keyFillColor => t('Key Fill Color', 'की फिल रंग');
  static String get keyTextColor => t('Key Text Color', 'की टेक्स्ट रंग');
  static String get keyBorderColor => t('Key Border Color', 'की बॉर्डर रंग');
  static String get glowAccentColor => t('Glow / Accent Color', 'ग्लो / एक्सेंट रंग');
  static String get customBgImage => t('Custom Background Image', 'कस्टम बैकग्राउंड फोटो');
  static String get customBgImageEmpty => t(
        'Select & crop photo to fit keyboard',
        'कीबोर्ड के अनुसार फोटो चुनें और क्रॉप करें',
      );
  static String get customBgImageActive => t('Cropped image active', 'क्रॉप फोटो सक्रिय है');
  static String get selectAndCrop => t('Select & Crop', 'चुनें और क्रॉप');
  static String get change => t('Change', 'बदलें');
  static String get recrop => t('Re-crop', 'फिर क्रॉप करें');
  static String get remove => t('Remove', 'हटाएं');
  static String get bgDimOverlay => t('Background Dim Overlay', 'बैकग्राउंड डिम ओवरले');
  static String kbHeightLabel(int dp) => _hi ? 'कीबोर्ड ऊँचाई ($dp dp)' : 'Keyboard Height ($dp dp)';
  static String cornerRadiusLabel(int dp) => _hi ? 'की कॉर्नर गोलाई ($dp dp)' : 'Key Corner Radius ($dp dp)';
  static String borderWidthLabel(String dp) => _hi ? 'की बॉर्डर मोटाई ($dp dp)' : 'Key Border Width ($dp dp)';
  static String keySpacingLabel(String dp) => _hi ? 'की के बीच दूरी ($dp dp)' : 'Key Spacing ($dp dp)';
  static String keyLabelSizeLabel(int sp) => _hi ? 'की अक्षर आकार ($sp sp)' : 'Key Label Size ($sp sp)';
  static String get fontStyle => t('Font Style', 'फ़ॉन्ट स्टाइल');
  static String get fontSans => t('Clean Sans', 'क्लीन सैन्स');
  static String get fontSerif => t('Classic Serif', 'क्लासिक सेरिफ़');
  static String get fontMono => t('Monospace', 'मोनोस्पेस');
  static String get fontBold => t('Bold Rounded', 'बोल्ड राउंडेड');

  // Sounds & Haptics Screen
  static String get soundsTitle => t('Keypress Sound & Haptics', 'कीप्रेस साउंड और हैप्टिक्स');
  static String get enableSound => t('Enable Keypress Sounds', 'कीप्रेस साउंड चालू करें');
  static String get enableSoundSub => t('Play audio feedback when typing', 'टाइपिंग के समय आवाज़ चलाएं');
  static String get volume => t('Volume', 'वॉल्यूम');
  static String get enableHaptic => t('Enable Haptic Feedback', 'हैप्टिक वाइब्रेशन चालू करें');
  static String get enableHapticSub => t('Vibrate on key presses', 'की दबाने पर वाइब्रेट करें');
  static String get light => t('Light', 'हल्का');
  static String get medium => t('Medium', 'मध्यम');
  static String get strong => t('Strong', 'तेज़');
  static String get soundUpdated => t('Keypress sound updated!', 'कीप्रेस साउंड अपडेट हो गया!');

  static String soundName(String id) {
    switch (id) {
      case 'default':
        return t('Default Click', 'डिफ़ॉल्ट क्लिक');
      case 'mechanical':
        return t('Mechanical', 'मैकेनिकल');
      case 'typewriter':
        return t('Typewriter', 'टाइपराइटर');
      case 'water_drop':
        return t('Water Drop', 'पानी की बूंद');
      case 'wood':
        return t('Wood Tap', 'वुड टैप');
      case 'none':
        return t('None (Mute)', 'म्यूट (बंद)');
      default:
        return id;
    }
  }

  // Privacy Screen
  static String get privacyTitle => t('Privacy & Security', 'प्राइवेसी और सुरक्षा');
  static String get privacyShieldTitle =>
      t('Password & Payment Shield Always Active', 'पासवर्ड और पेमेंट शील्ड हमेशा सक्रिय है');
  static String get privacyShieldSub => t(
        'Passwords, PINs, OTPs, credit card numbers, and fields marked no-personalized-learning are automatically blocked from AI services, clipboard history, and word learning.',
        'पासवर्ड, पिन, ओटीपी, कार्ड नंबर और संवेदनशील फ़ील्ड अपने-आप क्लिपबोर्ड हिस्ट्री और शब्द सीखने से ब्लॉक रहते हैं।',
      );
  static String get incognitoMode => t('Incognito Mode', 'इनकॉग्निटो मोड');
  static String get incognitoModeSub => t(
        'Pause learning, recent history, clipboard capture, and cloud AI',
        'शब्द सीखना, हाल की हिस्ट्री और क्लिपबोर्ड सेव करना रोकें',
      );
  static String get allowCloudAi => t('Allow Cloud AI Requests', 'क्लाउड AI अनुरोध की अनुमति दें');
  static String get allowCloudAiSub => t(
        'When disabled, AI features always stay 100% offline on-device',
        'बंद होने पर सभी सुविधाएँ 100% ऑफ़लाइन डिवाइस पर रहती हैं',
      );
  static String get clipboardCapture => t('Clipboard History Capture', 'क्लिपबोर्ड हिस्ट्री सेव करें');
  static String get clipboardCaptureSub => t(
        'Save non-sensitive copied text for quick paste',
        'तुरंत पेस्ट करने के लिए कॉपी किया टेक्स्ट सेव करें',
      );
  static String get personalizedLearning => t('Personalized Typing Learning', 'व्यक्तिगत टाइपिंग लर्निंग');
  static String get personalizedLearningSub => t(
        'Rank your frequently typed words higher locally',
        'आपके अक्सर लिखे शब्दों को डिवाइस पर प्राथमिकता दें',
      );
  static String get clearHistoryBtn => t(
        'Clear Clipboard, History & GIF Cache',
        'क्लिपबोर्ड, हिस्ट्री और GIF कैश साफ़ करें',
      );
  static String get clearDialogTitle => t('Clear All Keyboard History?', 'सारी कीबोर्ड हिस्ट्री साफ़ करें?');
  static String get clearDialogBody => t(
        'This removes clipboard history, recent emojis, recent GIFs, learned word frequencies, and cached GIF files.',
        'इससे क्लिपबोर्ड हिस्ट्री, हाल के इमोजी, GIFs, सीखे गए शब्द और कैश फ़ाइलें हट जाएँगी।',
      );
  static String get cancel => t('Cancel', 'रद्द करें');
  static String get clearAll => t('Clear All', 'सब साफ़ करें');
  static String get historyClearedMsg => t(
        'All local keyboard history & media cache cleared!',
        'सभी लोकल कीबोर्ड हिस्ट्री और मीडिया कैश साफ़ हो गए!',
      );

  // Image Crop Screen
  static String get cropTitle => t('Crop for Keyboard', 'कीबोर्ड के लिए क्रॉप करें');
  static String get reset => t('Reset', 'रीसेट');
  static String get done => t('Done', 'हो गया');
  static String get cropGuide => t(
        'Pinch to zoom and drag to fit your photo inside the keyboard area.',
        'कीबोर्ड के आकार में फिट करने के लिए फोटो को ज़ूम और ड्रैग करें।',
      );
  static String cropFailed(Object e) =>
      _hi ? 'फोटो क्रॉप करने में त्रुटि: $e' : 'Failed to crop image: $e';
}
