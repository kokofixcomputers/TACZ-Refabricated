package com.tacz.guns.client.init;

import com.mojang.serialization.MapCodec;
import com.tacz.guns.block.entity.GunPegboardBlockEntity;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.item.AmmoBoxItem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * 26.x replacement for the old item/block colour providers and item predicates:
 * <ul>
 *   <li>{@code tacz:ammo_statue} is a range-select item property (used by {@code items/ammo_box.json});</li>
 *   <li>pegboard item tint comes from the {@code minecraft:dye} tint source (items/*.json);</li>
 *   <li>pegboard block tint reads the block entity colour through a {@link BlockTintSource}.</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class GunPegboardColors {
    public static final class AmmoStatueProperty implements RangeSelectItemModelProperty {
        public static final MapCodec<AmmoStatueProperty> MAP_CODEC = MapCodec.unit(new AmmoStatueProperty());

        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            LivingEntity entity = owner == null ? null : owner.asLivingEntity();
            return AmmoBoxItem.getStatue(stack, level, entity, seed);
        }

        @Override
        public MapCodec<? extends RangeSelectItemModelProperty> type() {
            return MAP_CODEC;
        }
    }

    private static final BlockTintSource PEGBOARD_TINT = new BlockTintSource() {
        @Override
        public int color(BlockState state) {
            return 0xFFFFFFFF;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            if (level.getBlockEntity(pos) instanceof GunPegboardBlockEntity pegboard && pegboard.getColor() >= 0) {
                return 0xFF000000 | pegboard.getColor();
            }
            return 0xFFFFFFFF;
        }
    };

    private GunPegboardColors() {
    }

    public static void blockColors() {
        BlockColorRegistry.register(List.of(PEGBOARD_TINT), ModBlocks.GUN_PEGBOARD, ModBlocks.GLOW_GUN_PEGBOARD);
    }

    public static void itemColors() {
        // item tints are declared in assets/tacz/items/*.json
    }

    public static void setup() {
        net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE,
                AmmoBoxItem.PROPERTY_NAME, AmmoStatueProperty.MAP_CODEC);
    }
}
