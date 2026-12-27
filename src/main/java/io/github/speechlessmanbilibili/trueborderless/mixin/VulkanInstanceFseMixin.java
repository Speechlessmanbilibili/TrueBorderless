package io.github.speechlessmanbilibili.trueborderless.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanInstance;
import io.github.speechlessmanbilibili.trueborderless.TrueBorderlessRuntime;
import java.util.Set;
import org.lwjgl.vulkan.KHRGetSurfaceCapabilities2;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 RenderPearl 构建 {@link VulkanInstance} 并将扩展清单提交给 {@code vkCreateInstance} 之前，
 * 为 Windows 平台补齐 {@code VK_EXT_full_screen_exclusive} 所依赖的实例扩展
 * {@code VK_KHR_get_surface_capabilities2}（仅在本机驱动支持时追加）。
 */
@Mixin(value = VulkanInstance.class, remap = false)
public abstract class VulkanInstanceFseMixin {
    @Shadow
    @Final
    private Set<String> enabledExtensions;

    @Shadow
    private Set<String> getSupportedInstanceExtensions() {
        throw new AssertionError();
    }

    @Inject(
            method = "<init>",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/mojang/renderpearl/backend/vulkan/VulkanDebug;create(IZLjava/util/Set;Ljava/util/Set;)Lcom/mojang/renderpearl/backend/vulkan/VulkanDebug;",
                            shift = At.Shift.AFTER))
    private void trueborderless$appendSurfaceCapabilities2Extension(
            int apiVersion, boolean enableValidation, boolean enableRenderDoc, CallbackInfo ci) {
        if (!TrueBorderlessRuntime.isWindows()) {
            return;
        }
        try {
            String extName = KHRGetSurfaceCapabilities2.VK_KHR_GET_SURFACE_CAPABILITIES_2_EXTENSION_NAME;
            if (enabledExtensions.contains(extName)) {
                return;
            }
            Set<String> supported = getSupportedInstanceExtensions();
            if (supported.contains(extName) && enabledExtensions.add(extName)) {
                TrueBorderlessRuntime.logInstanceExtensionAddedOnce(extName);
            }
        } catch (Throwable ex) {
            TrueBorderlessRuntime.LOGGER.warn(
                    "{} 追加 {} 实例扩展时发生异常，将继续使用原版默认扩展",
                    TrueBorderlessRuntime.LOG_PREFIX,
                    KHRGetSurfaceCapabilities2.VK_KHR_GET_SURFACE_CAPABILITIES_2_EXTENSION_NAME,
                    ex);
        }
    }
}
