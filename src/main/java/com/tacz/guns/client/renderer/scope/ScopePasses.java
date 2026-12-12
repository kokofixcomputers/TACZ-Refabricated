package com.tacz.guns.client.renderer.scope;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;

/** Full-screen passes of the scope lens, on the backend-independent render pass API. */
@Environment(EnvType.CLIENT)
final class ScopePasses {
    static final RenderPipeline LENS = pipeline("scope_lens", 4);
    /** Composites the reticle layer, trimmed to the lens (the old stencil clip). */
    static final RenderPipeline RETICLE = pipeline("scope_reticle", 2,
            new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA));
    static final RenderPipeline SEED = pipeline("scope_lens_seed", 1);
    static final RenderPipeline DISTANCE = pipeline("scope_lens_distance", 1);

    private ScopePasses() {
    }

    static void init() {
        // class load registers the pipelines
    }

    private static RenderPipeline pipeline(String name, int samplers) {
        return pipeline(name, samplers, ColorTargetState.DEFAULT);
    }

    private static RenderPipeline pipeline(String name, int samplers, ColorTargetState colorTarget) {
        BindGroupLayout.Builder layout = BindGroupLayout.builder().withUniform("ScopeData", UniformType.UNIFORM_BUFFER);
        for (int i = 0; i < samplers; i++) {
            layout.withUniform("Sampler" + i, UniformType.COMBINED_IMAGE_SAMPLER);
        }
        return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
                .withLocation(Identifier.fromNamespaceAndPath("tacz", "pipeline/" + name))
                .withVertexShader("core/screentriangle")
                .withFragmentShader(Identifier.fromNamespaceAndPath("tacz", "core/" + name))
                .withBindGroupLayout(layout.build())
                .withColorTargetState(colorTarget)
                .build();
    }

    static void draw(RenderPipeline pipeline, GpuTextureView output, ByteBuffer data, GpuTextureView... inputs) {
        var device = RenderSystem.getDevice();
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        try (GpuBuffer uniforms = device.createBuffer(() -> "TACZ scope uniforms", GpuBuffer.USAGE_UNIFORM, data);
             RenderPass pass = device.createCommandEncoder().createRenderPass(() -> "TACZ scope lens",
                     net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, output)) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("ScopeData", uniforms);
            for (int i = 0; i < inputs.length; i++) {
                pass.setUniform("Sampler" + i, inputs[i], sampler);
            }
            pass.draw(3, 1, 0, 0);
        }
    }
}
