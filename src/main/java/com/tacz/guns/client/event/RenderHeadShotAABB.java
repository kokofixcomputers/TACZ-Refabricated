package com.tacz.guns.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.TaczRenderTypes;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.config.util.HeadShotAABBConfigRead;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Debug head-shot hitbox. 1.21.1 hooked LivingEntityRenderer.render; in 26.x the render pass is extract/submit and
 * has no entity at submit time, so this is drawn from the level render event instead (same visible result).
 */
@Environment(EnvType.CLIENT)
public class RenderHeadShotAABB {
    public static void onRenderLevel(LevelRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)
                || minecraft.showOnlyReducedInfo() || !RenderConfig.HEAD_SHOT_DEBUG_HITBOX.get()) {
            return;
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity entity)) {
                continue;
            }
            Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            AABB aabb = HeadShotAABBConfigRead.getAABB(entityId);
            if (aabb == null) {
                float width = entity.getBbWidth();
                float eyeHeight = entity.getEyeHeight();
                // 扩张 0.01，避免和原版显示重合
                aabb = new AABB(-width / 2, eyeHeight - 0.25, -width / 2, width / 2, eyeHeight + 0.25, width / 2).inflate(0.01);
            }
            Vec3 pos = entity.getPosition(partialTick);
            AABB moved = aabb.move(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
            AABB box = moved;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TaczRenderTypes.LINES_NO_DEPTH, (pose, buffer) -> {
                PoseStack tmp = new PoseStack();
                tmp.last().set(pose);
                TaczRenderTypes.lineBox(tmp, buffer, box, 1.0F, 1.0F, 0.0F, 1.0F, 1.0F);
            });
        }
    }
}
