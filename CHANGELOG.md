## 1.0.10+kids.loop1（fork，kidseng_flutter 定制）
* 新增区间循环能力：`PAGView` 增加 `loopStart` / `loopEnd`（0~1 进度，默认 0 / 1）
* 语义：`[0, loopStart]` 播放一次，之后在 `[loopStart, loopEnd]` 内按 `repeatCount` 循环（-1 无限循环）
* 默认值与不传该参数时行为与 1.0.10 完全一致（iOS / Android 均只在区间生效时走新逻辑）
* iOS：时间轴改为把「虚拟播放时长」映射到区间进度，`pause/stop/setProgress/resume` 语义不变
* Android：区间模式下 animator 分两段驱动（前段一次 + 区间循环），`onAnimationStart` 只上报一次，`onAnimationEnd` 只在区间循环真正结束时上报

## 1.0.10
* 修复iOS上setProgress与start不生效的问题
* 修复iOS上动画暂停后恢复会跳过暂停时长的问题
* 修复iOS上动画播放完毕后无法重新播放的问题

## 1.0.9
* 适配Flutter 3.35与新版surface API
* 升级Android SDK到35

## 1.0.8
* 增加相同资源路径则复用的功能，可设置关闭

## 1.0.7
* 修复1.0.6安卓代码未正确包含的问题

## 1.0.6
* 提升libpag库版本
* 安卓库提升kotlin-gradle-plugin版本
* 安卓原生侧添加缓存，加快加载速度
* 安卓原生侧支持多线程，优化卡顿情况
* ！！！未正确发布，不可用！！！

## 1.0.5
* 增加鸿蒙支持

## 1.0.4
* 增加展位图参数

## 1.0.3
* 删除gradle无用引用

## 1.0.2
* 修正Android repeatCount空异常

## 1.0.1
* 修正命名规范的疏漏，podspec未修改

## 1.0.0
* 封装PAG动画使用方式
* 支持二进制、网络连接、资源文件等加载方式
* 提供动画流程中的事件监听，与原生API一致

