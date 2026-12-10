package com.example.flutter_pag_plugin;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.SurfaceTexture;
import android.view.animation.LinearInterpolator;

import org.libpag.PAGFile;
import org.libpag.PAGPlayer;
import org.libpag.PAGSurface;

import java.util.HashMap;

import io.flutter.plugin.common.MethodChannel;


public class FlutterPagPlayer extends PAGPlayer {

    private final ValueAnimator animator = ValueAnimator.ofFloat(0.0F, 1.0F);
    private boolean isRelease;
    private long currentPlayTime = 0L;
    private double progress = 0;
    private double initProgress = 0;

    // 区间循环窗口（0~1 进度）。默认 0 / 1 即整段播放，与原有行为完全一致；
    // 设了窗口时：先播 [0, loopStart] 一次，再在 [loopStart, loopEnd] 内循环 loopRepeatCount 次（-1 无限）。
    private double loopStart = 0.0;
    private double loopEnd = 1.0;
    private int loopRepeatCount = 1;
    // 当前 animator 处于哪一段：false = 前段（只播一次），true = 区间循环段
    private boolean loopStageSecond = false;
    // onAnimationStart 只在一次完整播放的最开始报一次，避免两段交界处重复上报
    private boolean startEventFired = false;

    private MethodChannel channel;
    private long textureId;


    public FlutterPagPlayer() {
        super();
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(animatorUpdateListener);
        animator.addListener(animatorListenerAdapter);
    }

    public boolean isRelease() {
        return isRelease;
    }

    public void init(PAGFile file, int repeatCount, double loopStart, double loopEnd, double initProgress, MethodChannel channel, long textureId) {
        if (WorkThreadExecutor.multiThread) {
            synchronized (this) {
                setComposition(file);
            }
        } else {
            setComposition(file);
        }

        this.channel = channel;
        this.textureId = textureId;
        progress = initProgress;
        this.initProgress = initProgress;
        this.loopRepeatCount = repeatCount;
        this.loopStart = sanitizeProgress(loopStart, 0.0D);
        this.loopEnd = sanitizeProgress(loopEnd, 1.0D);
        if (!isLoopRangeEnabled()) {
            // 未使用区间循环（含非法入参）：与历史实现完全一致
            this.loopStart = 0.0D;
            this.loopEnd = 1.0D;
            int normalizedRepeatCount = repeatCount < 0 ? 0 : repeatCount;
            animator.setDuration(duration() / 1000L);
            animator.setRepeatCount(normalizedRepeatCount - 1);
            loopStageSecond = false;
        } else {
            configureAnimatorForStage(loopStart > 0 && stageDurationMs(true) > 0);
        }
        startEventFired = false;
        setProgressValue(initProgress);
    }

    private boolean valid() {
        return getSurface() != null;
    }

    // 区间循环是否生效：默认 0 / 1 时返回 false，走原有整段播放逻辑
    private boolean isLoopRangeEnabled() {
        return loopEnd > loopStart && (loopStart > 0 || loopEnd < 1);
    }

    private static double sanitizeProgress(double value, double fallback) {
        if (Double.isNaN(value)) {
            return fallback;
        }
        return Math.max(0.0D, Math.min(value, 1.0D));
    }

    // 某一段的时长（毫秒）：introStage = true 为前段（只播一次），false 为区间循环段
    private long stageDurationMs(boolean introStage) {
        long fileDurationMs = duration() / 1000L;
        if (fileDurationMs <= 0) {
            fileDurationMs = 1L;
        }
        if (introStage) {
            return Math.max(Math.round(fileDurationMs * loopStart), 0L);
        }
        return Math.max(Math.round(fileDurationMs * (loopEnd - loopStart)), 1L);
    }

    // 把 animator 配置成指定的一段（仅区间模式使用）；introStage = false 即进入循环段
    private void configureAnimatorForStage(boolean introStage) {
        loopStageSecond = !introStage;
        if (introStage) {
            animator.setFloatValues(0.0F, (float) loopStart);
            animator.setDuration(stageDurationMs(true));
            animator.setRepeatCount(0);
        } else {
            animator.setFloatValues((float) loopStart, (float) loopEnd);
            animator.setDuration(stageDurationMs(false));
            animator.setRepeatCount(loopRepeatCount < 0 ? ValueAnimator.INFINITE : Math.max(loopRepeatCount - 1, 0));
        }
    }

    public void setProgressValue(double value) {
        if (WorkThreadExecutor.multiThread) {
            synchronized (this) {
                applyProgressValue(value);
            }
        } else {
            applyProgressValue(value);
        }
    }

    private void applyProgressValue(double value) {
        double clamped = Math.max(0.0D, Math.min(value, 1.0D));
        if (isLoopRangeEnabled()) {
            applyLoopProgress(clamped);
            return;
        }
        this.progress = clamped;
        this.currentPlayTime = (long) (progress * (double) this.animator.getDuration());
        this.animator.setCurrentPlayTime(currentPlayTime);
        setProgress(progress);
        flush();
    }

    // 区间模式下把 0~1 进度映射到「前段 / 区间循环段」的本地播放时间
    private void applyLoopProgress(double value) {
        boolean introStage = loopStart > 0 && value <= loopStart;
        configureAnimatorForStage(introStage);
        long stageMs = stageDurationMs(introStage);
        double localRatio;
        if (introStage) {
            localRatio = loopStart > 0 ? value / loopStart : 0.0D;
        } else {
            double range = loopEnd - loopStart;
            localRatio = range > 0 ? (value - loopStart) / range : 0.0D;
        }
        localRatio = Math.max(0.0D, Math.min(localRatio, 1.0D));
        this.currentPlayTime = Math.round(localRatio * (double) stageMs);
        this.animator.setCurrentPlayTime(currentPlayTime);
        this.progress = value;
        setProgress(value);
        flush();
    }

    public void start() {
        if (isLoopRangeEnabled() && !animator.isStarted()) {
            // 新一轮播放：有前段就先播前段，否则直接进入区间循环
            configureAnimatorForStage(loopStart > 0 && stageDurationMs(true) > 0);
            startEventFired = false;
        }
        animator.start();
    }

    public void stop() {
        pause();
        setProgressValue(initProgress);
    }

    @Override
    public void setSurface(PAGSurface pagSurface) {
        super.setSurface(pagSurface);
    }


    public void updateBufferSize() {
        if (WorkThreadExecutor.multiThread) {
            synchronized (this) {
                PAGSurface surface = getSurface();
                if (surface != null) {
                    surface.updateSize();
                    surface.clearAll();
                }
            }
        } else {
            PAGSurface surface = getSurface();
            if (surface != null) {
                surface.updateSize();
                surface.clearAll();
            }
        }
    }

    public void clear() {
        if (WorkThreadExecutor.multiThread) {
            synchronized (this) {
                setComposition(null);
                if (valid()) {
                    getSurface().freeCache();
                    getSurface().clearAll();
                }
            }
        } else {
            setComposition(null);
            if (valid()) {
                getSurface().freeCache();
                getSurface().clearAll();
            }
        }
    }

    public void cancel() {
        animator.cancel();
    }

    public void pause() {
        animator.pause();
    }

    @Override
    public void release() {
        super.release();
        animator.cancel();
        animator.removeAllUpdateListeners();
        animator.removeAllListeners();
        //此处如果放入子线程处理，会打印gl的错误日志，挪到主线程
        if (WorkThreadExecutor.multiThread) {
            synchronized (this) {
                if (getSurface() != null) getSurface().release();

            }
        } else {
            if (getSurface() != null) getSurface().release();

        }
        isRelease = true;
    }

    @Override
    public boolean flush() {
        if (isRelease) {
            return false;
        }
        WorkThreadExecutor.getInstance().post(() -> {
            if (WorkThreadExecutor.multiThread) {
                synchronized (this) {
                    FlutterPagPlayer.super.flush();
                }
            } else {
                FlutterPagPlayer.super.flush();
            }

        });
        return true;

//        return super.flush();
    }

    // 更新PAG渲染
    private final ValueAnimator.AnimatorUpdateListener animatorUpdateListener = new ValueAnimator.AnimatorUpdateListener() {

        @Override
        public void onAnimationUpdate(ValueAnimator animation) {
            progress = (double) (Float) animation.getAnimatedValue();
            currentPlayTime = (long) (progress * (double) animator.getDuration());
            if (WorkThreadExecutor.multiThread) {
                synchronized (FlutterPagPlayer.this) {
                    setProgress(progress);
                    flush();
                }
            } else {
                setProgress(progress);
                flush();
            }
        }
    };

    // 动画状态监听
    private final AnimatorListenerAdapter animatorListenerAdapter = new AnimatorListenerAdapter() {
        @Override
        public void onAnimationStart(Animator animator) {
            super.onAnimationStart(animator);
            if (isLoopRangeEnabled()) {
                // 前段与区间段交界处会再次回调 start，保证一次完整播放只上报一次
                if (startEventFired) {
                    return;
                }
                startEventFired = true;
            }
            notifyEvent(FlutterPagPlugin._eventStart);
        }

        @Override
        public void onAnimationEnd(Animator animation) {
            super.onAnimationEnd(animation);
            if (isLoopRangeEnabled()) {
                if (!loopStageSecond) {
                    // 前段播完：进入区间循环，不上报结束
                    configureAnimatorForStage(false);
                    animator.start();
                    return;
                }
                // 区间循环真正结束：停在区间终点并上报一次结束
                progress = loopEnd;
                currentPlayTime = animator.getDuration();
                setProgress(loopEnd);
                flush();
                notifyEvent(FlutterPagPlugin._eventEnd);
                return;
            }
            // Align with iOS platform, avoid triggering this method when stopping
            int repeatCount = ((ValueAnimator) animation).getRepeatCount();
            if (repeatCount >= 0 && (animation.getDuration() > 0) &&
                    (currentPlayTime / animation.getDuration() > repeatCount)) {
                notifyEvent(FlutterPagPlugin._eventEnd);
            }
        }

        @Override
        public void onAnimationCancel(Animator animator) {
            super.onAnimationCancel(animator);
            notifyEvent(FlutterPagPlugin._eventCancel);
        }

        @Override
        public void onAnimationRepeat(Animator animator) {
            super.onAnimationRepeat(animator);
            notifyEvent(FlutterPagPlugin._eventRepeat);
        }
    };

    void notifyEvent(String event) {
        final HashMap<String, Object> arguments = new HashMap<>();
        arguments.put(FlutterPagPlugin._argumentTextureId, textureId);
        arguments.put(FlutterPagPlugin._argumentEvent, event);
        channel.invokeMethod(FlutterPagPlugin._playCallback, arguments);
    }
}
