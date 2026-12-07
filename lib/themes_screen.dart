import 'dart:io';
import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'data/theme_presets.dart';
import 'models/keyboard_settings.dart';
import 'services/platform_bridge.dart';

class ThemesScreen extends StatefulWidget {
  const ThemesScreen({super.key});

  @override
  State<ThemesScreen> createState() => _ThemesScreenState();
}

class _ThemesScreenState extends State<ThemesScreen> with SingleTickerProviderStateMixin {
  late TabController _tabController;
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
    Color(0xFF39FF14),
    Color(0xFFFF00FF),
    Color(0xFFFB923C),
    Color(0xFFE11D48),
    Color(0xFF6366F1),
    Color(0xFF111827),
  ];

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
    _load();
  }

  @override
  void dispose() {
    _tabController.dispose();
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
      _settings = _settings.copyWith(theme: preset.id, useCustomTheme: false);
    });
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('${preset.name} theme applied!'), duration: const Duration(seconds: 1)),
    );
  }

  Future<void> _saveCustom(KeyboardSettings updated) async {
    setState(() => _settings = updated);
    await PlatformBridge.updateSettings(updated.toMap());
  }

  Future<void> _pickBackgroundImage() async {
    final picker = ImagePicker();
    final picked = await picker.pickImage(source: ImageSource.gallery, maxWidth: 1440, imageQuality: 85);
    if (picked == null) return;
    final savedPath = await PlatformBridge.saveCustomBgImage(picked.path);
    if (savedPath != null && mounted) {
      await _saveCustom(_settings.copyWith(customBgImagePath: savedPath, useCustomTheme: true));
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Custom keyboard background applied!')),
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
        title: const Text('Themes & Layout Studio'),
        centerTitle: true,
        bottom: TabBar(
          controller: _tabController,
          tabs: const [
            Tab(icon: Icon(Icons.palette_outlined), text: 'Presets'),
            Tab(icon: Icon(Icons.tune), text: 'Custom Studio'),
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
    final bg = _settings.useCustomTheme
        ? hexToColor(_settings.customBgColor, activePreset.bgColor)
        : activePreset.bgColor;
    final bgEnd = _settings.useCustomTheme
        ? (_settings.useGradientBg ? hexToColor(_settings.customBgGradientEnd, bg) : null)
        : activePreset.bgGradientEnd;
    final keyBg = _settings.useCustomTheme
        ? hexToColor(_settings.customKeyBgColor, activePreset.keyColor)
        : activePreset.keyColor;
    final keyText = _settings.useCustomTheme
        ? hexToColor(_settings.customKeyTextColor, activePreset.keyTextColor)
        : activePreset.keyTextColor;
    final border = _settings.useCustomTheme
        ? hexToColor(_settings.customBorderColor, activePreset.borderColor)
        : activePreset.borderColor;
    final glow = _settings.useCustomTheme
        ? hexToColor(_settings.customGlowColor, activePreset.glowColor)
        : activePreset.glowColor;

    final hasBgImage = _settings.customBgImagePath.isNotEmpty && File(_settings.customBgImagePath).existsSync();

    return Container(
      margin: const EdgeInsets.fromLTRB(16, 12, 16, 8),
      padding: const EdgeInsets.all(10),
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
            ? LinearGradient(colors: [bg, bgEnd], begin: Alignment.topLeft, end: Alignment.bottomRight)
            : null,
        border: Border.all(color: glow.withValues(alpha: 0.5)),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceAround,
            children: ['✨ AI', '🙂', 'GIF', '🎭', '📋', '💬'].map((icon) {
              return Text(icon, style: TextStyle(color: glow, fontSize: 12, fontWeight: FontWeight.bold));
            }).toList(),
          ),
          const SizedBox(height: 8),
          if (_settings.showNumberRow) ...[
            _previewRow(['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'], keyBg, keyText, border),
            const SizedBox(height: 4),
          ],
          _previewRow(['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'], keyBg, keyText, border),
          const SizedBox(height: 4),
          _previewRow(['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L'], keyBg, keyText, border),
        ],
      ),
    );
  }

  Widget _previewRow(List<String> keys, Color keyBg, Color keyText, Color border) {
    final fontFamily = _settings.fontStyle == 'mono'
        ? 'monospace'
        : (_settings.fontStyle == 'serif' ? 'serif' : null);
    return Row(
      children: keys.map((k) {
        return Expanded(
          child: Container(
            margin: EdgeInsets.symmetric(horizontal: _settings.keySpacingDp.clamp(1.0, 5.0) * 0.6),
            height: 28,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              color: keyBg.withValues(alpha: 0.9),
              borderRadius: BorderRadius.circular(_settings.keyCornerRadiusDp),
              border: Border.all(color: border, width: _settings.keyBorderWidthDp.clamp(0.5, 3.0)),
            ),
            child: Text(
              k,
              style: TextStyle(
                color: keyText,
                fontSize: (_settings.keyTextSizeSp * 0.65).clamp(10.0, 15.0),
                fontFamily: fontFamily,
                fontWeight: _settings.fontStyle == 'bold' ? FontWeight.bold : FontWeight.w500,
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
                child: Container(
                  decoration: BoxDecoration(
                    color: preset.bgGradientEnd == null ? preset.bgColor : null,
                    gradient: preset.bgGradientEnd != null
                        ? LinearGradient(colors: [preset.bgColor, preset.bgGradientEnd!])
                        : null,
                    borderRadius: const BorderRadius.vertical(top: Radius.circular(16)),
                  ),
                  child: Center(
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 22, vertical: 10),
                      decoration: BoxDecoration(
                        color: preset.keyColor,
                        borderRadius: BorderRadius.circular(10),
                        border: Border.all(color: preset.borderColor),
                        boxShadow: [
                          BoxShadow(
                            color: preset.glowColor.withValues(alpha: 0.45),
                            blurRadius: 12,
                            spreadRadius: 1,
                          ),
                        ],
                      ),
                      child: Text(
                        'Aa',
                        style: TextStyle(
                          color: preset.glowColor,
                          fontSize: 26,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ),
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.all(10),
                child: Column(
                  children: [
                    Text(
                      preset.name,
                      style: const TextStyle(fontWeight: FontWeight.bold),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                    const SizedBox(height: 6),
                    FilledButton.tonal(
                      onPressed: () => _applyPreset(preset),
                      style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(34)),
                      child: Text(isSelected ? 'Active ✓' : 'Apply'),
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

  Widget _buildCustomStudio() {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        SwitchListTile(
          title: const Text('Use Custom Theme'),
          subtitle: const Text('Override preset with custom colors, gradients & image'),
          value: _settings.useCustomTheme,
          onChanged: (v) => _saveCustom(_settings.copyWith(useCustomTheme: v)),
        ),
        SwitchListTile(
          title: const Text('Gradient Background'),
          value: _settings.useGradientBg,
          onChanged: (v) => _saveCustom(_settings.copyWith(useGradientBg: v, useCustomTheme: true)),
        ),
        const SizedBox(height: 8),
        _colorRow('Background Color', _settings.customBgColor, (hex) {
          _saveCustom(_settings.copyWith(customBgColor: hex, useCustomTheme: true));
        }),
        if (_settings.useGradientBg)
          _colorRow('Gradient End Color', _settings.customBgGradientEnd, (hex) {
            _saveCustom(_settings.copyWith(customBgGradientEnd: hex, useCustomTheme: true));
          }),
        _colorRow('Key Fill Color', _settings.customKeyBgColor, (hex) {
          _saveCustom(_settings.copyWith(customKeyBgColor: hex, useCustomTheme: true));
        }),
        _colorRow('Key Text Color', _settings.customKeyTextColor, (hex) {
          _saveCustom(_settings.copyWith(customKeyTextColor: hex, useCustomTheme: true));
        }),
        _colorRow('Key Border Color', _settings.customBorderColor, (hex) {
          _saveCustom(_settings.copyWith(customBorderColor: hex, useCustomTheme: true));
        }),
        _colorRow('Glow / Accent Color', _settings.customGlowColor, (hex) {
          _saveCustom(_settings.copyWith(customGlowColor: hex, useCustomTheme: true));
        }),
        const Divider(height: 24),
        ListTile(
          leading: const Icon(Icons.wallpaper),
          title: const Text('Custom Background Image'),
          subtitle: Text(_settings.customBgImagePath.isEmpty ? 'Pick photo from gallery' : 'Image active'),
          trailing: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (_settings.customBgImagePath.isNotEmpty)
                IconButton(
                  icon: const Icon(Icons.delete_outline),
                  onPressed: _clearBackgroundImage,
                ),
              FilledButton.tonal(
                onPressed: _pickBackgroundImage,
                child: const Text('Choose'),
              ),
            ],
          ),
        ),
        if (_settings.customBgImagePath.isNotEmpty)
          _sliderTile(
            'Background Dim Overlay',
            _settings.bgImageDimAlpha,
            0.1,
            0.85,
            (v) => _saveCustom(_settings.copyWith(bgImageDimAlpha: v)),
          ),
        const Divider(height: 24),
        _sliderTile(
          'Keyboard Height (${_settings.keyboardHeightDp.round()} dp)',
          _settings.keyboardHeightDp,
          260,
          400,
          (v) => _saveCustom(_settings.copyWith(keyboardHeightDp: v)),
        ),
        _sliderTile(
          'Key Corner Radius (${_settings.keyCornerRadiusDp.round()} dp)',
          _settings.keyCornerRadiusDp,
          0,
          22,
          (v) => _saveCustom(_settings.copyWith(keyCornerRadiusDp: v)),
        ),
        _sliderTile(
          'Key Border Width (${_settings.keyBorderWidthDp.toStringAsFixed(1)} dp)',
          _settings.keyBorderWidthDp,
          0,
          3,
          (v) => _saveCustom(_settings.copyWith(keyBorderWidthDp: v)),
        ),
        _sliderTile(
          'Key Spacing (${_settings.keySpacingDp.toStringAsFixed(1)} dp)',
          _settings.keySpacingDp,
          1,
          6,
          (v) => _saveCustom(_settings.copyWith(keySpacingDp: v)),
        ),
        _sliderTile(
          'Key Label Size (${_settings.keyTextSizeSp.round()} sp)',
          _settings.keyTextSizeSp,
          14,
          24,
          (v) => _saveCustom(_settings.copyWith(keyTextSizeSp: v)),
        ),
        const SizedBox(height: 8),
        ListTile(
          leading: const Icon(Icons.font_download_outlined),
          title: const Text('Font Style'),
          trailing: DropdownButton<String>(
            value: _settings.fontStyle,
            items: const [
              DropdownMenuItem(value: 'sans', child: Text('Clean Sans')),
              DropdownMenuItem(value: 'serif', child: Text('Classic Serif')),
              DropdownMenuItem(value: 'mono', child: Text('Monospace')),
              DropdownMenuItem(value: 'bold', child: Text('Bold Rounded')),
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
