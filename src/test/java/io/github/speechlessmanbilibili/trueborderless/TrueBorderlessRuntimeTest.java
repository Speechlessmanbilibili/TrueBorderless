package io.github.speechlessmanbilibili.trueborderless;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.EXTFullScreenExclusive;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VkSurfaceFullScreenExclusiveInfoEXT;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;

/**
 * 验证 TrueBorderless 核心判定逻辑、窗口与帧缓冲成对宽度回退策略，以及
 * {@link VkSurfaceFullScreenExclusiveInfoEXT} 原生结构体 {@code pNext} 链接与恢复。
 */
final class TrueBorderlessRuntimeTest {
    @BeforeEach
    void resetState() {
        TrueBorderlessRuntime.resetForTests();
    }

    @Test
    void exactBorderlessBoundsOnlyEnabledOnWindowsVulkanNonExclusiveWithFse() {
        assertTrue(TrueBorderlessRuntime.shouldUseExactBorderlessBounds(true, true, false));
        assertFalse(TrueBorderlessRuntime.shouldUseExactBorderlessBounds(false, true, false));
        assertFalse(TrueBorderlessRuntime.shouldUseExactBorderlessBounds(true, false, false));
        assertFalse(TrueBorderlessRuntime.shouldUseExactBorderlessBounds(true, true, true));
    }

    @Test
    void disallowExclusiveFullscreenRespectsPlatformExtensionAndUserMode() {
        assertTrue(TrueBorderlessRuntime.shouldDisallowExclusiveFullscreen(true, true, false));
        assertFalse(TrueBorderlessRuntime.shouldDisallowExclusiveFullscreen(false, true, false));
        assertFalse(TrueBorderlessRuntime.shouldDisallowExclusiveFullscreen(true, false, false));
        assertFalse(TrueBorderlessRuntime.shouldDisallowExclusiveFullscreen(true, true, true));
    }

    @Test
    void resolveBorderlessWidthRemovesPaddingOnlyWhenActiveAndSafe() {
        assertEquals(3840, TrueBorderlessRuntime.resolveBorderlessWidth(3841, true));
        assertEquals(2560, TrueBorderlessRuntime.resolveBorderlessWidth(2561, true));
        assertEquals(3841, TrueBorderlessRuntime.resolveBorderlessWidth(3841, false));
        assertEquals(1, TrueBorderlessRuntime.resolveBorderlessWidth(1, true));
        assertEquals(0, TrueBorderlessRuntime.resolveBorderlessWidth(0, true));
    }

    @Test
    void resolveFramebufferWidthPaddingStaysPairedWithBorderlessWidth() {
        assertEquals(0, TrueBorderlessRuntime.resolveFramebufferWidthPadding(1, true));
        assertEquals(1, TrueBorderlessRuntime.resolveFramebufferWidthPadding(1, false));
        assertEquals(0, TrueBorderlessRuntime.resolveFramebufferWidthPadding(0, true));
        assertEquals(0, TrueBorderlessRuntime.resolveFramebufferWidthPadding(0, false));
    }

    @Test
    void chainFullScreenExclusiveDisallowedPreservesExistingPNextAndRestoresCleanly() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSwapchainCreateInfoKHR createInfo = VkSwapchainCreateInfoKHR.calloc(stack).sType$Default();
            long existingPNext = 0x1234_5678_9ABC_DEF0L;
            createInfo.pNext(existingPNext);

            long savedPNext = TrueBorderlessRuntime.chainFullScreenExclusiveDisallowed(stack, createInfo);
            assertEquals(existingPNext, savedPNext);

            long chainedAddr = createInfo.pNext();
            assertNotEquals(0L, chainedAddr);
            assertNotEquals(existingPNext, chainedAddr);

            VkSurfaceFullScreenExclusiveInfoEXT chained = VkSurfaceFullScreenExclusiveInfoEXT.create(chainedAddr);
            assertEquals(
                    EXTFullScreenExclusive.VK_STRUCTURE_TYPE_SURFACE_FULL_SCREEN_EXCLUSIVE_INFO_EXT,
                    chained.sType());
            assertEquals(existingPNext, chained.pNext());
            assertEquals(
                    EXTFullScreenExclusive.VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT,
                    chained.fullScreenExclusive());

            createInfo.pNext(savedPNext);
            assertEquals(existingPNext, createInfo.pNext());
        }
    }

    @Test
    void describePresentModeFormatsStandardModes() {
        assertEquals(
                "IMMEDIATE", TrueBorderlessRuntime.describePresentMode(KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR));
        assertEquals("MAILBOX", TrueBorderlessRuntime.describePresentMode(KHRSurface.VK_PRESENT_MODE_MAILBOX_KHR));
        assertEquals("FIFO", TrueBorderlessRuntime.describePresentMode(KHRSurface.VK_PRESENT_MODE_FIFO_KHR));
        assertEquals(
                "FIFO_RELAXED",
                TrueBorderlessRuntime.describePresentMode(KHRSurface.VK_PRESENT_MODE_FIFO_RELAXED_KHR));
        assertEquals("UNKNOWN(99)", TrueBorderlessRuntime.describePresentMode(99));
    }
}
