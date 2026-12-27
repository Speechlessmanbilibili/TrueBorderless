package io.github.speechlessmanbilibili.trueborderless;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.EXTFullScreenExclusive;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkSurfaceFullScreenExclusiveInfoEXT;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 集中管理 TrueBorderless 的运行期状态与纯 Java 判定逻辑。
 * <p>
 * 边界前提：
 * <ul>
 *     <li>仅当系统为 Windows，且当前 Vulkan 实例与逻辑设备同时成功启用
 *     {@code VK_KHR_get_surface_capabilities2} 和 {@code VK_EXT_full_screen_exclusive} 时，
 *     才允许移除原版无边框全屏的 {@code +1 px} 窗口宽度偏移与 {@code -1 px} 帧缓冲扣减；</li>
 *     <li>若游戏回退到 OpenGL 后端，或显卡驱动不支持上述扩展，所有状态均保持关闭，
 *     原版窗口尺寸与交换链创建逻辑完全不受影响；</li>
 *     <li>若玩家在游戏设置中显式开启独占全屏（{@code exclusiveFullscreen = true}），
 *     本模组会主动让出控制权，不向交换链注入 {@code VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT}。</li>
 * </ul>
 */
public final class TrueBorderlessRuntime {
    /** 模组 ID。 */
    public static final String MOD_ID = "trueborderless";

    /** 统一日志前缀，便于在 latest.log 中快速定位本模组输出。 */
    public static final String LOG_PREFIX = "[TrueBorderless]";

    /** 与原版 {@code Window.BORDERLESS_FULLSCREEN_PADDING} 一致的宽度偏移量（单位：像素）。 */
    public static final int VANILLA_BORDERLESS_WIDTH_PADDING = 1;

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final boolean IS_WINDOWS =
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

    private static final AtomicBoolean INSTANCE_EXT_LOGGED = new AtomicBoolean(false);

    private static volatile boolean fseDisallowedSupported;
    private static volatile boolean exclusiveFullscreenRequested;

    private TrueBorderlessRuntime() {}

    /** 当前操作系统是否为 Windows。 */
    public static boolean isWindows() {
        return IS_WINDOWS;
    }

    /** 当前活动 Vulkan 设备是否已具备禁用独占全屏提升的完整扩展条件。 */
    public static boolean isFseDisallowedSupported() {
        return fseDisallowedSupported;
    }

    /** 玩家当前是否请求独占全屏模式。 */
    public static boolean isExclusiveFullscreenRequested() {
        return exclusiveFullscreenRequested;
    }

    /** 在首次成功向 VulkanInstance 注入 {@code VK_KHR_get_surface_capabilities2} 时打印一次信息日志。 */
    public static void logInstanceExtensionAddedOnce(String extensionName) {
        if (INSTANCE_EXT_LOGGED.compareAndSet(false, true)) {
            LOGGER.info("{} 已向 VulkanInstance 注入实例扩展 {}", LOG_PREFIX, extensionName);
        } else {
            LOGGER.debug("{} 已向 VulkanInstance 注入实例扩展 {}", LOG_PREFIX, extensionName);
        }
    }

    /**
     * 在 RenderPearl 构造 {@code VulkanDevice} 完成后登记实际生效的扩展能力。
     *
     * @param surfaceCapabilities2Enabled 实例侧是否已启用 {@code VK_KHR_get_surface_capabilities2}
     * @param fseDeviceExtensionEnabled 设备侧是否已启用 {@code VK_EXT_full_screen_exclusive}
     */
    public static void onVulkanDeviceCreated(
            boolean surfaceCapabilities2Enabled, boolean fseDeviceExtensionEnabled) {
        boolean ready = IS_WINDOWS && surfaceCapabilities2Enabled && fseDeviceExtensionEnabled;
        fseDisallowedSupported = ready;
        if (ready) {
            LOGGER.info(
                    "{} Vulkan 设备已启用 VK_KHR_get_surface_capabilities2 与 VK_EXT_full_screen_exclusive，"
                            + "非独占无边框模式将使用精确显示器分辨率",
                    LOG_PREFIX);
        } else if (IS_WINDOWS) {
            LOGGER.info(
                    "{} 当前 Vulkan 设备未同时启用 FSE 扩展（surfaceCapabilities2={}，fullScreenExclusive={}），"
                            + "将保持原版 +1 px 无边框回退策略",
                    LOG_PREFIX,
                    surfaceCapabilities2Enabled,
                    fseDeviceExtensionEnabled);
        }
    }

    /** 在 {@code VulkanDevice} 关闭时复位能力标志，防止残留旧设备状态。 */
    public static void onVulkanDeviceClosed() {
        fseDisallowedSupported = false;
    }

    /** 同步 {@code Window.exclusiveFullscreen} 偏好，覆盖首次建窗与热切换场景。 */
    public static void setExclusiveFullscreenRequested(boolean exclusive) {
        exclusiveFullscreenRequested = exclusive;
    }

    /** 运行期判断：当前无边框窗口是否应移除原版 {@code +1 px} 宽度偏移。 */
    public static boolean shouldUseExactBorderlessBounds() {
        return shouldUseExactBorderlessBounds(IS_WINDOWS, fseDisallowedSupported, exclusiveFullscreenRequested);
    }

    /** 纯函数判定：仅在 Windows、Vulkan FSE 扩展已就绪且未开启独占全屏时返回 {@code true}。 */
    public static boolean shouldUseExactBorderlessBounds(
            boolean isWindows, boolean fseReady, boolean exclusiveRequested) {
        return isWindows && fseReady && !exclusiveRequested;
    }

    /**
     * 运行期计算无边框全屏窗口最终宽度：满足精确无边框条件时减去原版 {@code +1 px} 偏移，
     * 否则原样保留原版传入宽度。
     */
    public static int resolveBorderlessWidth(int vanillaPaddedWidth) {
        return resolveBorderlessWidth(vanillaPaddedWidth, shouldUseExactBorderlessBounds());
    }

    /** 纯函数计算无边框窗口宽度，保护非正尺寸等异常边界。 */
    public static int resolveBorderlessWidth(int vanillaPaddedWidth, boolean useExactBorderlessBounds) {
        if (useExactBorderlessBounds && vanillaPaddedWidth > VANILLA_BORDERLESS_WIDTH_PADDING) {
            return vanillaPaddedWidth - VANILLA_BORDERLESS_WIDTH_PADDING;
        }
        return vanillaPaddedWidth;
    }

    /**
     * 运行期计算 {@code Window.framebufferWidthPadding()} 返回值：
     * 已移除窗口 {@code +1 px} 偏移时同步归零，确保帧缓冲与交换链保持严格 1:1 像素对齐。
     */
    public static int resolveFramebufferWidthPadding(int vanillaPadding) {
        return resolveFramebufferWidthPadding(vanillaPadding, shouldUseExactBorderlessBounds());
    }

    /** 纯函数计算帧缓冲宽度扣减量，与 {@link #resolveBorderlessWidth(int, boolean)} 严格成对生效。 */
    public static int resolveFramebufferWidthPadding(int vanillaPadding, boolean useExactBorderlessBounds) {
        return useExactBorderlessBounds ? 0 : vanillaPadding;
    }

    /**
     * 运行期判定：当前 {@code vkCreateSwapchainKHR} 调用是否应链入
     * {@code VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT}。
     * <p>
     * 直接校验传入 {@link VkDevice} 及其所属 {@link VkInstance} 的真实能力位，
     * 确保绝不在未启用扩展的设备上发送非法 {@code pNext} 结构体。
     */
    public static boolean shouldDisallowExclusiveFullscreen(VkDevice vkDevice) {
        if (!IS_WINDOWS || exclusiveFullscreenRequested || vkDevice == null) {
            return false;
        }
        boolean deviceHasFse = vkDevice.getCapabilities().VK_EXT_full_screen_exclusive;
        VkPhysicalDevice physicalDevice = vkDevice.getPhysicalDevice();
        VkInstance vkInstance = physicalDevice != null ? physicalDevice.getInstance() : null;
        boolean instanceHasSurfaceCaps2 =
                vkInstance != null && vkInstance.getCapabilities().VK_KHR_get_surface_capabilities2;
        return shouldDisallowExclusiveFullscreen(
                IS_WINDOWS, instanceHasSurfaceCaps2 && deviceHasFse, exclusiveFullscreenRequested);
    }

    /** 纯函数判定：决定交换链是否注入 {@code VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT}。 */
    public static boolean shouldDisallowExclusiveFullscreen(
            boolean isWindows, boolean deviceAndInstanceFseEnabled, boolean exclusiveRequested) {
        return isWindows && deviceAndInstanceFseEnabled && !exclusiveRequested;
    }

    /**
     * 在当前 {@link MemoryStack} 上分配 {@link VkSurfaceFullScreenExclusiveInfoEXT}
     * 并头插到 {@code createInfo.pNext} 链中，保留原有的 {@code pNext} 节点不丢失。
     *
     * @param stack 调用方管理的 LWJGL 栈分配器，需保证在 {@code vkCreateSwapchainKHR} 返回前保持存活
     * @param createInfo 目标交换链创建信息结构体
     * @return 插入前原本的 {@code createInfo.pNext()} 指针，调用方应在 {@code finally} 块中原样恢复
     */
    public static long chainFullScreenExclusiveDisallowed(
            MemoryStack stack, VkSwapchainCreateInfoKHR createInfo) {
        long previousPNext = createInfo.pNext();
        VkSurfaceFullScreenExclusiveInfoEXT fseInfo = VkSurfaceFullScreenExclusiveInfoEXT.calloc(stack)
                .sType$Default()
                .pNext(previousPNext)
                .fullScreenExclusive(EXTFullScreenExclusive.VK_FULL_SCREEN_EXCLUSIVE_DISALLOWED_EXT);
        createInfo.pNext(fseInfo.address());
        return previousPNext;
    }

    /** 将 Vulkan 呈现模式枚举转为简洁可读名称，供日志输出使用。 */
    public static String describePresentMode(int presentMode) {
        return switch (presentMode) {
            case KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR -> "IMMEDIATE";
            case KHRSurface.VK_PRESENT_MODE_MAILBOX_KHR -> "MAILBOX";
            case KHRSurface.VK_PRESENT_MODE_FIFO_KHR -> "FIFO";
            case KHRSurface.VK_PRESENT_MODE_FIFO_RELAXED_KHR -> "FIFO_RELAXED";
            default -> "UNKNOWN(" + presentMode + ")";
        };
    }

    /** 仅供单元测试复位静态状态。 */
    static void resetForTests() {
        fseDisallowedSupported = false;
        exclusiveFullscreenRequested = false;
        INSTANCE_EXT_LOGGED.set(false);
    }
}
