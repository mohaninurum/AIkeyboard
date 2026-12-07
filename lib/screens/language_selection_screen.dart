import 'package:flutter/material.dart';
import '../l10n/app_localizations.dart';
import '../main.dart';

class LanguageSelectionScreen extends StatefulWidget {
  final bool openedFromHome;

  const LanguageSelectionScreen({super.key, this.openedFromHome = false});

  @override
  State<LanguageSelectionScreen> createState() => _LanguageSelectionScreenState();
}

class _LanguageSelectionScreenState extends State<LanguageSelectionScreen> {
  late String _selected;

  @override
  void initState() {
    super.initState();
    _selected = AppLocaleController.instance.langCode;
  }

  Future<void> _select(String code) async {
    setState(() => _selected = code);
    await AppLocaleController.instance.setLanguage(code, markChosen: false);
  }

  Future<void> _confirmAndContinue() async {
    final saveFuture = AppLocaleController.instance.setLanguage(_selected, markChosen: true);
    if (!mounted) return;
    if (widget.openedFromHome) {
      Navigator.of(context).pop();
    } else {
      Navigator.of(context).pushReplacement(
        MaterialPageRoute(builder: (_) => const HomeScreen()),
      );
    }
    await saveFuture;
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: widget.openedFromHome
          ? AppBar(title: Text(AppL10n.tooltipAppLanguage))
          : null,
      body: SafeArea(
        child: LayoutBuilder(
          builder: (context, constraints) => SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: BoxConstraints(minHeight: (constraints.maxHeight - 48).clamp(0, double.infinity)),
              child: IntrinsicHeight(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    if (!widget.openedFromHome) const SizedBox(height: 16),
                    Center(
                      child: Container(
                        padding: const EdgeInsets.all(18),
                        decoration: BoxDecoration(
                          color: cs.primaryContainer,
                          shape: BoxShape.circle,
                        ),
                        child: Icon(Icons.translate_rounded, size: 48, color: cs.onPrimaryContainer),
                      ),
                    ),
                    const SizedBox(height: 20),
                    Text(
                      AppL10n.chooseLanguageTitle,
                      style: Theme.of(context).textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.bold),
                      textAlign: TextAlign.center,
                    ),
                    const SizedBox(height: 8),
                    Text(
                      AppL10n.chooseLanguageSubtitle,
                      style: Theme.of(context).textTheme.bodyMedium?.copyWith(color: cs.onSurfaceVariant),
                      textAlign: TextAlign.center,
                    ),
                    const SizedBox(height: 24),
                    _langCard(
                      code: 'en',
                      badge: 'EN',
                      title: AppL10n.englishTitle,
                      subtitle: AppL10n.englishSubtitle,
                    ),
                    const SizedBox(height: 14),
                    _langCard(
                      code: 'hi',
                      badge: 'हि',
                      title: AppL10n.hindiTitle,
                      subtitle: AppL10n.hindiSubtitle,
                    ),
                    const Spacer(),
                    const SizedBox(height: 20),
                    FilledButton.icon(
                      onPressed: _confirmAndContinue,
                      style: FilledButton.styleFrom(
                        minimumSize: const Size.fromHeight(52),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                      ),
                      icon: const Icon(Icons.arrow_forward_rounded),
                      label: Text(
                        AppL10n.continueBtn,
                        style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
                      ),
                    ),
                    const SizedBox(height: 12),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _langCard({
    required String code,
    required String badge,
    required String title,
    required String subtitle,
  }) {
    final cs = Theme.of(context).colorScheme;
    final selected = _selected == code;
    return Card(
      elevation: selected ? 3 : 0,
      color: selected ? cs.primaryContainer.withValues(alpha: 0.7) : cs.surfaceContainerHighest.withValues(alpha: 0.45),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: BorderSide(
          color: selected ? cs.primary : Colors.transparent,
          width: 2,
        ),
      ),
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: () => _select(code),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 18),
          child: Row(
            children: [
              CircleAvatar(
                radius: 24,
                backgroundColor: selected ? cs.primary : cs.surfaceContainerHigh,
                child: Text(
                  badge,
                  style: TextStyle(
                    fontWeight: FontWeight.bold,
                    fontSize: 16,
                    color: selected ? cs.onPrimary : cs.onSurface,
                  ),
                ),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: const TextStyle(fontSize: 17, fontWeight: FontWeight.bold)),
                    const SizedBox(height: 3),
                    Text(
                      subtitle,
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(color: cs.onSurfaceVariant),
                    ),
                  ],
                ),
              ),
              Icon(
                selected ? Icons.check_circle : Icons.radio_button_unchecked,
                color: selected ? cs.primary : cs.onSurfaceVariant,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
