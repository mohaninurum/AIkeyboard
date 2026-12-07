import 'package:flutter/material.dart';
import '../models/keyboard_settings.dart';
import '../services/ai_service.dart';
import '../services/platform_bridge.dart';

class AiStudioScreen extends StatefulWidget {
  const AiStudioScreen({super.key});

  @override
  State<AiStudioScreen> createState() => _AiStudioScreenState();
}

class _AiStudioScreenState extends State<AiStudioScreen> {
  KeyboardSettings _settings = const KeyboardSettings();
  bool _loading = true;
  bool _running = false;
  bool _obscureKey = true;

  AiStudioMode _mode = AiStudioMode.smartReply;
  String _tone = 'Friendly';
  String _targetLang = 'Hindi';
  String _targetApp = 'WhatsApp';

  final _inputCtrl = TextEditingController();
  final _apiKeyCtrl = TextEditingController();
  final _modelCtrl = TextEditingController();
  final _baseUrlCtrl = TextEditingController();

  AiResult? _result;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _inputCtrl.dispose();
    _apiKeyCtrl.dispose();
    _modelCtrl.dispose();
    _baseUrlCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final s = await PlatformBridge.getSettings();
    if (!mounted) return;
    setState(() {
      _settings = s;
      _apiKeyCtrl.text = s.aiApiKey;
      _modelCtrl.text = s.aiModel;
      _baseUrlCtrl.text = s.aiBaseUrl;
      _targetLang = s.targetTranslateLang;
      _loading = false;
    });
  }

  Future<void> _saveProviderConfig() async {
    final updated = _settings.copyWith(
      aiApiKey: _apiKeyCtrl.text.trim(),
      aiModel: _modelCtrl.text.trim(),
      aiBaseUrl: _baseUrlCtrl.text.trim(),
      targetTranslateLang: _targetLang,
    );
    setState(() => _settings = updated);
    await PlatformBridge.updateSettings(updated.toMap());
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('AI configuration saved for keyboard & app!')),
    );
  }

  Future<void> _runAi() async {
    final input = _inputCtrl.text.trim();
    if (input.isEmpty && _mode != AiStudioMode.smartReply) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Enter a message or prompt first')),
      );
      return;
    }

    setState(() {
      _running = true;
      _result = null;
    });

    final option = switch (_mode) {
      AiStudioMode.rewriteTone || AiStudioMode.toneChanger => _tone,
      AiStudioMode.translate => _targetLang,
      AiStudioMode.messageGenerator => _targetApp,
      _ => '',
    };

    final res = await AiService.run(
      mode: _mode,
      input: input,
      settings: _settings,
      option: option,
    );

    if (!mounted) return;
    setState(() {
      _running = false;
      _result = res;
    });
  }

  @override
  Widget build(BuildContext context) {
    final modes = const [
      (AiStudioMode.smartReply, 'Smart Reply', Icons.auto_awesome),
      (AiStudioMode.fixGrammar, 'Grammar Fix', Icons.spellcheck),
      (AiStudioMode.rewriteTone, 'Sentence Rewriter', Icons.edit_note),
      (AiStudioMode.translate, 'Translate', Icons.translate),
      (AiStudioMode.shorten, 'Shortener', Icons.compress),
      (AiStudioMode.expand, 'Expander', Icons.expand),
      (AiStudioMode.messageGenerator, 'App Message Gen', Icons.chat_bubble_outline),
      (AiStudioMode.toneChanger, 'Tone Changer', Icons.theater_comedy_outlined),
      (AiStudioMode.emojiSuggest, 'Emoji Suggest', Icons.emoji_emotions_outlined),
    ];

    return Scaffold(
      appBar: AppBar(title: const Text('AI Smart Studio'), centerTitle: true),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                ExpansionTile(
                  initiallyExpanded: _settings.aiApiKey.isEmpty,
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                  collapsedShape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                  backgroundColor: Theme.of(context).colorScheme.surfaceContainerHighest.withValues(alpha: 0.4),
                  collapsedBackgroundColor: Theme.of(context).colorScheme.surfaceContainerHighest.withValues(alpha: 0.4),
                  leading: const Icon(Icons.key),
                  title: Text('AI Engine: ${_settings.aiProvider.toUpperCase()}'),
                  subtitle: Text(
                    _settings.aiProvider == 'offline' || _settings.aiApiKey.isEmpty
                        ? 'Using built-in Offline Smart Engine (add Gemini/OpenAI/Groq key for Cloud AI)'
                        : 'Cloud AI configured & synced with system keyboard',
                  ),
                  childrenPadding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
                  children: [
                    DropdownButtonFormField<String>(
                      initialValue: _settings.aiProvider,
                      decoration: const InputDecoration(labelText: 'Provider'),
                      items: const [
                        DropdownMenuItem(value: 'offline', child: Text('Offline Smart Engine (Free, Private)')),
                        DropdownMenuItem(value: 'gemini', child: Text('Google Gemini API')),
                        DropdownMenuItem(value: 'openai', child: Text('OpenAI / Custom Compatible')),
                        DropdownMenuItem(value: 'groq', child: Text('Groq Fast LLM')),
                      ],
                      onChanged: (v) {
                        if (v == null) return;
                        setState(() {
                          _settings = _settings.copyWith(aiProvider: v);
                          if (v == 'gemini' && _modelCtrl.text.isEmpty) _modelCtrl.text = 'gemini-2.0-flash';
                          if (v == 'openai' && _modelCtrl.text.isEmpty) _modelCtrl.text = 'gpt-4o-mini';
                          if (v == 'groq' && _modelCtrl.text.isEmpty) _modelCtrl.text = 'llama-3.1-8b-instant';
                        });
                      },
                    ),
                    if (_settings.aiProvider != 'offline') ...[
                      const SizedBox(height: 10),
                      TextField(
                        controller: _apiKeyCtrl,
                        obscureText: _obscureKey,
                        decoration: InputDecoration(
                          labelText: 'API Key (stored locally on device)',
                          suffixIcon: IconButton(
                            icon: Icon(_obscureKey ? Icons.visibility : Icons.visibility_off),
                            onPressed: () => setState(() => _obscureKey = !_obscureKey),
                          ),
                        ),
                      ),
                      const SizedBox(height: 10),
                      TextField(
                        controller: _modelCtrl,
                        decoration: const InputDecoration(labelText: 'Model Name'),
                      ),
                      if (_settings.aiProvider == 'openai') ...[
                        const SizedBox(height: 10),
                        TextField(
                          controller: _baseUrlCtrl,
                          decoration: const InputDecoration(
                            labelText: 'Custom Base URL (optional)',
                            hintText: 'https://api.openai.com/v1/chat/completions',
                          ),
                        ),
                      ],
                    ],
                    const SizedBox(height: 12),
                    FilledButton.icon(
                      onPressed: _saveProviderConfig,
                      icon: const Icon(Icons.save),
                      label: const Text('Save AI Config'),
                    ),
                  ],
                ),
                const SizedBox(height: 16),
                const Text('Choose AI Capability', style: TextStyle(fontWeight: FontWeight.bold)),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: modes.map((m) {
                    final selected = _mode == m.$1;
                    return ChoiceChip(
                      avatar: Icon(m.$3, size: 16),
                      label: Text(m.$2),
                      selected: selected,
                      onSelected: (_) => setState(() => _mode = m.$1),
                    );
                  }).toList(),
                ),
                const SizedBox(height: 12),
                if (_mode == AiStudioMode.rewriteTone || _mode == AiStudioMode.toneChanger)
                  DropdownButtonFormField<String>(
                    initialValue: _tone,
                    decoration: const InputDecoration(labelText: 'Target Tone', border: OutlineInputBorder()),
                    items: const ['Friendly', 'Professional', 'Formal', 'Casual', 'Funny', 'Savage', 'Polite']
                        .map((t) => DropdownMenuItem(value: t, child: Text(t)))
                        .toList(),
                    onChanged: (v) => setState(() => _tone = v ?? 'Friendly'),
                  ),
                if (_mode == AiStudioMode.translate)
                  DropdownButtonFormField<String>(
                    initialValue: _targetLang,
                    decoration: const InputDecoration(labelText: 'Translate To', border: OutlineInputBorder()),
                    items: const ['Hindi', 'Hinglish', 'Spanish', 'French', 'German', 'Arabic']
                        .map((l) => DropdownMenuItem(value: l, child: Text(l)))
                        .toList(),
                    onChanged: (v) => setState(() => _targetLang = v ?? 'Hindi'),
                  ),
                if (_mode == AiStudioMode.messageGenerator)
                  DropdownButtonFormField<String>(
                    initialValue: _targetApp,
                    decoration: const InputDecoration(labelText: 'Target App', border: OutlineInputBorder()),
                    items: const ['WhatsApp', 'Instagram', 'Telegram', 'Email']
                        .map((a) => DropdownMenuItem(value: a, child: Text(a)))
                        .toList(),
                    onChanged: (v) => setState(() => _targetApp = v ?? 'WhatsApp'),
                  ),
                const SizedBox(height: 12),
                TextField(
                  controller: _inputCtrl,
                  maxLines: 3,
                  decoration: InputDecoration(
                    labelText: _mode == AiStudioMode.smartReply
                        ? 'Received message or conversation context'
                        : 'Enter text to process',
                    hintText: 'e.g., hey i cant make it tommorow becuase of traffic',
                    border: const OutlineInputBorder(),
                  ),
                ),
                const SizedBox(height: 12),
                FilledButton.icon(
                  onPressed: _running ? null : _runAi,
                  icon: _running
                      ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                      : const Icon(Icons.auto_awesome),
                  label: Text(_running ? 'Generating...' : 'Run AI Assistant'),
                ),
                if (_result != null) ...[
                  const SizedBox(height: 16),
                  Text(_result!.statusNote, style: Theme.of(context).textTheme.bodySmall),
                  const SizedBox(height: 8),
                  if (_result!.suggestions.isEmpty)
                    const Card(
                      child: Padding(
                        padding: EdgeInsets.all(16),
                        child: Text('No suggestions generated.'),
                      ),
                    )
                  else
                    ..._result!.suggestions.map((text) {
                      return Card(
                        margin: const EdgeInsets.only(bottom: 10),
                        child: ListTile(
                          title: Text(text),
                          trailing: IconButton(
                            icon: const Icon(Icons.copy),
                            tooltip: 'Copy',
                            onPressed: () async {
                              await PlatformBridge.copyToClipboard(text);
                              if (!context.mounted) return;
                              ScaffoldMessenger.of(context).showSnackBar(
                                const SnackBar(content: Text('Copied to clipboard!'), duration: Duration(seconds: 1)),
                              );
                            },
                          ),
                        ),
                      );
                    }),
                ],
              ],
            ),
    );
  }
}
