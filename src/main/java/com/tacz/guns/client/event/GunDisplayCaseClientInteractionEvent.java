package com.tacz.guns.client.event;

import com.mojang.blaze3d.platform.InputConstants;
import cn.sh1rocu.tacz.api.event.InputEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.block.GunDisplayCaseBlock;
import com.tacz.guns.client.gui.overlay.DisplayCaseLockHintOverlay;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

@Environment(EnvType.CLIENT)
public class GunDisplayCaseClientInteractionEvent {
    public static void onUseKey(InputEvent.Key event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || event.getAction() != InputConstants.PRESS || !minecraft.options.keyUse.matches(new net.minecraft.client.input.KeyEvent(event.getKey(), event.getScanCode(), 0, false))) {
            return;
        }
        if (!player.getMainHandItem().isEmpty() || player.isShiftKeyDown()) {
            return;
        }
        showHintForTarget(minecraft, false);
    }

    public static void onUseMouse(InputEvent.MouseButton.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || event.getAction() != InputConstants.PRESS || !minecraft.options.keyUse.matchesMouse(new net.minecraft.client.input.MouseButtonEvent(0, 0, new net.minecraft.client.input.MouseButtonInfo(event.getButton(), 0)))) {
            return;
        }
        if (!player.getMainHandItem().isEmpty() || player.isShiftKeyDown()) {
            return;
        }
        showHintForTarget(minecraft, false);
    }

    public static void showHintForTarget(Minecraft minecraft, boolean lockedOnly) {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || minecraft.level == null) {
            return;
        }
        BlockState state = minecraft.level.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof GunDisplayCaseBlock)) {
            return;
        }
        boolean locked = state.getValue(GunDisplayCaseBlock.LOCKED);
        if (lockedOnly && !locked) {
            return;
        }
        DisplayCaseLockHintOverlay.show(createHint(locked, minecraft));
    }

    private static Component createHint(boolean locked, Minecraft minecraft) {
        String shiftKey = minecraft.options.keyShift.getTranslatedKeyMessage().getString();
        String useKey = minecraft.options.keyUse.getTranslatedKeyMessage().getString();
        String chord = shiftKey + " + " + useKey;
        return Component.translatable(locked ? "gui.tacz.display_case.locked_hint" : "gui.tacz.display_case.unlocked_hint", chord);
    }

    public static boolean holdingGun(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof IGun;
    }
}
