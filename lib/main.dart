import 'package:flutter/material.dart';
import 'l10n/app_localizations.dart';
import 'screens/language_selection_screen.dart';
import 'screens/privacy_screen.dart';
import 'screens/splash_screen.dart';
import 'services/platform_bridge.dart';
import 'sounds_screen.dart';
import 'themes_screen.dart';

void main() {
  runApp(const SystemKeyboardApp());
}

class SystemKeyboardApp extends StatelessWidget {
  final bool showSplash;

  const SystemKeyboardApp({super.key, this.showSplash = true});

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: AppLocaleController.instance,
      builder: (context, _) {
        return MaterialApp(
          title: AppL10n.appTitle,
          locale: Locale(AppLocaleController.instance.langCode),
          debugShowCheckedModeBanner: false,
          theme: ThemeData(
            colorScheme: ColorScheme.fromSeed(
              seedColor: Colors.deepPurple,
              brightness: Brightness.light,
            ),
            useMaterial3: true,
          ),
          darkTheme: ThemeData(
            colorScheme: ColorScheme.fromSeed(
              seedColor: Colors.deepPurple,
              brightness: Brightness.dark,
            ),
            useMaterial3: true,
          ),
          themeMode: ThemeMode.system,
          home: showSplash ? const SplashScreen() : const HomeScreen(),
        );
      },
    );
  }
}

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> with WidgetsBindingObserver {
  KeyboardStatus _status = const KeyboardStatus();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    AppLocaleController.instance.addListener(_onLocaleChanged);
    _refreshStatus();
  }

  void _onLocaleChanged() {
    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    AppLocaleController.instance.removeListener(_onLocaleChanged);
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _refreshStatus();
    }
  }

  Future<void> _refreshStatus() async {
    final s = await PlatformBridge.getKeyboardStatus();
    if (mounted) setState(() => _status = s);
  }

  Future<void> _openKeyboardSettings() async {
    await PlatformBridge.openKeyboardSettings();
  }

  Future<void> _showInputMethodPicker() async {
    await PlatformBridge.showInputMethodPicker();
    await Future.delayed(const Duration(milliseconds: 500));
    await _refreshStatus();
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: Text(AppL10n.appTitle),
        actions: [
          IconButton(
            icon: const Icon(Icons.translate_rounded),
            tooltip: AppL10n.tooltipAppLanguage,
            onPressed: () {
              Navigator.push(
                context,
                MaterialPageRoute(builder: (_) => const LanguageSelectionScreen(openedFromHome: true)),
              );
            },
          ),
          IconButton(
            icon: const Icon(Icons.palette_outlined),
            tooltip: AppL10n.tooltipThemes,
            onPressed: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const ThemesScreen()));
            },
          ),
          IconButton(
            icon: const Icon(Icons.volume_up_outlined),
            tooltip: AppL10n.tooltipSounds,
            onPressed: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const SoundsScreen()));
            },
          ),
          IconButton(
            icon: const Icon(Icons.shield_outlined),
            tooltip: AppL10n.tooltipPrivacy,
            onPressed: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const PrivacyScreen()));
            },
          ),
        ],
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Container(
              padding: const EdgeInsets.all(20),
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  colors: [cs.primaryContainer, cs.secondaryContainer],
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                ),
                borderRadius: BorderRadius.circular(20),
              ),
              child: Column(
                children: [
                  Icon(Icons.keyboard_alt_rounded, size: 64, color: cs.onPrimaryContainer),
                  const SizedBox(height: 12),
                  Text(
                    AppL10n.welcomeTitle,
                    style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                          fontWeight: FontWeight.bold,
                          color: cs.onPrimaryContainer,
                        ),
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 6),
                  Text(
                    AppL10n.heroSubtitle,
                    style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                          color: cs.onPrimaryContainer.withValues(alpha: 0.85),
                        ),
                    textAlign: TextAlign.center,
                  ),
                ],
              ),
            ),
            const SizedBox(height: 20),
            _buildStepCard(
              context,
              title: AppL10n.step1Title,
              description: AppL10n.step1Desc,
              icon: Icons.settings,
              done: _status.isEnabled,
              onTap: _openKeyboardSettings,
            ),
            const SizedBox(height: 12),
            _buildStepCard(
              context,
              title: AppL10n.step2Title,
              description: AppL10n.step2Desc,
              icon: Icons.check_circle_outline,
              done: _status.isSelected,
              onTap: _showInputMethodPicker,
            ),
            const SizedBox(height: 24),
            Text(
              AppL10n.exploreTitle,
              style: Theme.of(context).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 12),
            GridView.count(
              crossAxisCount: 2,
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              crossAxisSpacing: 12,
              mainAxisSpacing: 12,
              childAspectRatio: 1.45,
              children: [
                _featureTile(
                  context,
                  icon: Icons.palette_outlined,
                  title: AppL10n.themesTileTitle,
                  subtitle: AppL10n.themesTileSub,
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const ThemesScreen())),
                ),
                _featureTile(
                  context,
                  icon: Icons.volume_up_outlined,
                  title: AppL10n.soundsTileTitle,
                  subtitle: AppL10n.soundsTileSub,
                  onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => const SoundsScreen())),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _featureTile(
    BuildContext context, {
    required IconData icon,
    required String title,
    required String subtitle,
    required VoidCallback onTap,
  }) {
    final cs = Theme.of(context).colorScheme;
    return Card(
      elevation: 0,
      color: cs.surfaceContainerHighest.withValues(alpha: 0.55),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(icon, color: cs.primary),
              const Spacer(),
              Text(title, style: const TextStyle(fontWeight: FontWeight.bold), maxLines: 1, overflow: TextOverflow.ellipsis),
              const SizedBox(height: 2),
              Text(
                subtitle,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(color: cs.onSurfaceVariant),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildStepCard(
    BuildContext context, {
    required String title,
    required String description,
    required IconData icon,
    required bool done,
    required VoidCallback onTap,
  }) {
    final cs = Theme.of(context).colorScheme;
    return Card(
      elevation: 0,
      color: cs.surfaceContainerHighest,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(16.0),
          child: Row(
            children: [
              Container(
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(
                  color: done ? Colors.green.withValues(alpha: 0.2) : cs.primaryContainer,
                  shape: BoxShape.circle,
                ),
                child: Icon(
                  done ? Icons.check : icon,
                  color: done ? Colors.green : cs.onPrimaryContainer,
                ),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: Theme.of(context).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.bold),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      description,
                      style: Theme.of(context).textTheme.bodyMedium?.copyWith(color: cs.onSurfaceVariant),
                    ),
                  ],
                ),
              ),
              const Icon(Icons.chevron_right),
            ],
          ),
        ),
      ),
    );
  }
}
