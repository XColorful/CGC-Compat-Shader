package dev.xcolorful.cgccompat.shader.client.mixin.iris;

import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.StencilTest;
import com.mojang.renderpearl.backend.opengl.GlConst;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4 起 Iris 用自己的 GL 管线（本类）绘制被光影替换的几何体
 * <ul>
 *     <li>{@code applyState} 只同步深度、剔除、混合与颜色掩码，完全不碰模板状态</li>
 *     <li>于是开光影后 CGC 的瞄具模板（目镜黑遮罩、准心、镜身）全部退化成恒真</li>
 *     <li>这里按源管线 {@link DepthStencilState} 里的 {@code stencilTest} 补回与 renderpearl 相同的设置</li>
 * </ul>
 */
@Mixin(targets = "net.irisshaders.iris.opengl.GlGraphicsShader$Pipeline")
public abstract class IrisGlPipelineStencilMixin {

    @Shadow
    @Final
    private @Nullable DepthStencilState depth;

    @Inject(method = "applyState", at = @At("TAIL"))
    private void cgcc$applyStencilTest(CallbackInfo ci) {
        StencilTest stencilTest = this.depth == null ? null : this.depth.stencilTest();
        if (stencilTest == null) {
            GL33C.glDisable(GL33C.GL_STENCIL_TEST);
            return;
        }

        GL33C.glEnable(GL33C.GL_STENCIL_TEST);
        cgcc$setupStencilState(GL33C.GL_FRONT, stencilTest.front());
        cgcc$setupStencilState(GL33C.GL_BACK, stencilTest.back());
    }

    private static void cgcc$setupStencilState(int face, StencilTest.PerFace values) {
        // reference 是 byte，直接传 -2 会被 GL 钳成 0（EQUAL 0 全屏通过）
        GL33C.glStencilFuncSeparate(face, GlConst.toGl(values.compare()), values.reference() & 0xFF, values.compareMask() & 0xFF);
        GL33C.glStencilOpSeparate(face, GlConst.toGl(values.fail()), GlConst.toGl(values.depthFail()), GlConst.toGl(values.pass()));
        GL33C.glStencilMaskSeparate(face, values.writeMask() & 0xFF);
    }
}
