package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import dev.xcolorful.customgun.client.compat.iris.IrisCompat;
import dev.xcolorful.customgun.client.init.registry.ClientRenderRegistry;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.pathways.HandRenderer;
import net.irisshaders.iris.pipeline.IrisPipelines;
import net.irisshaders.iris.pipeline.programs.ShaderKey;
import net.irisshaders.iris.shadows.ShadowRenderingState;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把 CGC 的 {@code IrisCompat} 空实现接到 Iris Shaders 上；未安装本模组时其保持原行为
 */
@Mixin(IrisCompat.class)
public class IrisCompatMixin {

    /**
     * 阴影 pass 同样会渲染实体，枪口火焰、抛壳这类内容不该进 shadow map
     */
    @Inject(method = "isRenderShadow", at = @At("HEAD"), cancellable = true)
    private static void cgcc$isRenderShadow(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(ShadowRenderingState.areShadowsCurrentlyBeingRendered());
    }

    @Inject(method = "isUsingRenderPack", at = @At("HEAD"), cancellable = true)
    private static void cgcc$isUsingRenderPack(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(IrisApi.getInstance().isShaderPackInUse());
    }

    /**
     * Iris 1.9.7 起整个 {@code batchedentityrendering} 模块被删掉
     * {@code RenderBuffers.bufferSource()} 不再被换成全缓冲源
     * {@code endBatch(RenderType)} 就是真的提交，CGC 那句兜底不需要接管
     */
    @Deprecated(since = "1.21.10")
//    @Inject(method = "endBatch", at = @At("HEAD"), cancellable = true)
    private static void cgcc$endBatch(Object bufferSource, CallbackInfoReturnable<Boolean> cir) {
//        if (bufferSource instanceof FullyBufferedMultiBufferSource) {
//            bufferSource.endBatch();
//            cir.setReturnValue(true);
//        }
    }

    /**
     * Iris 的 {@code HandRenderer} 交给 {@code renderHandsWithItems} 的是空 PoseStack（单位阵基底），
     * 而不是 vanilla {@code renderItemInHand} 那种含摄像机旋转的基底，
     * 所以它渲染手部期间采到的位移是视图空间量，CGC 得自行换算。
     * <p>
     * 用 {@code isActive()} 而不是「装了光影包」来判断：没走 Iris 手部通道时（例如摄像机 detached）
     * vanilla 的 {@code renderItemInHand} 仍然会给含摄像机旋转的基底
     */
    @Inject(method = "isHandPoseStackWorldSpace", at = @At("HEAD"), cancellable = true)
    private static void cgcc$isHandPoseStackWorldSpace(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(!HandRenderer.INSTANCE.isActive());
    }

    /**
     * 把 CGC 的激光束管线派给 Iris 的 program
     * <ul>
     *     <li>Iris 按 {@code RenderPipeline} <b>实例</b>查 program 表，只认识 vanilla 的管线；
     *     没派过的管线不会替换成光影包的着色器（Iris 内部还会记进 missingShaders），
     *     开光影包后光束要么完全不画、要么落进错误的 pass</li>
     *     <li>派成 {@code BEACON_BEAM}（信标光束）而不是粒子/实体：光影包里的信标光束程序必须是
     *     「不写法线 → 不进延迟光照 + 直接乘 glColor」的加性光束，与激光同构。
     *     粒子/实体程序会读 {@code Normal}（激光的顶点格式 POSITION_COLOR_TEX_LIGHTMAP 没有该属性）
     *     并套用光影包自己的粒子调色，表现为颜色被冲掉、亮度全由光影包决定</li>
     * </ul>
     * 另外还派 CGC 的 solid color 管线与目镜模板管线
     * <ul>
     *     <li>也派两条 solid color 管线 → {@code BASIC_COLOR}，以及目镜 INVERT 圆用的
     *     {@code RenderPipelines.DEBUG_TRIANGLE_FAN} → {@code BASIC}
     *     （Iris 只有 {@code DEBUG_LINE_STRIP} 的映射，不派会报 {@code Missing program}）</li>
     *     <li>用 {@code IrisPipelines.assignPipeline} 直接指定 {@code ShaderKey}，不走
     *     {@code IrisApi.assignPipeline}：后者先过 {@code ShaderKey.findBestMatch}，按顶点格式
     *     <b>实例</b>挑 key。CGC 管线的格式与 Iris 的 key 不是同一实例（同元素、不同对象），
     *     匹配不上会退化到「program 相同」的表里找第一张，并刷 Iris 警告；
     *     {@code DEBUG_TRIANGLE_FAN} 更会被挑成 {@code BASIC_COLOR} 而不是 {@code BASIC}</li>
     *     <li>{@code assignPipeline} 对已存在的映射抛 {@code IllegalStateException}，
     *     所以 {@code DEBUG_TRIANGLE_FAN} 先查 {@code getPipeline} 再派</li>
     * </ul>
     */
    @Inject(method = "registerRenderPipelines", at = @At("HEAD"))
    private static void cgcc$assignRenderPipelines(CallbackInfo ci) {
        IrisPipelines.assignPipeline(ClientRenderRegistry.CustomRenderType.SOLID_OPAQUE_COLOR_PIPELINE, ShaderKey.BASIC_COLOR);
        IrisPipelines.assignPipeline(ClientRenderRegistry.CustomRenderType.SOLID_TRANSLUCENT_COLOR_PIPELINE, ShaderKey.BASIC_COLOR);
        IrisPipelines.assignPipeline(ClientRenderRegistry.LaserBeamRenderState.LASER_BEAM_PIPELINE, ShaderKey.BEACON);
        IrisPipelines.assignPipeline(ClientRenderRegistry.LaserBeamRenderState.LASER_BEAM_ENTITY_PIPELINE, ShaderKey.ENTITIES_EYES);

        // Iris 对已存在的映射会抛 IllegalStateException；正式版哪天补上这条映射后别再派一次
        if (IrisPipelines.getPipeline(null, RenderPipelines.DEBUG_TRIANGLE_FAN) == null) {
            IrisPipelines.assignPipeline(RenderPipelines.DEBUG_TRIANGLE_FAN, ShaderKey.BASIC);
        }
    }

    /**
     * 光影下 Iris 把手部渲染搬进 {@code LevelRenderer}，一帧跑两遍：
     * {@code HandRenderer#renderSolid} 与 {@code HandRenderer#renderTranslucent}，
     * 两遍都调 {@code submitHandsWithItems}，于是 RenderHandEvent 每帧派发两次。
     * <p>
     * vanilla 的物品由 Iris 在 {@code MixinItemInHandRenderer#iris$skipTranslucentHands}
     * （{@code submitArmWithItem} 头部）按「物品是否半透明」过滤掉其中一遍；
     * 而 CGC 取消 RenderHandEvent 会跳过 {@code submitArmWithItem}，也就绕过了那道过滤 ——
     * 枪与手臂两遍各画一次，第二遍落到 hand_water 程序，两遍深度相同时互相覆盖，
     * 表现为手臂外层与枪械材质上的环境反射闪烁。
     * <p>
     * CGC 的动画物品都不是 {@code BlockItem}，Iris 一律按「不透明」处理，
     * 所以半透明那一遍直接不画即可
     */
    @Inject(method = "isTranslucentHandPass", at = @At("HEAD"), cancellable = true)
    private static void cgcc$isTranslucentHandPass(CallbackInfoReturnable<Boolean> cir) {
        HandRenderer handRenderer = HandRenderer.INSTANCE;
        cir.setReturnValue(handRenderer.isActive() && !handRenderer.isRenderingSolid());
    }
}
