package com.tacz.guns.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.renderer.TaczRenderTypes;
import com.tacz.guns.block.GunDisplayCaseBlock;
import com.tacz.guns.block.GunDisplayCaseSlotHelper;
import com.tacz.guns.block.entity.GunDisplayCaseBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class GunDisplayCaseHighlightEvent {
    public static boolean onRenderBlockHighlight(LevelRenderContext context, BlockHitResult target) {
        BlockPos pos = target.getBlockPos();
        Entity cameraEntity = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
        Level level = cameraEntity.level();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GunDisplayCaseBlock) || state.getValue(GunDisplayCaseBlock.LOCKED)) {
            return true;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        GunDisplayCaseBlockEntity displayCase = blockEntity instanceof GunDisplayCaseBlockEntity value ? value : null;
        if (cameraEntity.isShiftKeyDown()) {
            renderOccupiedSlots(context, state, pos, displayCase);
            return true;
        }
        renderAimedSlot(context, state, pos, target, displayCase);

        return true;
    }

    private static void renderAimedSlot(LevelRenderContext context, BlockState state, BlockPos pos, BlockHitResult target, GunDisplayCaseBlockEntity displayCase) {
        int slot = GunDisplayCaseSlotHelper.getSlot(state, pos, target.getLocation());
        if (slot < 0) {
            return;
        }
        boolean occupied = displayCase != null && !displayCase.getItem(slot).isEmpty();
        renderSlotBox(context, state, pos, slot, occupied ? 1.0F : 1.0F, occupied ? 0.0F : 1.0F, 0.0F);
    }

    private static void renderOccupiedSlots(LevelRenderContext context, BlockState state, BlockPos pos, GunDisplayCaseBlockEntity displayCase) {
        if (displayCase == null) {
            return;
        }
        for (int slot = 0; slot < GunDisplayCaseBlockEntity.SLOT_COUNT; slot++) {
            if (!displayCase.getItem(slot).isEmpty()) {
                renderSlotBox(context, state, pos, slot, 1.0F, 0.0F, 0.0F);
            }
        }
    }

    private static void renderSlotBox(LevelRenderContext context, BlockState state, BlockPos pos, int slot, float red, float green, float blue) {
        Vec3 camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
        AABB aabb = GunDisplayCaseSlotHelper.getSlotAabb(state, pos, slot).move(-camera.x, -camera.y, -camera.z);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TaczRenderTypes.LINES_NO_DEPTH, (pose, buffer) -> {
            PoseStack tmp = new PoseStack();
            tmp.last().set(pose);
            TaczRenderTypes.lineBox(tmp, buffer, aabb, red, green, blue, 1.0F, 2.0F);
        });
    }
}
