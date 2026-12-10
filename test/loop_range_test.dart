import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';
import 'package:pag/pag.dart';

void main() {
  group('PAGViewState.normalizeLoopRange', () {
    test('默认参数 0 / 1 表示整段播放', () {
      expect(PAGViewState.normalizeLoopRange(0, 1), [0.0, 1.0]);
    });

    test('合法区间原样返回', () {
      expect(PAGViewState.normalizeLoopRange(0.8, 1.0), [0.8, 1.0]);
      expect(PAGViewState.normalizeLoopRange(0.2, 0.6), [0.2, 0.6]);
    });

    test('越界参数被钳制到 0~1', () {
      expect(PAGViewState.normalizeLoopRange(-1, 2), [0.0, 1.0]);
      expect(PAGViewState.normalizeLoopRange(-0.5, 0.9), [0.0, 0.9]);
    });

    test('非法区间（loopEnd <= loopStart）退回整段播放', () {
      expect(PAGViewState.normalizeLoopRange(0.8, 0.8), [0.0, 1.0]);
      expect(PAGViewState.normalizeLoopRange(0.9, 0.2), [0.0, 1.0]);
    });

    test('NaN 不会污染区间计算', () {
      expect(PAGViewState.normalizeLoopRange(double.nan, 1), [0.0, 1.0]);
      expect(PAGViewState.normalizeLoopRange(0.5, double.nan), [0.5, 1.0]);
    });
  });

  group('PAGView 构造参数', () {
    test('不传 loop 参数时保持原有默认语义', () {
      final view = PAGView.asset('assets/pag/anim.pag');
      expect(view.loopStart, 0.0);
      expect(view.loopEnd, 1.0);
      expect(view.repeatCount, PAGView.REPEAT_COUNT_DEFAULT);
      expect(view.autoPlay, isFalse);
    });

    test('三种构造方式都支持 loop 区间', () {
      final assetView = PAGView.asset('assets/pag/anim.pag', loopStart: 0.8);
      final networkView = PAGView.network('https://example.com/a.pag', loopStart: 0.8, loopEnd: 1);
      final bytesView = PAGView.bytes(Uint8List(0), loopStart: 0.8, loopEnd: 1);
      expect(assetView.loopStart, 0.8);
      expect(networkView.loopStart, 0.8);
      expect(bytesView.loopEnd, 1.0);
    });
  });
}
