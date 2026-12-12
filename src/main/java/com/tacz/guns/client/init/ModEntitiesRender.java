package com.tacz.guns.client.init;

import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.block.entity.GunDisplayCaseBlockEntity;
import com.tacz.guns.block.entity.GunPegboardBlockEntity;
import com.tacz.guns.block.entity.StatueBlockEntity;
import com.tacz.guns.block.entity.TargetBlockEntity;
import com.tacz.guns.client.renderer.block.GunSmithTableRenderer;
import com.tacz.guns.client.renderer.block.GunDisplayCaseRenderer;
import com.tacz.guns.client.renderer.block.GunPegboardRenderer;
import com.tacz.guns.client.renderer.block.StatueRenderer;
import com.tacz.guns.client.renderer.block.TargetRenderer;
import com.tacz.guns.client.renderer.entity.EntityBulletRenderer;
import com.tacz.guns.client.renderer.entity.TargetMinecartRenderer;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.entity.TargetMinecart;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

@Environment(EnvType.CLIENT)
public class ModEntitiesRender {
    public static void registerEntityRenderers() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, EntityKineticBullet.TYPE, EntityBulletRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, TargetMinecart.TYPE, TargetMinecartRenderer::new);
        blockEntity(GunSmithTableBlockEntity.TYPE, GunSmithTableRenderer::new);
        blockEntity(TargetBlockEntity.TYPE, TargetRenderer::new);
        blockEntity(StatueBlockEntity.TYPE, StatueRenderer::new);
        blockEntity(GunPegboardBlockEntity.TYPE, GunPegboardRenderer::new);
        blockEntity(GunDisplayCaseBlockEntity.TYPE, GunDisplayCaseRenderer::new);
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntity(
            BlockEntityType<T> type, BlockEntityRendererProvider<T, S> renderer) {
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), renderer);
    }
}
