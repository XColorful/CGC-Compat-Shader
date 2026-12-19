package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.textures.GpuTexture;
import dev.xcolorful.customgun.neoforgeclient.minecraft.render.VulkanDepthSampleView;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;

/**
 * [26.4, )
 * 让 Iris 的深度采样视图只暴露 DEPTH aspect
 * <ul>
 *     <li>Iris 的深度视图只用于采样（{@code depthtex0/1/2}），它不是渲染通道附件</li>
 *     <li>主目标开模板后，深度纹理为 combined depth-stencil</li>
 *     <li>{@code RenderFramebuffer#addDepthAttachment} 创建的视图会直接绑给 sampler</li>
 *     <li>双 aspect 视图在 Vulkan 下采样失效</li>
 *     <li>渲染通道使用原版 {@code RenderTarget} 的附件视图</li>
 *     <li>这里只把 Iris 采样视图收窄为 DEPTH aspect</li>
 * </ul>
 */
@ApiStatus.AvailableSince("26.4")
@Mixin(targets = "net.irisshaders.iris.targets.RenderFramebuffer", remap = false)
public class IrisRenderFramebufferDepthViewMixin {

    @WrapMethod(method = "addDepthAttachment", remap = false)
    private void cgcc$createDepthOnlySampleView(GpuTexture texture, Operation<Void> original) {
        VulkanDepthSampleView.beginDepthOnlyView();
        try {
            original.call(texture);
        } finally {
            VulkanDepthSampleView.endDepthOnlyView();
        }
    }
}
