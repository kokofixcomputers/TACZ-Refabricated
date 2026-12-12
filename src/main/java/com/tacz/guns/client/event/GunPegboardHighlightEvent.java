package com.tacz.guns.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.TaczRenderTypes;
import com.tacz.guns.block.GunPegboardBlock;
import com.tacz.guns.block.GunPegboardSlotHelper;
import com.tacz.guns.block.entity.GunPegboardBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class GunPegboardHighlightEvent {
    public static boolean onRenderBlockHighlight(LevelSubmitContext worldRenderContext, BlockHitResult target) {
        BlockPos pos = target.getBlockPos();
        Entity cameraEntity = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
        Level level = cameraEntity.level();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GunPegboardBlock)) {
            return true;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        GunPegboardBlockEntity pegboard = blockEntity instanceof GunPegboardBlockEntity value ? value : null;
        if (cameraEntity.isShiftKeyDown()) {
            renderOccupiedSlots(worldRenderContext, state, pos, pegboard);
            return true;
        }
        renderAimedSlot(worldRenderContext, state, pos, target, pegboard);

        return true;
    }

    private static void renderAimedSlot(LevelSubmitContext context, BlockState state, BlockPos pos, BlockHitResult target, GunPegboardBlockEntity pegboard) {
        int slot = GunPegboardSlotHelper.getSlot(state, pos, target.getLocation());
        if (slot < 0) {
            return;
        }
        boolean occupied = pegboard != null && !pegboard.getItem(slot).isEmpty();
        renderSlotBox(context, state, pos, slot, occupied ? 1.0F : 1.0F, occupied ? 0.0F : 1.0F, 0.0F);
    }

    private static void renderOccupiedSlots(LevelSubmitContext context, BlockState state, BlockPos pos, GunPegboardBlockEntity pegboard) {
        if (pegboard == null) {
            return;
        }
        for (int slot = 0; slot < GunPegboardBlockEntity.SLOT_COUNT; slot++) {
            if (!pegboard.getItem(slot).isEmpty()) {
                renderSlotBox(context, state, pos, slot, 1.0F, 0.0F, 0.0F);
            }
        }
    }

    private static void renderSlotBox(LevelSubmitContext context, BlockState state, BlockPos pos, int slot, float red, float green, float blue) {
        Vec3 camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
        AABB aabb = GunPegboardSlotHelper.getSlotAabb(state, pos, slot).move(-camera.x, -camera.y, -camera.z);
        PoseStack poseStack = context.poseStack();
        context.submitNodeCollector().submitCustomGeometry(poseStack, TaczRenderTypes.LINES_NO_DEPTH, (pose, buffer) -> {
            PoseStack tmp = new PoseStack();
            tmp.last().set(pose);
            TaczRenderTypes.lineBox(tmp, buffer, aabb, red, green, blue, 1.0F, 2.0F);
        });
    }
}
