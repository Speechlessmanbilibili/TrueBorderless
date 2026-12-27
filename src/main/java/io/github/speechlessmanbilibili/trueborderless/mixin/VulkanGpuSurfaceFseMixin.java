package io.github.speechlessmanbilibili.trueborderless.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import io.github.speechlessmanbilibili.trueborderless.TrueBorderlessRuntime;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkExtent2D;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 在 {@link VulkanGpuSurface#configure} 创建 Vulkan 交换链时，
 * 当处于 Windows 非独占模式且驱动已启用 {@code VK_EXT_full_screen_exclusive}，
 * 向 {@link VkSwapchainCreateInfoKHR#pNext} 注入
 * {@code VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT}，阻止驱动将精确满屏无边框窗口提升为独占全屏。
 */
@Mixin(value = VulkanGpuSurface.class, remap = false)
public abstract class VulkanGpuSurfaceFseMixin {
    @WrapOperation(
            method = "configure",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lorg/lwjgl/vulkan/KHRSwapchain;vkCreateSwapchainKHR(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"))
    private int trueborderless$injectFullScreenExclusiveDisallowed(
            VkDevice vkDevice,
            VkSwapchainCreateInfoKHR createInfo,
            VkAllocationCallbacks allocator,
            LongBuffer pSwapchain,
            Operation<Integer> original) {
        if (!TrueBorderlessRuntime.shouldDisallowExclusiveFullscreen(vkDevice)) {
            return original.call(vkDevice, createInfo, allocator, pSwapchain);
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long previousPNext = TrueBorderlessRuntime.chainFullScreenExclusiveDisallowed(stack, createInfo);
            try {
                int result = original.call(vkDevice, createInfo, allocator, pSwapchain);
                if (result == VK10.VK_SUCCESS) {
                    VkExtent2D extent = createInfo.imageExtent();
                    TrueBorderlessRuntime.LOGGER.info(
                            "{} 已为非独占交换链注入 VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT（{}x{}，presentMode={}）",
                            TrueBorderlessRuntime.LOG_PREFIX,
                            extent.width(),
                            extent.height(),
                            TrueBorderlessRuntime.describePresentMode(createInfo.presentMode()));
                }
                return result;
            } finally {
                // 无论成功或失败均原样恢复 pNext，避免指向已弹出栈帧的悬空地址
                createInfo.pNext(previousPNext);
            }
        }
    }
}
