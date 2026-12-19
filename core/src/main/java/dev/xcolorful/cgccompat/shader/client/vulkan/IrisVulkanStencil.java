package dev.xcolorful.cgccompat.shader.client.vulkan;

import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.StencilTest;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import net.irisshaders.iris.backend.PipelineState;
import net.irisshaders.iris.vulkan.VulkanGraphicsPipeline;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkStencilOpState;

/**
 * Iris Vulkan 管线的模板状态辅助
 * <ul>
 *     <li>把 CGC 源管线的 {@link DepthStencilState#stencilTest()} 写进 Vulkan 深度模板状态</li>
 *     <li>GL 风格的 byte 掩码还原为无符号 8 位</li>
 *     <li>Iris 原始 fragment library 缓存键只含深度开关、比较与渲染通道</li>
 *     <li>不同模板状态的管线会互相复用</li>
 *     <li>这里提供包含模板字段的 {@link FragmentKey}</li>
 * </ul>
 */
public final class IrisVulkanStencil {

    public static DepthStencilState depthState(VulkanGraphicsPipeline.WorldState world) {
        if (world == null || world.depthFormat() == 0 || world.pipeline() == null) return null;
        return PipelineState.depthState(world.pipeline(), true, world.shadow());
    }

    public static void apply(VkPipelineDepthStencilStateCreateInfo info, StencilTest stencilTest) {
        if (info == null || stencilTest == null) return;
        info.stencilTestEnable(true);
        setup(stencilTest.front(), info.front());
        setup(stencilTest.back(), info.back());
    }

    private static void setup(StencilTest.PerFace face, VkStencilOpState state) {
        state.failOp(VulkanConst.toVk(face.fail()));
        state.passOp(VulkanConst.toVk(face.pass()));
        state.depthFailOp(VulkanConst.toVk(face.depthFail()));
        state.compareOp(VulkanConst.toVk(face.compare()));
        state.compareMask(face.compareMask() & 0xFF);
        state.writeMask(face.writeMask() & 0xFF);
        state.reference(face.reference() & 0xFF);
    }

    /**
     * 构造 fragment library 预编译与查找使用的深度模板状态
     * <ul>
     *     <li>深度部分复刻 Iris 的 {@code VulkanGraphicsPipeline#depthStencil}</li>
     *     <li>再补上源管线的模板状态</li>
     * </ul>
     */
    public static VkPipelineDepthStencilStateCreateInfo buildWorldState(
            org.lwjgl.system.MemoryStack stack,
            VulkanGraphicsPipeline.WorldState world,
            DepthStencilState depth) {
        VkPipelineDepthStencilStateCreateInfo info = VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default()
                .depthTestEnable(false)
                .depthWriteEnable(false)
                .depthCompareOp(VK10.VK_COMPARE_OP_GREATER_OR_EQUAL);
        if (world != null && world.depthFormat() != VK10.VK_FORMAT_UNDEFINED && depth != null) {
            info.depthTestEnable(true)
                    .depthWriteEnable(depth.writeDepth())
                    .depthCompareOp(VulkanConst.toVk(depth.depthTest()));
            apply(info, depth.stencilTest());
        }
        return info;
    }

    public static FragmentKey key(VkPipelineDepthStencilStateCreateInfo info, long renderPass) {
        VkStencilOpState front = info.front();
        VkStencilOpState back = info.back();
        return new FragmentKey(
                info.depthTestEnable(), info.depthWriteEnable(), info.depthCompareOp(),
                info.stencilTestEnable(),
                front.failOp(), front.passOp(), front.depthFailOp(), front.compareOp(),
                front.compareMask(), front.writeMask(), front.reference(),
                back.failOp(), back.passOp(), back.depthFailOp(), back.compareOp(),
                back.compareMask(), back.writeMask(), back.reference(),
                renderPass);
    }

    public record FragmentKey(boolean depthTest, boolean depthWrite, int depthCompare,
                              boolean stencilTest,
                              int frontFail, int frontPass, int frontDepthFail, int frontCompare,
                              int frontCompareMask, int frontWriteMask, int frontReference,
                              int backFail, int backPass, int backDepthFail, int backCompare,
                              int backCompareMask, int backWriteMask, int backReference,
                              long renderPass) {
    }

    private IrisVulkanStencil() {
    }
}
