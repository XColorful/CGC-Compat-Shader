package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.StencilTest;
import dev.xcolorful.cgccompat.shader.client.vulkan.IrisVulkanStencil;
import net.irisshaders.iris.vulkan.VulkanGraphicsPipeline;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [26.4, )
 * 为 Iris Vulkan 管线补上源管线的模板状态
 * <ul>
 *     <li>26.4 起 Iris 用自己的 Vulkan 管线绘制被光影替换的几何体</li>
 *     <li>Iris 的 {@code depthStencil} 只填了深度部分</li>
 *     <li>源管线 {@link DepthStencilState} 里的 {@code stencilTest} 不会传到 Vulkan 管线状态</li>
 *     <li>开光影后，CGC 的瞄具模板全部失效</li>
 *     <li>这里按 renderpearl 的写法补上模板状态</li>
 *     <li>byte 类型的掩码与参考值统一还原为无符号 8 位</li>
 * </ul>
 */
@Mixin(VulkanGraphicsPipeline.class)
public abstract class IrisVulkanPipelineStencilMixin {

    @Inject(method = "depthStencil", at = @At("RETURN"))
    private static void cgcc$applyStencilTest(
            MemoryStack stack,
            VulkanGraphicsPipeline.WorldState world,
            int depthFormat,
            CallbackInfoReturnable<VkPipelineDepthStencilStateCreateInfo> cir
    ) {
        VkPipelineDepthStencilStateCreateInfo info = cir.getReturnValue();
        DepthStencilState depthState = IrisVulkanStencil.depthState(world);
        StencilTest stencilTest = depthState == null ? null : depthState.stencilTest();
        if (info == null || stencilTest == null) return;

        IrisVulkanStencil.apply(info, stencilTest);
    }
}
