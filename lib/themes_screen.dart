import 'dart:io';
import 'dart:typed_data';
import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'data/theme_presets.dart';
import 'models/keyboard_settings.dart';
import 'l10n/app_localizations.dart';
import 'screens/image_crop_screen.dart';
import 'services/platform_bridge.dart';

class ThemesScreen extends StatefulWidget {
  const ThemesScreen({super.key});

  @override
  State<ThemesScreen> createState() => _ThemesScreenState();
}

class _ThemesScreenState extends State<ThemesScreen> with TickerProviderStateMixin {
  late TabController _tabController;
  late AnimationController _waveAnimController;
  Offset _waveOrigin = const Offset(0.5, 0.58);
  String? _pressedPreviewKey;
  int _activeTabIndex = 0;
  final GlobalKey _previewBoxKey = GlobalKey();
  KeyboardSettings _settings = const KeyboardSettings();
  bool _loading = true;

  final List<Color> _palette = const [
    Color(0xFF0A0F1E),
    Color(0xFF140518),
    Color(0xFF020808),
    Color(0xFF0B3954),
    Color(0xFF1E293B),
    Color(0xFFEDF1F7),
    Color(0xFFFFFFFF),
    Color(0xFF00E5FF),
    Color(0xFF00F5FF),
    Color(0xFF7B61FF),
    Color(0xFFFF2CF5),
    Color(0xFF39FF14),
    Color(0xFFFF00FF),
    Color(0xFFFB923C),
    Color(0xFFE11D48),
    Color(0xFF6366F1),
    Color(0xFF111827),
  ];

  static const List<({String id, String label, String subtitle, IconData icon})> _waveStyles = [
    (id: 'radial', label: 'Radial Glow', subtitle: 'Soft expanding aura', icon: Icons.blur_on),
    (id: 'ring', label: 'Neon Ring', subtitle: 'Sharp shockwave pulse', icon: Icons.radio_button_checked),
    (id: 'horizontal', label: 'Laser Sweep', subtitle: 'Row-wide light beam', icon: Icons.linear_scale),
    (id: 'cross', label: 'Cross Burst', subtitle: '4-way cyber beams', icon: Icons.add_circle_outline),
    (id: 'rainbow', label: 'Prism RGB', subtitle: 'Full spectrum wave', icon: Icons.gradient),
  ];

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 3, vsync: this);
    _tabController.addListener(_onTabChanged);
    _waveAnimController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 800),
    );
    _load();
  }

  void _onTabChanged() {
    if (!mounted) return;
    if (_activeTabIndex != _tabController.index) {
      setState(() => _activeTabIndex = _tabController.index);
      if (_isPreviewWaveActiveForCurrentContext()) {
        _triggerPreviewWave();
      }
    }
  }

  @override
  void dispose() {
    _tabController.removeListener(_onTabChanged);
    _tabController.dispose();
    _waveAnimController.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final s = await PlatformBridge.getSettings();
    if (!mounted) return;
    setState(() {
      _settings = s;
      _loading = false;
    });
  }

  Future<void> _applyPreset(KeyboardThemePreset preset) async {
    await PlatformBridge.setTheme(preset.id);
    if (!mounted) return;
    setState(() {
      _settings = _settings.copyWith(
        theme: preset.id,
        useCustomTheme: false,
        neonWaveEnabled: preset.id == 'neon_wave',
      );
    });
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(AppL10n.themeApplied(AppL10n.presetName(preset.id, preset.name))),
        duration: const Duration(seconds: 1),
      ),
    );
  }

  Future<void> _editNeonWavePreset() async {
    await _saveCustom(_settings.copyWith(useCustomTheme: false, neonWaveEnabled: true));
    _tabController.animateTo(1);
  }

  Future<void> _resetNeonWaveToDefault() async {
    final reset = _settings.copyWith(
      useCustomTheme: false,
      neonWaveEnabled: true,
      waveStyle: 'radial',
      waveColor1: '#00F5FF',
      waveColor2: '#7B61FF',
      waveColor3: '#FF2CF5',
      waveDurationMs: 800.0,
      waveRadiusDp: 145.0,
      waveKeyOpacity: 0.72,
    );
    await _saveCustom(reset);
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(AppL10n.neonResetMsg)),
    );
  }

  Future<void> _resetCustomStudioToDefault() async {
    await PlatformBridge.clearCustomBgImage();
    final reset = _settings.copyWith(
      theme: _settings.neonWaveEnabled ? 'neon_wave' : 'default_standard',
      useCustomTheme: false,
      useGradientBg: false,
      customBgColor: '#1B1C1E',
      customBgGradientEnd: '#1B1C1E',
      customKeyBgColor: '#2D2F33',
      customKeyTextColor: '#F1F3F4',
      customBorderColor: '#3C4043',
      customGlowColor: '#8AB4F8',
      customWaveEnabled: false,
      customWaveStyle: 'radial',
      customWaveColor1: '#00E5FF',
      customWaveColor2: '#7B61FF',
      customWaveColor3: '#FF2CF5',
      customWaveDurationMs: 750.0,
      customWaveRadiusDp: 140.0,
      customWaveKeyOpacity: 0.78,
      keyCornerRadiusDp: 8.0,
      keyBorderWidthDp: 1.0,
      keySpacingDp: 2.5,
      keyboardHeightDp: 320.0,
      keyTextSizeSp: 19.0,
      fontStyle: 'sans',
      customBgImagePath: '',
    );
    await _saveCustom(reset);
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(AppL10n.customResetMsg)),
    );
  }

  Future<void> _saveCustom(KeyboardSettings updated, {bool triggerWave = true}) async {
    setState(() => _settings = updated);
    if (triggerWave && _isPreviewWaveActiveForSettings(updated)) {
      _triggerPreviewWave();
    }
    await PlatformBridge.updateSettings(updated.toMap());
  }

  bool _isCustomTabActiveForSettings(KeyboardSettings s) {
    if (_activeTabIndex == 2) return true;
    if (_activeTabIndex == 1) return false;
    return s.useCustomTheme;
  }

  bool _isPreviewWaveActiveForCurrentContext() => _isPreviewWaveActiveForSettings(_settings);

  bool _isPreviewWaveActiveForSettings(KeyboardSettings s) {
    if (_isCustomTabActiveForSettings(s)) {
      return s.customWaveEnabled;
    }
    return s.neonWaveEnabled || s.theme == 'neon_wave';
  }

  void _triggerPreviewWave([Offset? normalizedOrigin]) {
    final isCustomContext = _isCustomTabActiveForSettings(_settings);
    final durationMs = (isCustomContext ? _settings.customWaveDurationMs : _settings.waveDurationMs)
        .round()
        .clamp(350, 1600);
    _waveAnimController.duration = Duration(milliseconds: durationMs);
    if (normalizedOrigin != null) {
      _waveOrigin = normalizedOrigin;
    } else {
      _waveOrigin = const Offset(0.5, 0.58);
    }
    _waveAnimController.forward(from: 0.0);
  }

  Future<void> _pickBackgroundImage() async {
    final picker = ImagePicker();
    final picked = await picker.pickImage(source: ImageSource.gallery, maxWidth: 1800, imageQuality: 92);
    if (picked == null || !mounted) return;
    final bytes = await picked.readAsBytes();
    if (!mounted) return;
    await _cropAndSaveImageBytes(bytes);
  }

  Future<void> _recropExistingImage() async {
    if (_settings.customBgImagePath.isEmpty) return;
    final file = File(_settings.customBgImagePath);
    if (!file.existsSync()) return;
    final bytes = await file.readAsBytes();
    if (!mounted) return;
    await _cropAndSaveImageBytes(bytes);
  }

  Future<void> _cropAndSaveImageBytes(Uint8List bytes) async {
    final screenW = MediaQuery.sizeOf(context).width;
    final kbAspect = (screenW / _settings.keyboardHeightDp).clamp(0.9, 2.0);
    final croppedPath = await Navigator.push<String?>(
      context,
      MaterialPageRoute(
        builder: (_) => KeyboardImageCropScreen(
          imageBytes: bytes,
          aspectRatio: kbAspect,
        ),
      ),
    );
    if (croppedPath == null || !mounted) return;

    final savedPath = await PlatformBridge.saveCustomBgImage(croppedPath);
    if (savedPath != null && mounted) {
      await FileImage(File(savedPath)).evict();
      await _saveCustom(_settings.copyWith(customBgImagePath: savedPath, useCustomTheme: true));
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(AppL10n.croppedAppliedMsg)),
      );
    }
  }

  Future<void> _clearBackgroundImage() async {
    await PlatformBridge.clearCustomBgImage();
    await _saveCustom(_settings.copyWith(customBgImagePath: ''));
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(AppL10n.themesStudioTitle),
        centerTitle: true,
        bottom: TabBar(
          controller: _tabController,
          tabs: [
            Tab(icon: const Icon(Icons.palette_outlined), text: AppL10n.tabPresets),
            Tab(icon: const Icon(Icons.waves), text: AppL10n.tabNeonWave),
            Tab(icon: const Icon(Icons.tune), text: AppL10n.tabCustomStudio),
          ],
        ),
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : Column(
              children: [
                _buildLiveKeyboardPreview(),
                Expanded(
                  child: TabBarView(
                    controller: _tabController,
                    children: [
                      _buildPresetsGrid(),
                      _buildNeonWaveStudio(),
                      _buildCustomStudio(),
                    ],
                  ),
                ),
              ],
            ),
    );
  }

  Widget _buildLiveKeyboardPreview() {
    final activePreset = kThemePresets.firstWhere(
      (p) => p.id == _settings.theme,
      orElse: () => kThemePresets.first,
    );
    final previewCustomMode = _isCustomTabActiveForSettings(_settings);
    final bg = previewCustomMode
        ? hexToColor(_settings.customBgColor, activePreset.bgColor)
        : (_activeTabIndex == 1
            ? kThemePresets.firstWhere((p) => p.id == 'neon_wave', orElse: () => activePreset).bgColor
            : activePreset.bgColor);
    final bgEnd = previewCustomMode
        ? (_settings.useGradientBg ? hexToColor(_settings.customBgGradientEnd, bg) : null)
        : (_activeTabIndex == 1
            ? kThemePresets.firstWhere((p) => p.id == 'neon_wave', orElse: () => activePreset).bgGradientEnd
            : activePreset.bgGradientEnd);
    final keyBg = previewCustomMode
        ? hexToColor(_settings.customKeyBgColor, activePreset.keyColor)
        : (_activeTabIndex == 1
            ? kThemePresets.firstWhere((p) => p.id == 'neon_wave', orElse: () => activePreset).keyColor
            : activePreset.keyColor);
    final keyText = previewCustomMode
        ? hexToColor(_settings.customKeyTextColor, activePreset.keyTextColor)
        : activePreset.keyTextColor;
    final border = previewCustomMode
        ? hexToColor(_settings.customBorderColor, activePreset.borderColor)
        : (_activeTabIndex == 1
            ? kThemePresets.firstWhere((p) => p.id == 'neon_wave', orElse: () => activePreset).borderColor
            : activePreset.borderColor);
    final glow = previewCustomMode
        ? hexToColor(_settings.customGlowColor, activePreset.glowColor)
        : activePreset.glowColor;

    final waveEnabled = previewCustomMode
        ? _settings.customWaveEnabled
        : (_settings.neonWaveEnabled || _settings.theme == 'neon_wave' || _activeTabIndex == 1);
    final waveStyle = previewCustomMode ? _settings.customWaveStyle : _settings.waveStyle;
    final waveC1 = hexToColor(previewCustomMode ? _settings.customWaveColor1 : _settings.waveColor1, const Color(0xFF00F5FF));
    final waveC2 = hexToColor(previewCustomMode ? _settings.customWaveColor2 : _settings.waveColor2, const Color(0xFF7B61FF));
    final waveC3 = hexToColor(previewCustomMode ? _settings.customWaveColor3 : _settings.waveColor3, const Color(0xFFFF2CF5));
    final waveRadiusDp = previewCustomMode ? _settings.customWaveRadiusDp : _settings.waveRadiusDp;
    final keyOpacity = waveEnabled
        ? (previewCustomMode ? _settings.customWaveKeyOpacity : _settings.waveKeyOpacity).clamp(0.4, 1.0)
        : 0.92;
    final styleLabel = AppL10n.waveStyleLabel(waveStyle);

    final hasBgImage = _settings.customBgImagePath.isNotEmpty && File(_settings.customBgImagePath).existsSync();
    final isPastelDream = !previewCustomMode && !hasBgImage && _settings.theme == 'pastel_dream';
    final effectiveKeyOpacity = isPastelDream ? 0.84 : keyOpacity;

    return Container(
      key: _previewBoxKey,
      margin: const EdgeInsets.fromLTRB(16, 12, 16, 8),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(16),
        image: hasBgImage
            ? DecorationImage(
                image: FileImage(File(_settings.customBgImagePath)),
                fit: BoxFit.cover,
                colorFilter: ColorFilter.mode(
                  Colors.black.withValues(alpha: _settings.bgImageDimAlpha),
                  BlendMode.darken,
                ),
              )
            : null,
        color: !hasBgImage && bgEnd == null ? bg : null,
        gradient: !hasBgImage && bgEnd != null
            ? LinearGradient(
                colors: isPastelDream
                    ? const [Color(0xFFFBCFE8), Color(0xFFE9D5FF), Color(0xFFC7E8FF), Color(0xFFFCE7F3)]
                    : [bg, bgEnd],
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
              )
            : null,
        border: Border.all(color: (waveEnabled ? waveC1 : glow).withValues(alpha: 0.6)),
      ),
      clipBehavior: Clip.antiAlias,
      child: Stack(
        children: [
          if (isPastelDream)
            const Positioned.fill(
              child: CustomPaint(painter: _PastelDreamBackdropPainter()),
            ),
          if (waveEnabled)
            Positioned.fill(
              child: AnimatedBuilder(
                animation: _waveAnimController,
                builder: (context, _) {
                  // When idle before first tap, display a soft static center wave preview so colors & type are always visible
                  final idleGlow = _waveAnimController.isAnimating || _waveAnimController.value > 0.0
                      ? _waveAnimController.value
                      : 0.42;
                  return CustomPaint(
                    painter: _LiveWavePainter(
                      progress: idleGlow,
                      originRatio: _waveOrigin,
                      style: waveStyle,
                      c1: waveC1,
                      c2: waveC2,
                      c3: waveC3,
                      radiusRatio: (waveRadiusDp / 240.0).clamp(0.35, 1.0),
                    ),
                  );
                },
              ),
            ),
          Padding(
            padding: const EdgeInsets.all(10),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceAround,
                        children: ['✍', '🙂', 'GIF', '🎭', '📋'].map((icon) {
                          return Text(icon, style: TextStyle(color: glow, fontSize: 11.5, fontWeight: FontWeight.bold));
                        }).toList(),
                      ),
                    ),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
                      decoration: BoxDecoration(
                        color: Colors.black.withValues(alpha: 0.35),
                        borderRadius: BorderRadius.circular(10),
                        border: Border.all(color: (waveEnabled ? waveC1 : glow).withValues(alpha: 0.45)),
                      ),
                      child: Text(
                        waveEnabled
                            ? '${previewCustomMode ? AppL10n.t("Custom", "कस्टम") : AppL10n.t("Neon", "नियॉन")}: $styleLabel'
                            : AppL10n.tapKeys,
                        style: TextStyle(
                          color: waveEnabled ? waveC1 : keyText.withValues(alpha: 0.85),
                          fontSize: 9.5,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                if (_settings.showNumberRow) ...[
                  _previewRow(['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'], keyBg, keyText, border, glow, effectiveKeyOpacity),
                  const SizedBox(height: 4),
                ],
                _previewRow(['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'], keyBg, keyText, border, glow, effectiveKeyOpacity),
                const SizedBox(height: 4),
                _previewRow(['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L'], keyBg, keyText, border, glow, effectiveKeyOpacity),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _previewRow(
    List<String> keys,
    Color keyBg,
    Color keyText,
    Color border,
    Color glow,
    double keyOpacity,
  ) {
    final fontFamily = _settings.fontStyle == 'mono'
        ? 'monospace'
        : (_settings.fontStyle == 'serif' ? 'serif' : null);
    return Row(
      children: keys.map((k) {
        final isPressed = _pressedPreviewKey == k;
        return Expanded(
          child: GestureDetector(
            onTapDown: (details) {
              final box = _previewBoxKey.currentContext?.findRenderObject() as RenderBox?;
              Offset origin = const Offset(0.5, 0.58);
              if (box != null && box.size.width > 0 && box.size.height > 0) {
                final local = box.globalToLocal(details.globalPosition);
                origin = Offset(
                  (local.dx / box.size.width).clamp(0.05, 0.95),
                  (local.dy / box.size.height).clamp(0.15, 0.95),
                );
              }
              setState(() => _pressedPreviewKey = k);
              _triggerPreviewWave(origin);
              Future.delayed(const Duration(milliseconds: 160), () {
                if (mounted && _pressedPreviewKey == k) {
                  setState(() => _pressedPreviewKey = null);
                }
              });
            },
            child: AnimatedScale(
              scale: isPressed ? 1.08 : 1.0,
              duration: const Duration(milliseconds: 70),
              child: Container(
                margin: EdgeInsets.symmetric(horizontal: _settings.keySpacingDp.clamp(1.0, 5.0) * 0.6),
                height: 28,
                alignment: Alignment.center,
                decoration: BoxDecoration(
                  color: isPressed ? glow.withValues(alpha: 0.32) : keyBg.withValues(alpha: keyOpacity),
                  borderRadius: BorderRadius.circular(_settings.keyCornerRadiusDp),
                  border: Border.all(
                    color: isPressed ? glow : border,
                    width: (isPressed ? _settings.keyBorderWidthDp + 0.8 : _settings.keyBorderWidthDp).clamp(0.5, 3.0),
                  ),
                ),
                child: Text(
                  k,
                  style: TextStyle(
                    color: isPressed ? glow : keyText,
                    fontSize: (_settings.keyTextSizeSp * 0.65).clamp(10.0, 15.0),
                    fontFamily: fontFamily,
                    fontWeight: _settings.fontStyle == 'bold' || isPressed ? FontWeight.bold : FontWeight.w500,
                  ),
                ),
              ),
            ),
          ),
        );
      }).toList(),
    );
  }

  Widget _buildPresetsGrid() {
    return GridView.builder(
      padding: const EdgeInsets.all(16),
      gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
        crossAxisCount: 2,
        crossAxisSpacing: 14,
        mainAxisSpacing: 14,
        childAspectRatio: 0.86,
      ),
      itemCount: kThemePresets.length,
      itemBuilder: (context, index) {
        final preset = kThemePresets[index];
        final isSelected = !_settings.useCustomTheme && _settings.theme == preset.id;
        return Card(
          elevation: isSelected ? 4 : 1,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(16),
            side: BorderSide(
              color: isSelected ? preset.glowColor : Colors.transparent,
              width: 2,
            ),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: ClipRRect(
                  borderRadius: const BorderRadius.vertical(top: Radius.circular(16)),
                  child: Container(
                    decoration: BoxDecoration(
                      color: preset.bgGradientEnd == null ? preset.bgColor : null,
                      gradient: preset.bgGradientEnd != null
                          ? LinearGradient(
                              colors: preset.id == 'pastel_dream'
                                  ? const [Color(0xFFFBCFE8), Color(0xFFE9D5FF), Color(0xFFC7E8FF), Color(0xFFFCE7F3)]
                                  : [preset.bgColor, preset.bgGradientEnd!],
                              begin: Alignment.topLeft,
                              end: Alignment.bottomRight,
                            )
                          : null,
                    ),
                    child: Stack(
                      children: [
                        if (preset.id == 'pastel_dream')
                          const Positioned.fill(
                            child: CustomPaint(painter: _PastelDreamBackdropPainter()),
                          ),
                        Center(
                          child: Container(
                            padding: const EdgeInsets.symmetric(horizontal: 22, vertical: 10),
                            decoration: BoxDecoration(
                              color: preset.id == 'pastel_dream'
                                  ? preset.keyColor.withValues(alpha: 0.88)
                                  : preset.keyColor,
                              borderRadius: BorderRadius.circular(10),
                              border: Border.all(color: preset.borderColor),
                              boxShadow: [
                                BoxShadow(
                                  color: preset.glowColor.withValues(alpha: preset.id == 'pastel_dream' ? 0.30 : 0.45),
                                  blurRadius: 12,
                                  spreadRadius: 1,
                                ),
                              ],
                            ),
                            child: Text(
                              'Aa',
                              style: TextStyle(
                                color: preset.id == 'pastel_dream' ? preset.keyTextColor : preset.glowColor,
                                fontSize: 26,
                                fontWeight: FontWeight.bold,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.all(10),
                child: Column(
                  children: [
                    Text(
                      preset.id == 'neon_wave'
                          ? '${AppL10n.presetName(preset.id, preset.name)} ✨'
                          : AppL10n.presetName(preset.id, preset.name),
                      style: const TextStyle(fontWeight: FontWeight.bold),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                    const SizedBox(height: 6),
                    if (preset.id == 'neon_wave')
                      Row(
                        children: [
                          Expanded(
                            child: FilledButton.tonal(
                              onPressed: () => _applyPreset(preset),
                              style: FilledButton.styleFrom(
                                minimumSize: const Size(0, 34),
                                padding: const EdgeInsets.symmetric(horizontal: 6),
                              ),
                              child: Text(isSelected ? AppL10n.activeCheck : AppL10n.apply),
                            ),
                          ),
                          const SizedBox(width: 6),
                          IconButton.filledTonal(
                            tooltip: AppL10n.editNeonWaveTooltip,
                            onPressed: _editNeonWavePreset,
                            icon: const Icon(Icons.edit, size: 18),
                          ),
                        ],
                      )
                    else
                      FilledButton.tonal(
                        onPressed: () => _applyPreset(preset),
                        style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(34)),
                        child: Text(isSelected ? AppL10n.activeCheck : AppL10n.apply),
                      ),
                  ],
                ),
              ),
            ],
          ),
        );
      },
    );
  }

  Widget _buildNeonWaveStudio() {
    final waveActive = !_settings.useCustomTheme && (_settings.neonWaveEnabled || _settings.theme == 'neon_wave');
    final w1 = hexToColor(_settings.waveColor1, const Color(0xFF00F5FF));
    final w2 = hexToColor(_settings.waveColor2, const Color(0xFF7B61FF));
    final w3 = hexToColor(_settings.waveColor3, const Color(0xFFFF2CF5));

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Card(
          elevation: 0,
          color: Theme.of(context).colorScheme.surfaceContainerHighest.withValues(alpha: 0.45),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
            child: Column(
              children: [
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  secondary: Icon(Icons.waves, color: waveActive ? w1 : null),
                  title: Text(AppL10n.enableNeonWave, style: const TextStyle(fontWeight: FontWeight.bold)),
                  subtitle: Text(AppL10n.enableNeonWaveSub),
                  value: waveActive,
                  onChanged: (v) {
                    _saveCustom(_settings.copyWith(
                      useCustomTheme: false,
                      neonWaveEnabled: v,
                      theme: (!v && _settings.theme == 'neon_wave')
                          ? 'default_standard'
                          : _settings.theme,
                    ));
                  },
                ),
                const SizedBox(height: 6),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Row(
                      children: [
                        Container(width: 14, height: 14, decoration: BoxDecoration(color: w1, shape: BoxShape.circle)),
                        const SizedBox(width: 6),
                        Container(width: 14, height: 14, decoration: BoxDecoration(color: w2, shape: BoxShape.circle)),
                        const SizedBox(width: 6),
                        Container(width: 14, height: 14, decoration: BoxDecoration(color: w3, shape: BoxShape.circle)),
                        const SizedBox(width: 10),
                        Text(
                          AppL10n.waveStyleLabel(_settings.waveStyle),
                          style: const TextStyle(fontWeight: FontWeight.w600),
                        ),
                      ],
                    ),
                    TextButton.icon(
                      onPressed: _resetNeonWaveToDefault,
                      icon: const Icon(Icons.restart_alt, size: 18),
                      label: Text(AppL10n.resetDefault),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 14),
        ..._buildWaveCustomizationWidgets(
          style: _settings.waveStyle,
          color1: _settings.waveColor1,
          color2: _settings.waveColor2,
          color3: _settings.waveColor3,
          durationMs: _settings.waveDurationMs,
          radiusDp: _settings.waveRadiusDp,
          keyOpacity: _settings.waveKeyOpacity,
          onStyleChanged: (id) => _saveCustom(_settings.copyWith(waveStyle: id, neonWaveEnabled: true, useCustomTheme: false)),
          onColor1Changed: (hex) => _saveCustom(_settings.copyWith(waveColor1: hex, neonWaveEnabled: true, useCustomTheme: false)),
          onColor2Changed: (hex) => _saveCustom(_settings.copyWith(waveColor2: hex, neonWaveEnabled: true, useCustomTheme: false)),
          onColor3Changed: (hex) => _saveCustom(_settings.copyWith(waveColor3: hex, neonWaveEnabled: true, useCustomTheme: false)),
          onDurationChanged: (v) => _saveCustom(_settings.copyWith(waveDurationMs: v, neonWaveEnabled: true, useCustomTheme: false)),
          onRadiusChanged: (v) => _saveCustom(_settings.copyWith(waveRadiusDp: v, neonWaveEnabled: true, useCustomTheme: false)),
          onKeyOpacityChanged: (v) => _saveCustom(_settings.copyWith(waveKeyOpacity: v, neonWaveEnabled: true, useCustomTheme: false)),
        ),
      ],
    );
  }

  List<Widget> _buildWaveCustomizationWidgets({
    required String style,
    required String color1,
    required String color2,
    required String color3,
    required double durationMs,
    required double radiusDp,
    required double keyOpacity,
    required ValueChanged<String> onStyleChanged,
    required ValueChanged<String> onColor1Changed,
    required ValueChanged<String> onColor2Changed,
    required ValueChanged<String> onColor3Changed,
    required ValueChanged<double> onDurationChanged,
    required ValueChanged<double> onRadiusChanged,
    required ValueChanged<double> onKeyOpacityChanged,
  }) {
    return [
      Text(AppL10n.selectWaveType, style: Theme.of(context).textTheme.titleSmall?.copyWith(fontWeight: FontWeight.bold)),
      const SizedBox(height: 8),
      Wrap(
        spacing: 10,
        runSpacing: 10,
        children: _waveStyles.map((item) {
          final selected = style == item.id;
          return InkWell(
            borderRadius: BorderRadius.circular(14),
            onTap: () => onStyleChanged(item.id),
            child: Container(
              width: (MediaQuery.sizeOf(context).width - 42) / 2,
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(14),
                color: selected
                    ? Theme.of(context).colorScheme.primaryContainer.withValues(alpha: 0.75)
                    : Theme.of(context).colorScheme.surfaceContainerHighest.withValues(alpha: 0.35),
                border: Border.all(
                  color: selected ? Theme.of(context).colorScheme.primary : Colors.transparent,
                  width: 1.8,
                ),
              ),
              child: Row(
                children: [
                  Icon(
                    item.icon,
                    size: 22,
                    color: selected ? Theme.of(context).colorScheme.primary : null,
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          AppL10n.waveStyleLabel(item.id),
                          style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 13),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                        Text(
                          AppL10n.waveStyleSub(item.id),
                          style: Theme.of(context).textTheme.bodySmall,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          );
        }).toList(),
      ),
      const Divider(height: 24),
      if (style == 'rainbow')
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: Text(
            AppL10n.prismRgbHint,
            style: Theme.of(context).textTheme.bodySmall?.copyWith(fontStyle: FontStyle.italic),
          ),
        ),
      _colorRow(AppL10n.wavePeakColor, color1, onColor1Changed),
      _colorRow(AppL10n.waveMidColor, color2, onColor2Changed),
      _colorRow(AppL10n.waveTrailColor, color3, onColor3Changed),
      const Divider(height: 24),
      _sliderTile(AppL10n.waveSpeedLabel(durationMs.round()), durationMs, 450, 1500, onDurationChanged),
      _sliderTile(AppL10n.waveReachLabel(radiusDp.round()), radiusDp, 80, 240, onRadiusChanged),
      _sliderTile(AppL10n.keyOpacityLabel((keyOpacity * 100).round()), keyOpacity, 0.40, 1.0, onKeyOpacityChanged),
    ];
  }

  Widget _buildCustomStudio() {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        SwitchListTile(
          title: Text(AppL10n.useCustomTheme),
          subtitle: Text(AppL10n.useCustomThemeSub),
          value: _settings.useCustomTheme,
          onChanged: (v) => _saveCustom(_settings.copyWith(useCustomTheme: v)),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(vertical: 4),
          child: OutlinedButton.icon(
            onPressed: _resetCustomStudioToDefault,
            icon: const Icon(Icons.restore),
            label: Text(AppL10n.resetCustomStudio),
          ),
        ),
        SwitchListTile(
          title: Text(AppL10n.customWaveTitle),
          subtitle: Text(AppL10n.customWaveSub),
          value: _settings.customWaveEnabled,
          onChanged: (v) => _saveCustom(_settings.copyWith(customWaveEnabled: v, useCustomTheme: true)),
        ),
        if (_settings.customWaveEnabled) ...[
          const SizedBox(height: 8),
          ..._buildWaveCustomizationWidgets(
            style: _settings.customWaveStyle,
            color1: _settings.customWaveColor1,
            color2: _settings.customWaveColor2,
            color3: _settings.customWaveColor3,
            durationMs: _settings.customWaveDurationMs,
            radiusDp: _settings.customWaveRadiusDp,
            keyOpacity: _settings.customWaveKeyOpacity,
            onStyleChanged: (id) => _saveCustom(_settings.copyWith(customWaveStyle: id, customWaveEnabled: true, useCustomTheme: true)),
            onColor1Changed: (hex) => _saveCustom(_settings.copyWith(customWaveColor1: hex, customWaveEnabled: true, useCustomTheme: true)),
            onColor2Changed: (hex) => _saveCustom(_settings.copyWith(customWaveColor2: hex, customWaveEnabled: true, useCustomTheme: true)),
            onColor3Changed: (hex) => _saveCustom(_settings.copyWith(customWaveColor3: hex, customWaveEnabled: true, useCustomTheme: true)),
            onDurationChanged: (v) => _saveCustom(_settings.copyWith(customWaveDurationMs: v, customWaveEnabled: true, useCustomTheme: true)),
            onRadiusChanged: (v) => _saveCustom(_settings.copyWith(customWaveRadiusDp: v, customWaveEnabled: true, useCustomTheme: true)),
            onKeyOpacityChanged: (v) => _saveCustom(_settings.copyWith(customWaveKeyOpacity: v, customWaveEnabled: true, useCustomTheme: true)),
          ),
          const Divider(height: 24),
        ],
        SwitchListTile(
          title: Text(AppL10n.gradientBg),
          value: _settings.useGradientBg,
          onChanged: (v) => _saveCustom(_settings.copyWith(useGradientBg: v, useCustomTheme: true)),
        ),
        const SizedBox(height: 8),
        _colorRow(AppL10n.bgColor, _settings.customBgColor, (hex) {
          _saveCustom(_settings.copyWith(customBgColor: hex, useCustomTheme: true));
        }),
        if (_settings.useGradientBg)
          _colorRow(AppL10n.gradientEndColor, _settings.customBgGradientEnd, (hex) {
            _saveCustom(_settings.copyWith(customBgGradientEnd: hex, useCustomTheme: true));
          }),
        _colorRow(AppL10n.keyFillColor, _settings.customKeyBgColor, (hex) {
          _saveCustom(_settings.copyWith(customKeyBgColor: hex, useCustomTheme: true));
        }),
        _colorRow(AppL10n.keyTextColor, _settings.customKeyTextColor, (hex) {
          _saveCustom(_settings.copyWith(customKeyTextColor: hex, useCustomTheme: true));
        }),
        _colorRow(AppL10n.keyBorderColor, _settings.customBorderColor, (hex) {
          _saveCustom(_settings.copyWith(customBorderColor: hex, useCustomTheme: true));
        }),
        _colorRow(AppL10n.glowAccentColor, _settings.customGlowColor, (hex) {
          _saveCustom(_settings.copyWith(customGlowColor: hex, useCustomTheme: true));
        }),
        const Divider(height: 24),
        ListTile(
          leading: const Icon(Icons.wallpaper),
          title: Text(AppL10n.customBgImage),
          subtitle: Text(_settings.customBgImagePath.isEmpty ? AppL10n.customBgImageEmpty : AppL10n.customBgImageActive),
          trailing: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (_settings.customBgImagePath.isNotEmpty) ...[
                IconButton(
                  tooltip: AppL10n.recrop,
                  icon: const Icon(Icons.crop),
                  onPressed: _recropExistingImage,
                ),
                IconButton(
                  tooltip: AppL10n.remove,
                  icon: const Icon(Icons.delete_outline),
                  onPressed: _clearBackgroundImage,
                ),
              ],
              FilledButton.tonal(
                onPressed: _pickBackgroundImage,
                child: Text(_settings.customBgImagePath.isEmpty ? AppL10n.selectAndCrop : AppL10n.change),
              ),
            ],
          ),
        ),
        if (_settings.customBgImagePath.isNotEmpty)
          _sliderTile(
            AppL10n.bgDimOverlay,
            _settings.bgImageDimAlpha,
            0.1,
            0.85,
            (v) => _saveCustom(_settings.copyWith(bgImageDimAlpha: v)),
          ),
        const Divider(height: 24),
        _sliderTile(
          AppL10n.kbHeightLabel(_settings.keyboardHeightDp.round()),
          _settings.keyboardHeightDp,
          260,
          400,
          (v) => _saveCustom(_settings.copyWith(keyboardHeightDp: v)),
        ),
        _sliderTile(
          AppL10n.cornerRadiusLabel(_settings.keyCornerRadiusDp.round()),
          _settings.keyCornerRadiusDp,
          0,
          22,
          (v) => _saveCustom(_settings.copyWith(keyCornerRadiusDp: v)),
        ),
        _sliderTile(
          AppL10n.borderWidthLabel(_settings.keyBorderWidthDp.toStringAsFixed(1)),
          _settings.keyBorderWidthDp,
          0,
          3,
          (v) => _saveCustom(_settings.copyWith(keyBorderWidthDp: v)),
        ),
        _sliderTile(
          AppL10n.keySpacingLabel(_settings.keySpacingDp.toStringAsFixed(1)),
          _settings.keySpacingDp,
          1,
          6,
          (v) => _saveCustom(_settings.copyWith(keySpacingDp: v)),
        ),
        _sliderTile(
          AppL10n.keyLabelSizeLabel(_settings.keyTextSizeSp.round()),
          _settings.keyTextSizeSp,
          14,
          24,
          (v) => _saveCustom(_settings.copyWith(keyTextSizeSp: v)),
        ),
        const SizedBox(height: 8),
        ListTile(
          leading: const Icon(Icons.font_download_outlined),
          title: Text(AppL10n.fontStyle),
          trailing: DropdownButton<String>(
            value: _settings.fontStyle,
            items: [
              DropdownMenuItem(value: 'sans', child: Text(AppL10n.fontSans)),
              DropdownMenuItem(value: 'serif', child: Text(AppL10n.fontSerif)),
              DropdownMenuItem(value: 'mono', child: Text(AppL10n.fontMono)),
              DropdownMenuItem(value: 'bold', child: Text(AppL10n.fontBold)),
            ],
            onChanged: (v) {
              if (v != null) _saveCustom(_settings.copyWith(fontStyle: v));
            },
          ),
        ),
      ],
    );
  }

  Widget _colorRow(String label, String currentHex, ValueChanged<String> onPick) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 6),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: const TextStyle(fontWeight: FontWeight.w600)),
          const SizedBox(height: 6),
          SizedBox(
            height: 36,
            child: ListView.separated(
              scrollDirection: Axis.horizontal,
              itemCount: _palette.length,
              separatorBuilder: (_, _) => const SizedBox(width: 8),
              itemBuilder: (_, idx) {
                final c = _palette[idx];
                final hex = colorToHex(c);
                final selected = hex.toUpperCase() == currentHex.toUpperCase();
                return GestureDetector(
                  onTap: () => onPick(hex),
                  child: Container(
                    width: 34,
                    height: 34,
                    decoration: BoxDecoration(
                      color: c,
                      shape: BoxShape.circle,
                      border: Border.all(
                        color: selected ? Theme.of(context).colorScheme.primary : Colors.grey.shade400,
                        width: selected ? 3 : 1,
                      ),
                    ),
                    child: selected
                        ? Icon(Icons.check, size: 16, color: c.computeLuminance() > 0.5 ? Colors.black : Colors.white)
                        : null,
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }

  Widget _sliderTile(String title, double value, double min, double max, ValueChanged<double> onChanged) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: const EdgeInsets.only(left: 16, top: 8),
          child: Text(title, style: const TextStyle(fontWeight: FontWeight.w500)),
        ),
        Slider(value: value.clamp(min, max), min: min, max: max, onChanged: onChanged),
      ],
    );
  }
}

class _LiveWavePainter extends CustomPainter {
  final double progress;
  final Offset originRatio;
  final String style;
  final Color c1;
  final Color c2;
  final Color c3;
  final double radiusRatio;

  const _LiveWavePainter({
    required this.progress,
    required this.originRatio,
    required this.style,
    required this.c1,
    required this.c2,
    required this.c3,
    required this.radiusRatio,
  });

  @override
  void paint(Canvas canvas, Size size) {
    final t = progress.clamp(0.0, 1.0);
    final eased = 1.0 - (1.0 - t) * (1.0 - t) * (1.0 - t);
    final maxR = size.shortestSide * (0.55 + radiusRatio * 0.90);
    final outerR = 14.0 + eased * (maxR - 14.0);
    final fade = ((1.0 - t * 0.85) * (1.0 - t * 0.25)).clamp(0.0, 1.0);
    if (fade <= 0.01) return;

    final center = Offset(originRatio.dx * size.width, originRatio.dy * size.height);
    final paint = Paint();

    switch (style) {
      case 'ring':
        final rect = Rect.fromCircle(center: center, radius: outerR);
        paint.shader = RadialGradient(
          colors: [
            Colors.transparent,
            c2.withValues(alpha: 0.14 * fade),
            c1.withValues(alpha: 0.95 * fade),
            c3.withValues(alpha: 0.72 * fade),
            Colors.transparent,
          ],
          stops: const [0.0, 0.56, 0.78, 0.90, 1.0],
        ).createShader(rect);
        canvas.drawCircle(center, outerR, paint);
        break;
      case 'horizontal':
        final rect = Rect.fromCenter(center: center, width: outerR * 2.5, height: 32.0 * (1.1 - t * 0.2));
        paint.shader = LinearGradient(
          colors: [
            Colors.transparent,
            c3.withValues(alpha: 0.68 * fade),
            c1.withValues(alpha: 0.92 * fade),
            c2.withValues(alpha: 0.68 * fade),
            Colors.transparent,
          ],
          stops: const [0.0, 0.22, 0.50, 0.78, 1.0],
        ).createShader(rect);
        canvas.drawRect(rect, paint);
        break;
      case 'cross':
        final armThick = 24.0 * (1.1 - t * 0.2);
        final hRect = Rect.fromCenter(center: center, width: outerR * 2.3, height: armThick);
        paint.shader = LinearGradient(
          colors: [
            Colors.transparent,
            c3.withValues(alpha: 0.68 * fade),
            c1.withValues(alpha: 0.92 * fade),
            c2.withValues(alpha: 0.68 * fade),
            Colors.transparent,
          ],
          stops: const [0.0, 0.22, 0.50, 0.78, 1.0],
        ).createShader(hRect);
        canvas.drawRect(hRect, paint);

        final vRect = Rect.fromCenter(center: center, width: armThick, height: outerR * 1.9);
        paint.shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [
            Colors.transparent,
            c3.withValues(alpha: 0.68 * fade),
            c1.withValues(alpha: 0.92 * fade),
            c2.withValues(alpha: 0.68 * fade),
            Colors.transparent,
          ],
          stops: const [0.0, 0.22, 0.50, 0.78, 1.0],
        ).createShader(vRect);
        canvas.drawRect(vRect, paint);
        break;
      case 'rainbow':
        final rect = Rect.fromCircle(center: center, radius: outerR);
        paint.shader = RadialGradient(
          colors: [
            const Color(0xFF00F5FF).withValues(alpha: 0.50 * fade),
            const Color(0xFF7B61FF).withValues(alpha: 0.75 * fade),
            const Color(0xFFFF2CF5).withValues(alpha: 0.88 * fade),
            const Color(0xFFFFC400).withValues(alpha: 0.70 * fade),
            const Color(0xFF39FF14).withValues(alpha: 0.52 * fade),
            Colors.transparent,
          ],
          stops: const [0.0, 0.26, 0.50, 0.72, 0.88, 1.0],
        ).createShader(rect);
        canvas.drawCircle(center, outerR, paint);
        break;
      default:
        final rect = Rect.fromCircle(center: center, radius: outerR);
        paint.shader = RadialGradient(
          colors: [
            c1.withValues(alpha: 0.25 * fade),
            c2.withValues(alpha: 0.60 * fade),
            c1.withValues(alpha: 0.88 * fade),
            c3.withValues(alpha: 0.48 * fade),
            Colors.transparent,
          ],
          stops: const [0.0, 0.35, 0.68, 0.88, 1.0],
        ).createShader(rect);
        canvas.drawCircle(center, outerR, paint);
        break;
    }
  }

  @override
  bool shouldRepaint(covariant _LiveWavePainter oldDelegate) {
    return oldDelegate.progress != progress ||
        oldDelegate.originRatio != originRatio ||
        oldDelegate.style != style ||
        oldDelegate.c1 != c1 ||
        oldDelegate.c2 != c2 ||
        oldDelegate.c3 != c3 ||
        oldDelegate.radiusRatio != radiusRatio;
  }
}

class _PastelDreamBackdropPainter extends CustomPainter {
  const _PastelDreamBackdropPainter();

  @override
  void paint(Canvas canvas, Size size) {
    final wf = size.width;
    final hf = size.height;
    final minDim = wf < hf ? wf : hf;

    final bubbles = [
      (0.18, 0.16, 0.24, const Color(0x88FFFFFF), true),
      (0.56, 0.14, 0.22, const Color(0x78C4F1FE), true),
      (0.84, 0.28, 0.26, const Color(0x88F5D0FE), true),
      (0.76, 0.66, 0.30, const Color(0x8CF0ABFC), true),
      (0.30, 0.76, 0.26, const Color(0x80FEF08A), false),
      (0.15, 0.58, 0.20, const Color(0x80FBCFE8), true),
    ];

    final paint = Paint();
    final rimPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.4
      ..color = Colors.white.withValues(alpha: 0.45);

    for (final (rx, ry, rr, color, hasRim) in bubbles) {
      final center = Offset(rx * wf, ry * hf);
      final r = rr * minDim;
      paint.shader = RadialGradient(
        colors: [
          Colors.white.withValues(alpha: 0.16),
          color,
          Colors.transparent,
        ],
        stops: const [0.0, 0.72, 1.0],
      ).createShader(Rect.fromCircle(center: center, radius: r));
      canvas.drawCircle(center, r, paint);
      if (hasRim) {
        canvas.drawCircle(center, r * 0.88, rimPaint);
      }
    }

    final sparklePaint = Paint()..color = Colors.white.withValues(alpha: 0.85);
    const sparkles = [
      (0.14, 0.28), (0.32, 0.18), (0.48, 0.32),
      (0.68, 0.20), (0.86, 0.45), (0.72, 0.82),
      (0.40, 0.86), (0.22, 0.66),
    ];
    final sr = (minDim * 0.032).clamp(3.0, 7.0);
    for (final (sx, sy) in sparkles) {
      final cx = sx * wf;
      final cy = sy * hf;
      final inner = sr * 0.28;
      final path = Path()
        ..moveTo(cx, cy - sr)
        ..lineTo(cx + inner, cy - inner)
        ..lineTo(cx + sr, cy)
        ..lineTo(cx + inner, cy + inner)
        ..lineTo(cx, cy + sr)
        ..lineTo(cx - inner, cy + inner)
        ..lineTo(cx - sr, cy)
        ..lineTo(cx - inner, cy - inner)
        ..close();
      canvas.drawPath(path, sparklePaint);
    }
  }

  @override
  bool shouldRepaint(covariant _PastelDreamBackdropPainter oldDelegate) => false;
}
