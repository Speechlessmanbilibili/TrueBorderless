<div align="center">

<img src="src/main/resources/trueborderless.png" width="128" height="128" alt="TrueBorderless Logo" />

# TrueBorderless

**True Windows Vulkan borderless fullscreen fix for Minecraft 26.3 (NeoForge, Java 25)**

[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=flat-square)](https://www.minecraft.net/)
[![NeoForge](https://img.shields.io/badge/NeoForge-26.3.0.119%2B-F16436?style=flat-square)](https://neoforged.net/)
[![Java](https://img.shields.io/badge/Java-25-ED8B00?style=flat-square)](https://adoptium.net/)
[![Platform](https://img.shields.io/badge/Platform-Windows%20Vulkan-0078D6?style=flat-square)](https://www.vulkan.org/)
[![Build](https://img.shields.io/github/actions/workflow/status/Speechlessmanbilibili/TrueBorderless/build.yml?branch=main&style=flat-square&label=CI)](https://github.com/Speechlessmanbilibili/TrueBorderless/actions)
[![License](https://img.shields.io/badge/License-LGPL--3.0--or--later-blue?style=flat-square)](LICENSE)

**English** | [简体中文](README_ZH.md)

</div>

---

## Why TrueBorderless?

In vanilla Minecraft 26.3, the RenderPearl Vulkan backend does not enable `VK_EXT_full_screen_exclusive`. To prevent GPU drivers from promoting an exact-size borderless window into exclusive fullscreen (which hides Windows volume overlays and IME candidate windows), vanilla adds `+1 px` to the borderless window width on Windows (e.g., `3841 × 2160` on a 4K display).

While that workaround avoids forced exclusive fullscreen, it breaks exact 1:1 pixel dimensions and causes desktop capture pipelines such as NVIDIA App screen recording to exceed their resolution limits and terminate immediately.

**TrueBorderless** adopts the standard modern Vulkan approach by explicitly disallowing exclusive fullscreen promotion via `VK_EXT_full_screen_exclusive` and cleanly removing vanilla’s `1 px` width workaround:

| Mode | Exact 1:1 Resolution | Volume OSD & IME Overlay | NVIDIA App Recording | Seamless Alt+Tab | DLSS-G Frame Gen |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Vanilla Borderless (+1 px workaround) | No (+1 px wide) | Visible | May auto-stop | Yes | Yes |
| Exclusive Fullscreen | Yes | Hidden | Yes | Black-screen flicker | Driver-dependent |
| **TrueBorderless (This Mod)** | **Yes (Exact 1:1)** | **Visible** | **Yes** | **Yes** | **Yes** |

## Requirements

- **OS**: Windows 10 or Windows 11
- **Game**: Minecraft 26.3
- **Mod Loader**: NeoForge 26.3.0.119 or newer
- **Java**: Java 25
- **Video Settings**: Select the Vulkan graphics backend and keep “Exclusive Fullscreen” disabled

## Installation & Verification

1. Download the release JAR from [Releases](https://github.com/Speechlessmanbilibili/TrueBorderless/releases) or build from source (`trueborderless-26.3-0.1.0-neoforge.jar`).
2. Drop the JAR into your client `mods` folder and launch the game. No dependencies or extra configuration are required.
3. Check `logs/latest.log` for `[TrueBorderless]` to confirm that `VK_KHR_get_surface_capabilities2` and `VK_EXT_full_screen_exclusive` are both active.

## How It Works

1. **Instance & Device Extensions**: On Windows Vulkan startup, injects `VK_KHR_get_surface_capabilities2` into `VulkanInstance` and registers an optional `VK_EXT_full_screen_exclusive` feature set in `VulkanFeatureSets.optionalFeatureSets()`.
2. **Runtime Capability Verification**: Confirms both extensions are actually enabled when `VulkanDevice` finishes initialization. On OpenGL, non-Windows platforms, or unsupported drivers, the mod stays completely inactive and falls back to vanilla behavior.
3. **Explicit Non-Exclusive Swapchain**: Inside `VulkanGpuSurface.configure()` around `vkCreateSwapchainKHR`, prepends `VkSurfaceFullScreenExclusiveInfoEXT` (`VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT`) to `createInfo.pNext` whenever exclusive fullscreen is off, and restores the original `pNext` chain immediately afterward.
4. **Paired Removal of the 1 px Padding**: Once active, removes both the `+1 px` window width padding in `Window.applyBorderlessFullscreenWindow()` and the matching `-1 px` deduction in `Window.framebufferWidthPadding()` so window, framebuffer, and swapchain dimensions match 1:1.
5. **Respects User Preference**: Enabling “Exclusive Fullscreen” in Video Settings yields control immediately without injecting `VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT`.

## Compatibility

- **Mod Compatibility**: Works alongside PhotonRT, Sodium, Iris, SuperResolution, Physics Mod Pro, and NVIDIA Streamline (DLSS-G Multi Frame Generation).
- **Platform Scope**: Client-side only. Active exclusively on Windows under non-exclusive Vulkan borderless fullscreen; inert on Linux, macOS, and OpenGL.

## Building from Source

With JDK 25 installed, run in the repository root:

```powershell
.\gradlew.bat test build --no-daemon
```

On Unix-like environments or CI:

```bash
./gradlew test build --no-daemon
```

The built JAR is written to `build/libs/trueborderless-26.3-0.1.0-neoforge.jar`.

## License

This project is licensed under the **GNU Lesser General Public License v3.0 or later (LGPL-3.0-or-later)**.

See [LICENSE](LICENSE) (LGPL v3.0 additional permissions) and [COPYING](COPYING) (GPL v3.0 base license) for full terms.
