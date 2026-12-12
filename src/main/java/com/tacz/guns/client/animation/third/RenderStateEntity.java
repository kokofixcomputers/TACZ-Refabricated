package com.tacz.guns.client.animation.third;

import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Duck interface mixed into LivingEntityRenderState: 26.x render states no longer reference their entity. */
public interface RenderStateEntity {
    @Nullable LivingEntity tacz$getEntity();

    void tacz$setEntity(@Nullable LivingEntity entity);

    static @Nullable LivingEntity of(Object state) {
        return state instanceof RenderStateEntity r ? r.tacz$getEntity() : null;
    }
}
