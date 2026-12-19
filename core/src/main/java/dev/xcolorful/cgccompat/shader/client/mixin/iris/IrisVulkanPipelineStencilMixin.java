package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.StencilTest;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import net.irisshaders.iris.backend.PipelineState;
import net.irisshaders.iris.vulkan.VulkanGraphicsPipeline;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkStencilOpState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.4 起 Iris 用自己的 Vulkan 管线绘制被光影替换的几何体，{@code depthStencil} 只填了深度部分
 * <ul>
 *     <li>源管线 {@link DepthStencilState} 里的 {@code stencilTest} 不会传到 Vulkan 管线状态</li>
 *     <li>开光影后 CGC 的瞄具模板因此全部失效</li>
 *     <li>这里按 renderpearl 的写法补上模板状态；byte 掩码/参考值统一还原成无符号 8 位</li>
 * </ul>
 */
@Mixin(VulkanGraphicsPipeline.class)
public abstract class IrisVulkanPipelineStencilMixin {

    @Inject(method = "depthStencil", at = @At("RETURN"))
    private static void cgcc$applyStencilTest(
            MemoryStack stack,
            VulkanGraphicsPipeline.WorldState world,
            int depthEnabled,
            CallbackInfoReturnable<VkPipelineDepthStencilStateCreateInfo> cir
    ) {
        VkPipelineDepthStencilStateCreateInfo info = cir.getReturnValue();
        if (info == null || world == null || world.depthFormat() == 0 || world.pipeline() == null) return;

        DepthStencilState depthState = PipelineState.depthState(world.pipeline(), true, world.shadow());
        StencilTest stencilTest = depthState == null ? null : depthState.stencilTest();
        if (stencilTest == null) return;

        info.stencilTestEnable(true);
        cgcc$setupStencilState(stencilTest.front(), info.front());
        cgcc$setupStencilState(stencilTest.back(), info.back());
    }

    private static void cgcc$setupStencilState(StencilTest.PerFace face, VkStencilOpState vkState) {
        vkState.failOp(VulkanConst.toVk(face.fail()));
        vkState.passOp(VulkanConst.toVk(face.pass()));
        vkState.depthFailOp(VulkanConst.toVk(face.depthFail()));
        vkState.compareOp(VulkanConst.toVk(face.compare()));
        vkState.compareMask(face.compareMask() & 0xFF);
        vkState.writeMask(face.writeMask() & 0xFF);
        vkState.reference(face.reference() & 0xFF);
    }
}
