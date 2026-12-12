package com.tacz.guns.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/**
 * Render types TACZ needs that vanilla does not provide. Pipelines must be registered before the first resource
 * reload, so {@link #init()} is called from client init.
 */
public final class TaczRenderTypes {
    public static final RenderPipeline LINES_NO_DEPTH_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("tacz", "pipeline/lines_no_depth"))
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .build());

    public static final RenderType LINES_NO_DEPTH = RenderType.create("tacz_lines_no_depth",
            RenderSetup.builder(LINES_NO_DEPTH_PIPELINE)
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .createRenderSetup());

    /** Additive (SRC_ALPHA, ONE) emissive entity-format quads; replaces LASER_BEAM / LASER_BEAM_ENTITY. */
    public static final RenderPipeline LASER_BEAM_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("tacz", "pipeline/laser_beam"))
                    .withShaderDefine("PER_FACE_LIGHTING")
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
                    .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
                    .withCull(false)
                    .withDepthStencilState(DepthStencilState.DEFAULT)
                    .build());

    private static final Identifier LASER_BEAM_TEXTURE = Identifier.fromNamespaceAndPath("tacz", "textures/entity/beam.png");

    public static final RenderType LASER_BEAM = RenderType.create("tacz_laser_beam",
            RenderSetup.builder(LASER_BEAM_PIPELINE)
                    .withTexture("Sampler0", LASER_BEAM_TEXTURE)
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .useLightmap()
                    .useOverlay()
                    .createRenderSetup());

    /** Depth-only (no colour) cutout pipeline: stands in for the old scope "ocular" stencil write. */
    public static final RenderPipeline OCULAR_DEPTH_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("tacz", "pipeline/ocular_depth"))
                    .withShaderDefine("ALPHA_CUTOUT", 0.1F)
                    .withShaderDefine("NO_OVERLAY")
                    .withShaderDefine("PER_FACE_LIGHTING")
                    .withCull(false)
                    .withColorTargetState(new ColorTargetState(java.util.Optional.empty(),
                            com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE))
                    .withDepthStencilState(DepthStencilState.DEFAULT)
                    .build());

    public static final RenderType OCULAR_DEPTH = RenderType.create("tacz_ocular_depth",
            RenderSetup.builder(OCULAR_DEPTH_PIPELINE)
                    .withTexture("Sampler0", Identifier.withDefaultNamespace("textures/misc/white.png"))
                    .useLightmap()
                    .createRenderSetup());

    private TaczRenderTypes() {
    }

    public static void init() {
        // class load registers the pipelines
    }

    /** Replacement for the removed {@code LevelRenderer.renderLineBox}: the 12 edges of {@code box}. */
    public static void lineBox(PoseStack poseStack, VertexConsumer buffer, AABB box, float r, float g, float b, float a, float width) {
        PoseStack.Pose pose = poseStack.last();
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        float[][] edges = {
                {x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
                {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
                {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1},
        };
        for (float[] e : edges) {
            float nx = e[3] - e[0], ny = e[4] - e[1], nz = e[5] - e[2];
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx /= len;
            ny /= len;
            nz /= len;
            buffer.addVertex(pose, e[0], e[1], e[2]).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(width);
            buffer.addVertex(pose, e[3], e[4], e[5]).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(width);
        }
    }
}
