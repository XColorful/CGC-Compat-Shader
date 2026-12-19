package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import net.irisshaders.iris.vulkan.VulkanGraphicsPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取 Vulkan graphics pipeline library 的已链接管线句柄
 * <ul>
 *     <li>读取 {@code PipelineLibrary#pipeline} 字段</li>
 * </ul>
 */
@Mixin(value = VulkanGraphicsPipeline.PipelineLibrary.class, remap = false)
public interface VulkanPipelineLibraryAccessor {

    @Accessor("pipeline")
    long cgcc$pipeline();
}
