import 'dart:io';
import 'dart:typed_data';
import 'dart:ui' as ui;
import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:path_provider/path_provider.dart';

class KeyboardImageCropScreen extends StatefulWidget {
  final Uint8List imageBytes;
  final double aspectRatio;

  const KeyboardImageCropScreen({
    super.key,
    required this.imageBytes,
    required this.aspectRatio,
  });

  @override
  State<KeyboardImageCropScreen> createState() => _KeyboardImageCropScreenState();
}

class _KeyboardImageCropScreenState extends State<KeyboardImageCropScreen> {
  final GlobalKey _cropBoundaryKey = GlobalKey();
  final TransformationController _transformCtrl = TransformationController();
  bool _saving = false;

  @override
  void dispose() {
    _transformCtrl.dispose();
    super.dispose();
  }

  Future<void> _exportCrop() async {
    if (_saving) return;
    setState(() => _saving = true);
    try {
      final boundary =
          _cropBoundaryKey.currentContext?.findRenderObject() as RenderRepaintBoundary?;
      if (boundary == null) {
        if (mounted) Navigator.pop(context, null);
        return;
      }
      final ui.Image image = await boundary.toImage(pixelRatio: 2.5);
      final ByteData? byteData = await image.toByteData(format: ui.ImageByteFormat.png);
      image.dispose();

      if (byteData == null) {
        if (mounted) Navigator.pop(context, null);
        return;
      }

      final dir = await getTemporaryDirectory();
      final outFile = File(
        '${dir.path}/cropped_kb_bg_${DateTime.now().millisecondsSinceEpoch}.png',
      );
      await outFile.writeAsBytes(byteData.buffer.asUint8List(), flush: true);

      if (!mounted) return;
      Navigator.pop(context, outFile.path);
    } catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Failed to crop image: $e')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Crop for Keyboard'),
        actions: [
          TextButton(
            onPressed: _saving ? null : () => _transformCtrl.value = Matrix4.identity(),
            child: const Text('Reset'),
          ),
          FilledButton(
            onPressed: _saving ? null : _exportCrop,
            child: _saving
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Text('Done'),
          ),
          const SizedBox(width: 12),
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.all(16),
            child: Text(
              'Pinch to zoom and drag to fit your photo inside the keyboard area.',
              style: Theme.of(context).textTheme.bodyMedium?.copyWith(color: cs.onSurfaceVariant),
              textAlign: TextAlign.center,
            ),
          ),
          Expanded(
            child: Center(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 12),
                child: AspectRatio(
                  aspectRatio: widget.aspectRatio.clamp(0.8, 2.2),
                  child: Container(
                    decoration: BoxDecoration(
                      border: Border.all(color: cs.primary, width: 2.5),
                      borderRadius: BorderRadius.circular(14),
                      color: Colors.black,
                    ),
                    clipBehavior: Clip.antiAlias,
                    child: Stack(
                      fit: StackFit.expand,
                      children: [
                        RepaintBoundary(
                          key: _cropBoundaryKey,
                          child: ClipRect(
                            child: LayoutBuilder(
                              builder: (context, constraints) {
                                return InteractiveViewer(
                                  transformationController: _transformCtrl,
                                  minScale: 1.0,
                                  maxScale: 5.0,
                                  boundaryMargin: const EdgeInsets.all(120),
                                  child: SizedBox(
                                    width: constraints.maxWidth,
                                    height: constraints.maxHeight,
                                    child: Image.memory(
                                      widget.imageBytes,
                                      fit: BoxFit.cover,
                                    ),
                                  ),
                                );
                              },
                            ),
                          ),
                        ),
                        // Ghost key grid guide (not included in cropped export)
                        IgnorePointer(
                          child: Container(
                            color: Colors.black.withValues(alpha: 0.25),
                            padding: const EdgeInsets.all(8),
                            child: Column(
                              children: [
                                _guideRow(['q', 'w', 'e', 'r', 't', 'y', 'u', 'i', 'o', 'p']),
                                const SizedBox(height: 5),
                                _guideRow(['a', 's', 'd', 'f', 'g', 'h', 'j', 'k', 'l']),
                                const SizedBox(height: 5),
                                _guideRow(['⇧', 'z', 'x', 'c', 'v', 'b', 'n', 'm', '⌫']),
                                const SizedBox(height: 5),
                                _guideRow(['123', '🌐', 'space', '↵']),
                              ],
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
          ),
          const SizedBox(height: 24),
        ],
      ),
    );
  }

  Widget _guideRow(List<String> keys) {
    return Expanded(
      child: Row(
        children: keys.map((k) {
          final flex = k == 'space' ? 4 : (k == '↵' ? 2 : 1);
          return Expanded(
            flex: flex,
            child: Container(
              margin: const EdgeInsets.symmetric(horizontal: 2),
              alignment: Alignment.center,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(6),
                border: Border.all(color: Colors.white.withValues(alpha: 0.35)),
                color: Colors.black.withValues(alpha: 0.12),
              ),
              child: Text(
                k,
                style: TextStyle(
                  color: Colors.white.withValues(alpha: 0.75),
                  fontSize: 12,
                  fontWeight: FontWeight.w500,
                ),
              ),
            ),
          );
        }).toList(),
      ),
    );
  }
}
