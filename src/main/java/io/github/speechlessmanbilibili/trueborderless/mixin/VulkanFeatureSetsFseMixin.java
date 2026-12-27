package io.github.speechlessmanbilibili.trueborderless.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import io.github.speechlessmanbilibili.trueborderless.TrueBorderlessRuntime;
import java.util.Set;
import org.lwjgl.vulkan.EXTFullScreenExclusive;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 向 RenderPearl 的可选特性集协商列表注册 Windows 独占全屏控制扩展
 * {@code VK_EXT_full_screen_exclusive}。
 * <p>
 * 以可选特性集加入：显卡驱动支持时自动开启，不支持时 RenderPearl 会平滑跳过而不会导致启动失败。
 */
@Mixin(value = VulkanFeatureSets.class, remap = false)
public abstract class VulkanFeatureSetsFseMixin {
    @Unique
    private static final FeatureSet TRUEBORDERLESS$FULL_SCREEN_EXCLUSIVE = new FeatureSet(
            "TrueBorderless FullScreenExclusive",
            Set.of(EXTFullScreenExclusive.VK_EXT_FULL_SCREEN_EXCLUSIVE_EXTENSION_NAME),
            Set.of());

    @Inject(method = "optionalFeatureSets", at = @At("RETURN"))
    private static void trueborderless$appendFullScreenExclusiveFeatureSet(
            CallbackInfoReturnable<Set<FeatureSet>> cir) {
        if (!TrueBorderlessRuntime.isWindows()) {
            return;
        }
        Set<FeatureSet> sets = cir.getReturnValue();
        if (sets != null) {
            sets.add(TRUEBORDERLESS$FULL_SCREEN_EXCLUSIVE);
        }
    }
}
