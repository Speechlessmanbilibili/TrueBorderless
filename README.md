# TrueBorderless

面向 Minecraft 26.3（NeoForge，Java 25）的 Windows Vulkan 精确无边框全屏修复模组。

在 Minecraft 26.3 原版中，RenderPearl Vulkan 后端未启用 `VK_EXT_full_screen_exclusive`；为了避免显卡驱动将精确满屏的无边框窗口自动提升为独占全屏（导致系统音量条与输入法候选框不可见），原版在 Windows 无边框模式下将窗口宽度额外增加了 `1 px`（例如 4K 屏变为 `3841 × 2160`）。这种变通不仅破坏了精确满屏尺寸，还会触发 NVIDIA 录屏等桌面捕获管线的分辨率上限校验失败。

**TrueBorderless** 采用现代 Vulkan 游戏的标准方案，在 Windows 的 RenderPearl Vulkan 非独占无边框模式下实现真正的精确无边框全屏：

- 保持与显示器物理分辨率严格 1:1 对齐（例如 `3840 × 2160` 窗口、主帧缓冲与交换链）
- 正常显示 Windows 系统音量条、中文输入法候选框等桌面浮层
- 顺滑支持 Alt+Tab 切屏、FreeSync 与 NVIDIA App 录屏
- 与 PhotonRT、Sodium、Iris、SuperResolution、Physics Mod Pro 及 NVIDIA Streamline DLSS-G 兼容共存

> 当前仓库默认保留所有权利（`All Rights Reserved`），未预设开源许可证。

## 工作原理

1. **补齐实例与设备扩展**：在 Windows 上启动 Vulkan 后端时，向 `VulkanInstance` 补充 `VK_KHR_get_surface_capabilities2` 实例扩展，并向 `VulkanFeatureSets.optionalFeatureSets()` 追加包含 `VK_EXT_full_screen_exclusive` 的可选特性集。
2. **确认设备真实能力**：在 `VulkanDevice` 构造完成时，核验实例与逻辑设备是否同时成功启用上述两项扩展。若游戏运行在 OpenGL 后端、非 Windows 系统，或显卡驱动不支持该扩展，模组保持静默，完全回退原版行为。
3. **非独占交换链显式禁升独占**：在 `VulkanGpuSurface.configure()` 调用 `vkCreateSwapchainKHR` 时，只要玩家未在视频设置中开启独占全屏，就通过 `pNext` 链头插 `VkSurfaceFullScreenExclusiveInfoEXT`（`VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT`），调用结束后原样还原原 `pNext`。
4. **成对移除原版 `1 px` 偏移**：当上述条件全部就绪时，同步移除 `Window.applyBorderlessFullscreenWindow()` 中的 `+1 px` 窗口宽度偏移与 `Window.framebufferWidthPadding()` 中的 `-1 px` 帧缓冲宽度扣减，避免画面被拉伸或缩窄。
5. **尊重玩家独占全屏选择**：如果在游戏视频设置中开启“独占全屏”，模组会立即让出控制权，不向交换链注入 `VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT`。

## 环境要求

- Minecraft `26.3`
- NeoForge `26.3.0.119` 及以上
- Java `25`
- Windows 10 或 Windows 11，且在视频设置中选用 Vulkan 图形后端（关闭“独占全屏”）

## 构建与测试

```powershell
.\gradlew.bat test build --no-daemon
```

产物位于 `build/libs/trueborderless-26.3-0.1.0-neoforge.jar`，直接放入客户端 `mods` 目录即可。
