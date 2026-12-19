package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import net.irisshaders.iris.vulkan.VulkanRenderPassCache;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAttachmentDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 保留 Iris Vulkan 渲染通道的模板内容
 * <ul>
 *     <li>Iris 的渲染通道把模板 load/store 写死为 {@code DONT_CARE}</li>
 *     <li>CGC 在渲染通道外完成模板清空与写入</li>
 *     <li>通道开始时不加载模板，会丢弃刚才的清空结果</li>
 *     <li>通道结束时也不保存模板，后续通道拿不到模板值</li>
 *     <li>这里对 combined depth-stencil 附件让 {@code stencilLoadOp} 跟随深度 {@code loadOp}</li>
 *     <li>{@code stencilStoreOp} 固定为 {@code STORE}</li>
 * </ul>
 */
@Mixin(VulkanRenderPassCache.class)
public abstract class IrisVulkanRenderPassStencilMixin {

    @Inject(method = "describe", at = @At("TAIL"))
    private static void cgcc$preserveStencil(VkAttachmentDescription target,
                                             VulkanRenderPassCache.Attachment attachment,
                                             CallbackInfo ci) {
        int format = target.format();
        if (format != VulkanConst.toVk(GpuFormat.D32_FLOAT_S8_UINT)
                && format != VulkanConst.toVk(GpuFormat.D24_UNORM_S8_UINT)) {
            return;
        }
        int loadOp = target.loadOp();
        target.stencilLoadOp(loadOp == VK10.VK_ATTACHMENT_LOAD_OP_CLEAR
                ? VK10.VK_ATTACHMENT_LOAD_OP_CLEAR
                : loadOp == VK10.VK_ATTACHMENT_LOAD_OP_LOAD
                ? VK10.VK_ATTACHMENT_LOAD_OP_LOAD
                : VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE);
        target.stencilStoreOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
    }
}
