package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.xcolorful.customgun.neoforgeclient.minecraft.render.VulkanDepthSampleView;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;

/**
 * [26.4, )
 * 让 Iris 的中心深度采样视图只暴露 DEPTH aspect
 * <ul>
 *     <li>Iris 的中心深度采样视图只用于采样主深度纹理</li>
 *     <li>{@code CenterDepthSampler} 直接对主深度创建视图并绑给 compute sampler</li>
 *     <li>主目标开模板后，主深度为 combined depth-stencil</li>
 *     <li>不收窄 aspect 时，{@code centerDepthSmooth} 在 Vulkan 下采样失效</li>
 *     <li>这里在采样期间置位 depth-only 标记</li>
 * </ul>
 */
@ApiStatus.AvailableSince("26.4")
@Mixin(targets = "net.irisshaders.iris.pathways.CenterDepthSampler", remap = false)
public class IrisCenterDepthSamplerViewMixin {

    @WrapMethod(method = "sampleCenterDepth(F)V", remap = false)
    private void cgcc$createDepthOnlySampleView(float lastFrameTime, Operation<Void> original) {
        VulkanDepthSampleView.beginDepthOnlyView();
        try {
            original.call(lastFrameTime);
        } finally {
            VulkanDepthSampleView.endDepthOnlyView();
        }
    }
}
