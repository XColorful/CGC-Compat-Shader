package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.google.common.hash.HashCode;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import dev.xcolorful.cgccompat.shader.client.vulkan.IrisVulkanStencil;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import net.irisshaders.iris.vulkan.VulkanGraphicsPipeline;
import net.irisshaders.iris.vulkan.VulkanRenderBackend;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;

/**
 * 为 Iris Vulkan 的 fragment library 缓存键补上模板状态
 * <ul>
 *     <li>Iris 的 fragment library 缓存键只含深度开关、深度比较与渲染通道</li>
 *     <li>缓存键不含模板状态，同一 program 的不同模板管线会落进同一键</li>
 *     <li>首个编译出的 fragment library 会被其余绘制复用：目镜遮罩、归零圈与准心的模板判定互相串用，普通实体也可能复用到带模板测试的库</li>
 *     <li>表现为未开镜时准心位置把原版玻璃裁成透明</li>
 *     <li>Iris 的全局 library 缓存同样用该键作为 state</li>
 *     <li>这里把含模板字段的 {@link IrisVulkanStencil.FragmentKey} 同时用作本地键与全局 state</li>
 *     <li>无模板管线保持原路径</li>
 * </ul>
 */
@Mixin(targets = "net.irisshaders.iris.vulkan.VulkanGraphicsPipeline$ShaderLibrary", remap = false)
public abstract class IrisVulkanFragmentLibraryStencilMixin {

    @Shadow
    @Final
    private Map<PatchShaderType, HashCode> fragmentSources;

    @Shadow
    @Final
    @SuppressWarnings("rawtypes")
    private Map fragments;

    @Shadow
    protected abstract VkGraphicsPipelineCreateInfo.Buffer libraryInfo(MemoryStack stack, boolean fragment, long renderPass);

    @Shadow
    protected abstract VulkanGraphicsPipeline.PipelineLibrary compile(MemoryStack stack,
                                                                      VkGraphicsPipelineCreateInfo.Buffer info,
                                                                      Map<PatchShaderType, HashCode> sources,
                                                                      Object state);

    @WrapMethod(method = "prepareFragment", remap = false)
    private void cgcc$prepareStencilFragment(int[] outputFormats, VulkanGraphicsPipeline.WorldState world,
                                             Operation<Void> original) {
        DepthStencilState depth = IrisVulkanStencil.depthState(world);
        if (depth == null || depth.stencilTest() == null) {
            original.call(outputFormats, world);
            return;
        }

        int depthFormat = world == null ? VK10.VK_FORMAT_UNDEFINED : world.depthFormat();
        long renderPass = ((VulkanRenderBackend) Iris.getRenderBackend()).getRenderPassCache()
                .get(outputFormats, depthFormat);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineDepthStencilStateCreateInfo state = IrisVulkanStencil.buildWorldState(stack, world, depth);
            IrisVulkanStencil.FragmentKey key = IrisVulkanStencil.key(state, renderPass);
            if (this.fragments.get(key) == null) {
                VulkanGraphicsPipeline.PipelineLibrary library = this.compile(stack,
                        this.libraryInfo(stack, true, renderPass)
                                .pDepthStencilState(state)
                                .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default()
                                        .rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT)),
                        this.fragmentSources, key);
                Object previous = this.fragments.putIfAbsent(key, library);
                if (previous != null) {
                    library.close();
                }
            }
        }
    }

    @WrapMethod(method = "fragment", remap = false)
    private long cgcc$getStencilFragment(VkPipelineDepthStencilStateCreateInfo state, long renderPass,
                                         Operation<Long> original) {
        if (!state.stencilTestEnable()) {
            return original.call(state, renderPass);
        }
        IrisVulkanStencil.FragmentKey key = IrisVulkanStencil.key(state, renderPass);
        Object library = this.fragments.get(key);
        if (library == null) {
            throw new IllegalStateException("fragment library was not prepared: " + key);
        }
        return ((VulkanPipelineLibraryAccessor) library).cgcc$pipeline();
    }
}
