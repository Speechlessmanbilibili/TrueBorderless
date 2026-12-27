package io.github.speechlessmanbilibili.trueborderless.mixin;

import com.mojang.blaze3d.platform.Window;
import io.github.speechlessmanbilibili.trueborderless.TrueBorderlessRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 同步原版 {@link Window} 的独占全屏偏好，并在 Windows Vulkan 已确认启用
 * {@code VK_EXT_full_screen_exclusive} 时，成对移除 {@code applyBorderlessFullscreenWindow()} 中的
 * {@code +1 px} 窗口宽度偏移与 {@code framebufferWidthPadding()} 中的 {@code -1 px} 帧缓冲扣减，
 * 使窗口与主帧缓冲均精确贴合显示器物理分辨率（如 3840x2160）。
 */
@Mixin(value = Window.class, remap = false)
public abstract class WindowBorderlessPaddingMixin {
    @Shadow
    private boolean exclusiveFullscreen;

    @Inject(method = "setMode", at = @At("HEAD"))
    private void trueborderless$syncExclusiveFullscreenPreference(CallbackInfo ci) {
        TrueBorderlessRuntime.setExclusiveFullscreenRequested(this.exclusiveFullscreen);
    }

    @ModifyArg(
            method = "applyBorderlessFullscreenWindow",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/platform/Window;setWindowSizeAndPosition(IIII)Z"),
            index = 2)
    private int trueborderless$useExactMonitorWidthWhenFseDisallowed(int paddedWidth) {
        int resolvedWidth = TrueBorderlessRuntime.resolveBorderlessWidth(paddedWidth);
        if (resolvedWidth != paddedWidth) {
            TrueBorderlessRuntime.LOGGER.info(
                    "{} 已移除无边框全屏 +1 px 宽度偏移：{} -> {}",
                    TrueBorderlessRuntime.LOG_PREFIX,
                    paddedWidth,
                    resolvedWidth);
        }
        return resolvedWidth;
    }

    @Inject(method = "framebufferWidthPadding", at = @At("RETURN"), cancellable = true)
    private void trueborderless$zeroFramebufferWidthPaddingWhenExactBounds(
            CallbackInfoReturnable<Integer> cir) {
        int vanillaPadding = cir.getReturnValueI();
        int resolvedPadding = TrueBorderlessRuntime.resolveFramebufferWidthPadding(vanillaPadding);
        if (resolvedPadding != vanillaPadding) {
            cir.setReturnValue(resolvedPadding);
        }
    }
}
