//
//  TGFlutterPageRender.h
//  Tgclub
//
//  Created by 黎敬茂 on 2021/11/25.
//  Copyright © 2021 Tencent. All rights reserved.
//

#import <Foundation/Foundation.h>
#import <Flutter/Flutter.h>

NS_ASSUME_NONNULL_BEGIN

#define EventStart @"onAnimationStart"
#define EventEnd @"onAnimationEnd"
#define EventCancel @"onAnimationCancel"
#define EventRepeat @"onAnimationRepeat"

typedef void(^FrameUpdateCallback)(void);

typedef void(^PAGEventCallback)(NSString *);

/**
 Pag纹理渲染类
 */
@interface TGFlutterPagRender : NSObject<FlutterTexture>

///当前pag的size
@property(nonatomic, readonly) CGSize size;

@property (nonatomic, strong)NSNumber* textureId;

- (instancetype)init;

- (void)setUpWithPagData:(NSData*)pagData
                       progress:(double)initProgress
            frameUpdateCallback:(FrameUpdateCallback)frameUpdateCallback
                  eventCallback:(PAGEventCallback)eventCallback;

- (void)startRender;

- (void)stopRender;

- (void)pauseRender;

- (void)invalidateDisplayLink;

- (void)clearSurface;

- (void)clearPagState;

- (void)setProgress:(double)progress;

- (void)setRepeatCount:(int)repeatCount;

/// 设置区间循环窗口（0~1 播放进度）。默认 0 / 1 表示整段播放；
/// 传 0 / 1、越界或 loopEnd <= loopStart 时同样退回整段播放。
- (void)setLoopStartProgress:(double)loopStart loopEndProgress:(double)loopEnd;

- (NSArray<NSString *> *)getLayersUnderPoint:(CGPoint)point;

@end

NS_ASSUME_NONNULL_END
