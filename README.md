<div align="center">

<img src="src/main/resources/trueborderless.png" width="128" height="128" alt="TrueBorderless Logo" />

# TrueBorderless

**面向 Minecraft 26.3（NeoForge，Java 25）的 Windows Vulkan 精确无边框全屏修复模组**

[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=flat-square)](https://www.minecraft.net/)
[![NeoForge](https://img.shields.io/badge/NeoForge-26.3.0.119%2B-F16436?style=flat-square)](https://neoforged.net/)
[![Java](https://img.shields.io/badge/Java-25-ED8B00?style=flat-square)](https://adoptium.net/)
[![Platform](https://img.shields.io/badge/Platform-Windows%20Vulkan-0078D6?style=flat-square)](https://www.vulkan.org/)
[![Build](https://img.shields.io/github/actions/workflow/status/Speechlessmanbilibili/TrueBorderless/build.yml?branch=main&style=flat-square&label=CI)](https://github.com/Speechlessmanbilibili/TrueBorderless/actions)
[![License](https://img.shields.io/badge/License-LGPL--3.0--or--later-blue?style=flat-square)](LICENSE)

**简体中文** | [English](README_EN.md)

</div>

---

## 背景与解决的问题

在 Minecraft 26.3 原版中，RenderPearl Vulkan 后端没有启用 `VK_EXT_full_screen_exclusive`；为了避免显卡驱动将精确满屏的无边框窗口自动提升为独占全屏（导致系统音量条与输入法候选框不可见），原版在 Windows 无边框模式下将窗口宽度额外加宽了 1 px（例如 4K 显示器变为 `3841 × 2160`）。

这一变通虽然避免了强制独占全屏，但会同时破坏 1:1 像素对齐，并触发 NVIDIA App 录屏等桌面捕获管线的分辨率上限校验失败（导致开始录制后立即自动结束）。

**TrueBorderless** 采用现代 Vulkan 游戏的标准方案，通过 `VK_EXT_full_screen_exclusive` 显式禁止交换链提升为独占全屏，同时成对移除原版的 1 px 宽度偏移：

| 方案 | 精确 1:1 分辨率 | 音量条与输入法浮层 | NVIDIA App 录屏 | 顺滑 Alt+Tab 切屏 | 兼容 DLSS-G 帧生成 |
| :--- | :---: | :---: | :---: | :---: | :---: |
| 原版无边框全屏（+1 px 变通） | 否（宽 +1 px） | 支持 | 可能自动中断 | 支持 | 支持 |
| 独占全屏 | 支持 | 不可见 | 支持 | 黑屏闪烁 | 视驱动行为 |
| **TrueBorderless（本模组）** | **支持（精确 1:1）** | **支持** | **支持** | **支持** | **支持** |

## 环境要求

- **操作系统**：Windows 10 或 Windows 11
- **游戏版本**：Minecraft 26.3
- **加载器**：NeoForge 26.3.0.119 及以上
- **Java 版本**：Java 25
- **图形设置**：视频设置中选用 Vulkan 图形后端，并保持“独占全屏”为关闭状态

## 安装与验证

1. 从 [Releases](https://github.com/Speechlessmanbilibili/TrueBorderless/releases) 下载发布包，或按下方步骤自行构建，得到 `trueborderless-26.3-0.1.0-neoforge.jar`。
2. 将 JAR 文件放入客户端 `mods` 目录并启动游戏（无需前置模组，也无需额外配置）。
3. 进入游戏后，可在 `logs/latest.log` 中搜索 `[TrueBorderless]` 验证启用状态：若看到“Vulkan 设备已启用 `VK_KHR_get_surface_capabilities2` 与 `VK_EXT_full_screen_exclusive`，非独占无边框模式将使用精确显示器分辨率”，即表示已正常生效。

## 工作原理

1. **补齐实例与设备扩展**：在 Windows 上启动 Vulkan 后端时，向 `VulkanInstance` 补充 `VK_KHR_get_surface_capabilities2` 实例扩展，并向 `VulkanFeatureSets.optionalFeatureSets()` 追加包含 `VK_EXT_full_screen_exclusive` 的可选特性集。
2. **核验设备真实能力**：在 `VulkanDevice` 构造完成时检查实例与逻辑设备是否同时启用上述两项扩展。若运行于 OpenGL 后端、非 Windows 系统，或显卡驱动不支持该扩展，模组保持静默并完整回退原版行为。
3. **非独占交换链显式禁升独占**：在 `VulkanGpuSurface.configure()` 调用 `vkCreateSwapchainKHR` 时，只要玩家未在视频设置中开启“独占全屏”，即在 `pNext` 链头插入 `VkSurfaceFullScreenExclusiveInfoEXT`（`VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT`），调用返回后原样恢复原 `pNext`。
4. **成对移除原版 1 px 偏移**：当全部前置条件就绪时，同步移除 `Window.applyBorderlessFullscreenWindow()` 中的 `+1 px` 窗口宽度偏移与 `Window.framebufferWidthPadding()` 中的 `-1 px` 帧缓冲宽度扣减，保证窗口、主帧缓冲与交换链三者严格 1:1 对齐。
5. **尊重独占全屏开关**：当玩家在视频设置中主动开启“独占全屏”时，模组自动让出控制权，不干预交换链创建。

## 兼容性

- **模组兼容**：与 PhotonRT（光子追踪）、Sodium、Iris、SuperResolution、Physics Mod Pro 及 NVIDIA Streamline（DLSS-G 多帧生成）等客户端渲染模组兼容共存。
- **平台与后端边界**：本模组为纯客户端模组，仅在 Windows 平台的 Vulkan 非独占全屏模式下生效；Linux、macOS 或 OpenGL 后端下安全无副作用。

## 从源码构建与测试

确保本机已安装 JDK 25，在仓库根目录执行：

```powershell
.\gradlew.bat test build --no-daemon
```

在类 Unix 环境或 CI 中可执行：

```bash
./gradlew test build --no-daemon
```

构建产物输出至 `build/libs/trueborderless-26.3-0.1.0-neoforge.jar`。

## 许可证

本项目基于 **GNU Lesser General Public License v3.0 or later（LGPL-3.0-or-later）** 开源发布。

完整许可条款请参阅根目录下的 [LICENSE](LICENSE)（LGPL v3.0 附加条款）与 [COPYING](COPYING)（GPL v3.0 基础条款）。
