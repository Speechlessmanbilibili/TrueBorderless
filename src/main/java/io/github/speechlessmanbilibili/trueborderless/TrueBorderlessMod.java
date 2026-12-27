package io.github.speechlessmanbilibili.trueborderless;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/**
 * TrueBorderless 客户端模组入口。
 * <p>
 * 仅在 Windows 且游戏实际运行 RenderPearl Vulkan 后端、并且驱动支持
 * {@code VK_EXT_full_screen_exclusive} 时生效：在非独占无边框模式下为交换链显式声明
 * {@code VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT}，同时成对移除原版为规避独占全屏而附加的
 * {@code +1 px} 窗口宽度偏移与 {@code -1 px} 帧缓冲宽度扣减。
 */
@Mod(value = TrueBorderlessRuntime.MOD_ID, dist = Dist.CLIENT)
public final class TrueBorderlessMod {
    public TrueBorderlessMod() {
        TrueBorderlessRuntime.LOGGER.info(
                "{} 客户端模组已加载（当前系统是否为 Windows：{}）",
                TrueBorderlessRuntime.LOG_PREFIX,
                TrueBorderlessRuntime.isWindows());
    }
}
