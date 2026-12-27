package io.github.speechlessmanbilibili.trueborderless.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanInstance;
import io.github.speechlessmanbilibili.trueborderless.TrueBorderlessRuntime;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 RenderPearl 完成 {@link VulkanDevice} 创建时记录真实的实例与设备扩展启用状态，
 * 供随后创建的 {@code Window} 决定是否移除原版 {@code +1 px} 无边框宽度偏移。
 */
@Mixin(value = VulkanDevice.class, remap = false)
public abstract class VulkanDeviceFseMixin {
    @Shadow
    @Final
    private VulkanInstance instance;

    @Shadow
    @Final
    private VkDevice vkDevice;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void trueborderless$recordFseCapabilities(CallbackInfo ci) {
        VkInstance vkInstance = this.instance != null ? this.instance.vkInstance() : null;
        boolean surfaceCaps2Enabled =
                vkInstance != null && vkInstance.getCapabilities().VK_KHR_get_surface_capabilities2;
        boolean fseDeviceEnabled =
                this.vkDevice != null && this.vkDevice.getCapabilities().VK_EXT_full_screen_exclusive;
        TrueBorderlessRuntime.onVulkanDeviceCreated(surfaceCaps2Enabled, fseDeviceEnabled);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void trueborderless$resetFseCapabilities(CallbackInfo ci) {
        TrueBorderlessRuntime.onVulkanDeviceClosed();
    }
}
